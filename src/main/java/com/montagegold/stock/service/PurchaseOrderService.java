package com.montagegold.stock.service;

import com.montagegold.stock.dto.po.PurchaseOrderLite;
import com.montagegold.stock.dto.po.PurchaseOrderRequest;
import com.montagegold.stock.dto.po.PurchaseOrderResponse;
import com.montagegold.stock.dto.po.ReceptionRequest;
import com.montagegold.stock.entity.Permit;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.entity.PurchaseOrderLine;
import com.montagegold.stock.entity.PurchaseOrderSequence;
import com.montagegold.stock.entity.PurchaseOrderStatusChange;
import com.montagegold.stock.entity.StorageLocation;
import com.montagegold.stock.entity.Supplier;
import com.montagegold.stock.entity.User;
import com.montagegold.stock.enums.PurchaseOrderAction;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.ProductRepository;
import com.montagegold.stock.repository.PurchaseOrderLineRepository;
import com.montagegold.stock.repository.PurchaseOrderRepository;
import com.montagegold.stock.repository.PurchaseOrderSequenceRepository;
import com.montagegold.stock.repository.PurchaseOrderStatusChangeRepository;
import com.montagegold.stock.specification.PurchaseOrderSpecifications;
import com.montagegold.stock.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Gestion des bons de commande (CDC 3.7) : création en brouillon, soumission,
 * approbation / rejet, envoi, réceptions partielles ou totales (chaque ligne
 * reçue crée une entrée de stock liée au PO, au fournisseur et au permit),
 * clôture et annulation. Chaque changement de statut est historisé.
 */
@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    private static final Set<PurchaseOrderStatus> RECEIVABLE =
            EnumSet.of(PurchaseOrderStatus.SENT, PurchaseOrderStatus.PARTIALLY_RECEIVED);
    private static final Set<PurchaseOrderStatus> CANCELLABLE = EnumSet.of(PurchaseOrderStatus.DRAFT,
            PurchaseOrderStatus.SUBMITTED, PurchaseOrderStatus.APPROVED, PurchaseOrderStatus.SENT);

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseOrderLineRepository lineRepository;
    private final PurchaseOrderStatusChangeRepository historyRepository;
    private final PurchaseOrderSequenceRepository sequenceRepository;
    private final ProductRepository productRepository;
    private final SupplierService supplierService;
    private final PermitService permitService;
    private final StorageLocationService storageLocationService;
    private final StockMovementService stockMovementService;
    private final UserService userService;

    // ------------------------------------------------------------------ lecture

    public Page<PurchaseOrderResponse> findAll(PurchaseOrderSpecifications.Filter filter, Pageable pageable) {
        Page<PurchaseOrder> page = purchaseOrderRepository.findAll(PurchaseOrderSpecifications.of(filter), pageable);
        Map<Long, Object[]> totals = new HashMap<>();
        List<Long> ids = page.getContent().stream().map(PurchaseOrder::getId).toList();
        if (!ids.isEmpty()) {
            for (Object[] row : lineRepository.totalsByOrder(ids)) {
                totals.put((Long) row[0], row);
            }
        }
        return page.map(po -> {
            Object[] t = totals.get(po.getId());
            return summary(po,
                    t != null ? ((Number) t[1]).longValue() : 0L,
                    t != null ? ((Number) t[2]).longValue() : 0L,
                    t != null ? Currency.toMru(((Number) t[3]).doubleValue()) : 0.0)
                    .build();
        });
    }

    @Transactional(readOnly = true)
    public PurchaseOrderResponse findById(Long id) {
        return toDetail(get(id));
    }

    public List<PurchaseOrderLite> findLite() {
        return purchaseOrderRepository.findLite().stream()
                .map(r -> new PurchaseOrderLite((Long) r[0], (String) r[1], (String) r[2], (PurchaseOrderStatus) r[3]))
                .toList();
    }

    @Transactional(readOnly = true)
    public PurchaseOrder getForExport(Long id) {
        PurchaseOrder po = get(id);
        if (EnumSet.of(PurchaseOrderStatus.DRAFT, PurchaseOrderStatus.SUBMITTED, PurchaseOrderStatus.CANCELLED)
                .contains(po.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.notExportable");
        }
        // Initialise les relations utilisées par l'export hors transaction.
        po.getSupplier().getName();
        if (po.getPermit() != null) {
            po.getPermit().getCode();
        }
        po.getDeliveryLocation().getName();
        po.getLines().forEach(l -> l.getProduct().getName());
        return po;
    }

    // ---------------------------------------------------------------- brouillon

    @Transactional
    public PurchaseOrderResponse create(PurchaseOrderRequest request) {
        User user = currentUser();
        PurchaseOrder po = PurchaseOrder.builder()
                .number(nextNumber(request.getOrderDate()))
                .status(PurchaseOrderStatus.DRAFT)
                .createdBy(user)
                .build();
        apply(po, request);
        purchaseOrderRepository.save(po);
        log(po, PurchaseOrderAction.CREATE, null, PurchaseOrderStatus.DRAFT, null, user);
        return toDetail(po);
    }

    /** Modification libre tant que le PO est en brouillon. */
    @Transactional
    public PurchaseOrderResponse update(Long id, PurchaseOrderRequest request) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.DRAFT), "error.po.notEditable");
        apply(po, request);
        return toDetail(purchaseOrderRepository.save(po));
    }

    @Transactional
    public void delete(Long id) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.DRAFT), "error.po.notDeletable");
        purchaseOrderRepository.delete(po);
    }

    // ------------------------------------------------------------- cycle de vie

    @Transactional
    public PurchaseOrderResponse submit(Long id) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.DRAFT), "error.po.invalidTransition");
        if (po.getLines().isEmpty()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.noLines");
        }
        po.setStatusReason(null);
        return transition(po, PurchaseOrderAction.SUBMIT, PurchaseOrderStatus.SUBMITTED, null);
    }

    /** Réservé à l'ADMIN (contrôlé par le contrôleur). */
    @Transactional
    public PurchaseOrderResponse approve(Long id) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.SUBMITTED), "error.po.invalidTransition");
        po.setApprovedBy(currentUser());
        return transition(po, PurchaseOrderAction.APPROVE, PurchaseOrderStatus.APPROVED, null);
    }

    /** Rejet (ADMIN) : motif obligatoire, le PO repasse en brouillon. */
    @Transactional
    public PurchaseOrderResponse reject(Long id, String reason) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.SUBMITTED), "error.po.invalidTransition");
        String motive = requireReason(reason);
        po.setStatusReason(motive);
        return transition(po, PurchaseOrderAction.REJECT, PurchaseOrderStatus.DRAFT, motive);
    }

    /** Envoi au fournisseur : la date d'envoi est enregistrée. */
    @Transactional
    public PurchaseOrderResponse markSent(Long id) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.APPROVED), "error.po.invalidTransition");
        po.setSentDate(LocalDateTime.now());
        return transition(po, PurchaseOrderAction.SEND, PurchaseOrderStatus.SENT, null);
    }

    /**
     * Réception : chaque ligne reçue crée une entrée (IN) liée au PO, au fournisseur
     * et au permit, valorisée au prix de la ligne (qui alimente le PMP). Une quantité
     * supérieure au reliquat exige une validation explicite.
     */
    @Transactional
    public PurchaseOrderResponse receive(Long id, ReceptionRequest request) {
        PurchaseOrder po = lock(id);
        requireStatus(po, RECEIVABLE, "error.po.notReceivable");
        StorageLocation location = storageLocationService.getActive(request.getStorageLocationId());

        Map<Long, PurchaseOrderLine> lines = po.getLines().stream()
                .collect(Collectors.toMap(PurchaseOrderLine::getId, Function.identity()));
        Set<Long> seen = new HashSet<>();
        int total = 0;
        for (ReceptionRequest.Line r : request.getLines()) {
            PurchaseOrderLine line = lines.get(r.getLineId());
            if (line == null || !seen.add(r.getLineId())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.unknownLine",
                        String.valueOf(r.getLineId()));
            }
            if (r.getQuantity() > line.remainingQuantity() && !request.isConfirmOverReceipt()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.overReceipt",
                        line.getProduct().getReference(), r.getQuantity(), line.remainingQuantity());
            }
            total += r.getQuantity();
        }
        if (total == 0) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.emptyReception");
        }

        User user = currentUser();
        String deliveryReference = blankToNull(request.getDeliveryReference());
        for (ReceptionRequest.Line r : request.getLines()) {
            if (r.getQuantity() == 0) {
                continue;
            }
            PurchaseOrderLine line = lines.get(r.getLineId());
            stockMovementService.recordPurchaseReceipt(po, line, location, r.getQuantity(), deliveryReference, user);
            line.setReceivedQuantity(line.getReceivedQuantity() + r.getQuantity());
        }
        PurchaseOrderStatus next = PurchaseOrderReceiptTracker.receptionStatus(po, po.getStatus());
        return transition(po, PurchaseOrderAction.RECEIVE, next, deliveryReference);
    }

    /**
     * Clôture : après réception complète, ou manuellement avec motif (le reliquat
     * non reçu est alors abandonné).
     */
    @Transactional
    public PurchaseOrderResponse close(Long id, String reason) {
        PurchaseOrder po = lock(id);
        requireStatus(po, EnumSet.of(PurchaseOrderStatus.RECEIVED, PurchaseOrderStatus.PARTIALLY_RECEIVED),
                "error.po.notClosable");
        String motive = po.getStatus() == PurchaseOrderStatus.RECEIVED ? blankToNull(reason) : requireReason(reason);
        po.setStatusReason(motive);
        return transition(po, PurchaseOrderAction.CLOSE, PurchaseOrderStatus.CLOSED, motive);
    }

    /** Annulation avec motif, possible tant qu'aucune réception n'existe. */
    @Transactional
    public PurchaseOrderResponse cancel(Long id, String reason) {
        PurchaseOrder po = lock(id);
        if (po.hasReceptions()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.cancelAfterReception");
        }
        requireStatus(po, CANCELLABLE, "error.po.invalidTransition");
        String motive = requireReason(reason);
        po.setStatusReason(motive);
        return transition(po, PurchaseOrderAction.CANCEL, PurchaseOrderStatus.CANCELLED, motive);
    }

    // ------------------------------------------------------------------- outils

    private void apply(PurchaseOrder po, PurchaseOrderRequest request) {
        Supplier supplier = supplierService.getById(request.getSupplierId());
        Permit permit = request.getPermitId() != null ? permitService.getActive(request.getPermitId()) : null;
        StorageLocation location = storageLocationService.getActive(request.getDeliveryLocationId());
        if (request.getExpectedDate() != null && request.getExpectedDate().isBefore(request.getOrderDate())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.expectedBeforeOrder");
        }
        Set<Long> products = new HashSet<>();
        for (PurchaseOrderRequest.Line line : request.getLines()) {
            if (!products.add(line.getProductId())) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.duplicateProduct");
            }
        }

        po.setSupplier(supplier);
        po.setPermit(permit);
        po.setDeliveryLocation(location);
        po.setOrderDate(request.getOrderDate());
        po.setExpectedDate(request.getExpectedDate());
        po.setComment(blankToNull(request.getComment()));

        // Fusion des lignes par produit (le PO est en brouillon : aucune quantité reçue).
        // Les lignes existantes sont mises à jour en place : supprimer puis réinsérer un
        // même produit violerait l'unicité (Hibernate insère avant de supprimer).
        Map<Long, PurchaseOrderLine> existing = po.getLines().stream()
                .collect(Collectors.toMap(l -> l.getProduct().getId(), Function.identity()));
        po.getLines().removeIf(l -> !products.contains(l.getProduct().getId()));
        for (PurchaseOrderRequest.Line line : request.getLines()) {
            PurchaseOrderLine current = existing.get(line.getProductId());
            if (current != null) {
                current.setOrderedQuantity(line.getQuantity());
                current.setUnitPrice(Currency.toMro(line.getUnitPrice()));
                continue;
            }
            Product product = productRepository.findById(line.getProductId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.product.notFound",
                            String.valueOf(line.getProductId())));
            po.getLines().add(PurchaseOrderLine.builder()
                    .purchaseOrder(po)
                    .product(product)
                    .orderedQuantity(line.getQuantity())
                    .receivedQuantity(0)
                    .unitPrice(Currency.toMro(line.getUnitPrice()))
                    .build());
        }
    }

    /** Numéro PO-AAAA-NNNN, séquence annuelle sous verrou. */
    private String nextNumber(LocalDate orderDate) {
        int year = (orderDate != null ? orderDate : LocalDate.now()).getYear();
        sequenceRepository.ensureYear(year);
        PurchaseOrderSequence sequence = sequenceRepository.findForUpdate(year)
                .orElseThrow(() -> new IllegalStateException("PO sequence missing for " + year));
        sequence.setLastValue(sequence.getLastValue() + 1);
        return format(year, sequence.getLastValue());
    }

    static String format(int year, int value) {
        return String.format("PO-%d-%04d", year, value);
    }

    private PurchaseOrderResponse transition(PurchaseOrder po, PurchaseOrderAction action,
                                             PurchaseOrderStatus to, String comment) {
        PurchaseOrderStatus from = po.getStatus();
        po.setStatus(to);
        purchaseOrderRepository.save(po);
        log(po, action, from, to, comment, currentUser());
        return toDetail(po);
    }

    private void log(PurchaseOrder po, PurchaseOrderAction action, PurchaseOrderStatus from,
                     PurchaseOrderStatus to, String comment, User user) {
        historyRepository.save(PurchaseOrderStatusChange.builder()
                .purchaseOrder(po)
                .action(action)
                .fromStatus(from)
                .toStatus(to)
                .comment(comment)
                .user(user)
                .build());
    }

    private static void requireStatus(PurchaseOrder po, Set<PurchaseOrderStatus> allowed, String code) {
        if (!allowed.contains(po.getStatus())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, code, po.getNumber(), po.getStatus().name());
        }
    }

    private static String requireReason(String reason) {
        String motive = blankToNull(reason);
        if (motive == null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.po.reasonRequired");
        }
        return motive;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private PurchaseOrder get(Long id) {
        return purchaseOrderRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.po.notFound", String.valueOf(id)));
    }

    private PurchaseOrder lock(Long id) {
        return purchaseOrderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.po.notFound", String.valueOf(id)));
    }

    private User currentUser() {
        return userService.getByUsername(SecurityContextHolder.getContext().getAuthentication().getName());
    }

    private PurchaseOrderResponse.PurchaseOrderResponseBuilder summary(PurchaseOrder po, long ordered,
                                                                       long received, double amountMru) {
        return PurchaseOrderResponse.builder()
                .id(po.getId())
                .number(po.getNumber())
                .supplierId(po.getSupplier().getId())
                .supplierName(po.getSupplier().getName())
                .supplierNif(po.getSupplier().getNif())
                .permitId(po.getPermit() != null ? po.getPermit().getId() : null)
                .permitCode(po.getPermit() != null ? po.getPermit().getCode() : null)
                .permitLabel(po.getPermit() != null ? po.getPermit().getLabel() : null)
                .deliveryLocationId(po.getDeliveryLocation().getId())
                .deliveryLocationName(po.getDeliveryLocation().getName())
                .status(po.getStatus())
                .orderDate(po.getOrderDate())
                .expectedDate(po.getExpectedDate())
                .sentDate(po.getSentDate())
                .comment(po.getComment())
                .statusReason(po.getStatusReason())
                .createdBy(po.getCreatedBy().getFullName())
                .approvedBy(po.getApprovedBy() != null ? po.getApprovedBy().getFullName() : null)
                .createdDate(po.getCreatedDate())
                .updatedDate(po.getUpdatedDate())
                .totalAmount(round(amountMru))
                .orderedQuantity(ordered)
                .receivedQuantity(received);
    }

    private PurchaseOrderResponse toDetail(PurchaseOrder po) {
        List<PurchaseOrderResponse.LineResponse> lines = po.getLines().stream()
                .map(l -> {
                    double price = Currency.toMru(l.getUnitPrice());
                    return new PurchaseOrderResponse.LineResponse(l.getId(), l.getProduct().getId(),
                            l.getProduct().getReference(), l.getProduct().getName(), l.getOrderedQuantity(),
                            l.getReceivedQuantity(), l.remainingQuantity(), price, round(price * l.getOrderedQuantity()));
                })
                .toList();
        List<PurchaseOrderResponse.HistoryEntry> history = po.getId() == null ? List.of()
                : historyRepository.findByPurchaseOrderIdOrderByChangedAtAscIdAsc(po.getId()).stream()
                .map(h -> new PurchaseOrderResponse.HistoryEntry(h.getAction(), h.getFromStatus(), h.getToStatus(),
                        h.getComment(), h.getUser().getFullName(), h.getChangedAt()))
                .toList();
        long ordered = po.getLines().stream().mapToLong(PurchaseOrderLine::getOrderedQuantity).sum();
        long received = po.getLines().stream().mapToLong(PurchaseOrderLine::getReceivedQuantity).sum();
        double amount = lines.stream().mapToDouble(PurchaseOrderResponse.LineResponse::amount).sum();
        return summary(po, ordered, received, amount).lines(lines).history(history).build();
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }
}
