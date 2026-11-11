package com.montagegold.stock.service;

import com.montagegold.stock.config.Messages;
import com.montagegold.stock.dto.StockMovementRequest;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.dto.UserLiteResponse;
import com.montagegold.stock.entity.Permit;
import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.entity.PurchaseOrderLine;
import com.montagegold.stock.entity.Product;
import com.montagegold.stock.entity.StockBalance;
import com.montagegold.stock.entity.StockMovement;
import com.montagegold.stock.entity.StorageLocation;
import com.montagegold.stock.entity.Supplier;
import com.montagegold.stock.entity.User;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.exception.BusinessException;
import com.montagegold.stock.repository.ProductRepository;
import com.montagegold.stock.repository.StockBalanceRepository;
import com.montagegold.stock.repository.StockMovementRepository;
import com.montagegold.stock.repository.SupplierRepository;
import com.montagegold.stock.specification.MovementSpecifications;
import com.montagegold.stock.specification.MovementSpecifications.MovementFilter;
import com.montagegold.stock.util.Currency;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Mouvements de stock (CDC 3.4) : entrées / sorties par lieu de stockage,
 * valorisation au prix moyen pondéré (PMP) et annulation par contre-mouvement.
 *
 * Toutes les opérations qui modifient le stock verrouillent la ligne du produit
 * (PESSIMISTIC_WRITE) : les soldes par lieu, le stock total et le PMP d'un même
 * produit sont donc toujours mis à jour de façon atomique et sérialisée.
 */
@Service
@RequiredArgsConstructor
public class StockMovementService {

    private static final Sort HISTORY_SORT = Sort.by(Sort.Direction.DESC, "movementDate", "id");

    private final StockMovementRepository movementRepository;
    private final ProductRepository productRepository;
    private final SupplierRepository supplierRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final StorageLocationService storageLocationService;
    private final PermitService permitService;
    private final UserService userService;
    private final Messages messages;
    private final PurchaseOrderReceiptTracker receiptTracker;

    // ------------------------------------------------------------------ lecture

    public Page<StockMovementResponse> findAll(MovementFilter filter, Pageable pageable) {
        Page<StockMovement> page = movementRepository.findAll(MovementSpecifications.of(filter), pageable);
        Map<Long, Long> reversals = reversalsOf(page.getContent());
        return page.map(m -> toResponse(m, reversals));
    }

    /** Export complet sans pagination : l'export ne doit jamais être tronqué silencieusement. */
    public List<StockMovementResponse> findAllForExport(MovementFilter filter) {
        List<StockMovement> movements = movementRepository.findAll(MovementSpecifications.of(filter), HISTORY_SORT);
        Map<Long, Long> reversals = reversalsOf(movements);
        return movements.stream().map(m -> toResponse(m, reversals)).toList();
    }

    /** Auteurs de mouvements, pour le filtre « utilisateur » de l'historique. */
    public List<UserLiteResponse> findAuthors() {
        return movementRepository.findAuthors().stream()
                .map(r -> new UserLiteResponse((Long) r[0], (String) r[1], (String) r[2]))
                .sorted(Comparator.comparing(UserLiteResponse::fullName, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    // ------------------------------------------------------------ enregistrement

    @Transactional
    public StockMovementResponse record(StockMovementRequest request) {
        Product product = lockProduct(request.getProductId());
        StorageLocation location = storageLocationService.getActive(request.getStorageLocationId());
        User user = currentUser();

        StockMovement.StockMovementBuilder movement = StockMovement.builder()
                .product(product)
                .type(request.getType())
                .quantity(request.getQuantity())
                .storageLocation(location)
                .reason(blankToNull(request.getReason()))
                .externalReference(blankToNull(request.getExternalReference()))
                .user(user);

        if (request.getType() == MovementType.IN) {
            if (request.getSupplierId() == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.supplierRequired");
            }
            Supplier supplier = supplierRepository.findById(request.getSupplierId())
                    .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.supplier.notFound", String.valueOf(request.getSupplierId())));
            // Entrée sans prix : valorisée au PMP courant (CDC 3.2).
            double priceMro = request.getUnitPrice() != null
                    ? Currency.toMro(request.getUnitPrice())
                    : product.getAverageUnitCost();
            applyEntry(product, location, request.getQuantity(), priceMro);
            movement.supplier(supplier).unitPrice(priceMro);
        } else {
            if (request.getRecipient() == null || request.getRecipient().isBlank()) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.recipientRequired");
            }
            if (request.getPermitId() == null) {
                throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.permitRequired");
            }
            Permit permit = permitService.getActive(request.getPermitId());
            // Une sortie ne modifie pas le PMP : elle est valorisée au PMP en vigueur.
            double priceMro = product.getAverageUnitCost();
            applyExit(product, location, request.getQuantity());
            movement.recipient(request.getRecipient().trim()).permit(permit).unitPrice(priceMro);
        }

        StockMovement saved = movementRepository.save(movement.build());
        return toResponse(saved, Map.of());
    }

    /**
     * Entrée « Inventaire initial » d'un produit importé (CDC 3.2). Le produit
     * vient d'être créé dans la même transaction : aucun autre accès concurrent.
     */
    @Transactional
    public void recordInitialInventory(Product product, StorageLocation location, int quantity, double priceMro) {
        applyEntry(product, location, quantity, priceMro);
        movementRepository.save(StockMovement.builder()
                .product(product)
                .type(MovementType.IN)
                .quantity(quantity)
                .storageLocation(location)
                .reason(messages.get("movement.reason.initialInventory"))
                .unitPrice(priceMro)
                .user(currentUser())
                .build());
    }

    /**
     * Entrée issue d'une réception de PO (CDC 3.7) : liée au PO, à son fournisseur
     * et à son permit, valorisée au prix de la ligne (qui alimente le PMP).
     */
    @Transactional
    public void recordPurchaseReceipt(PurchaseOrder po, PurchaseOrderLine line, StorageLocation location,
                                      int quantity, String deliveryReference, User user) {
        Product product = lockProduct(line.getProduct().getId());
        applyEntry(product, location, quantity, line.getUnitPrice());
        movementRepository.save(StockMovement.builder()
                .product(product)
                .type(MovementType.IN)
                .quantity(quantity)
                .storageLocation(location)
                .supplier(po.getSupplier())
                .permit(po.getPermit())
                .purchaseOrder(po)
                .reason(messages.get("movement.reason.poReceipt", po.getNumber()))
                .externalReference(deliveryReference)
                .unitPrice(line.getUnitPrice())
                .user(user)
                .build());
    }

    // ---------------------------------------------------------------- annulation

    /**
     * Annulation : un contre-mouvement inverse, lié à l'original, dans le même lieu.
     * Le PMP est ensuite recalculé à partir de l'historique (CDC 3.2).
     */
    @Transactional
    public StockMovementResponse cancel(Long id, String reason) {
        StockMovement original = movementRepository.findById(id)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.movement.notFound", String.valueOf(id)));

        if (original.getReverses() != null) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.correctionNotCancellable");
        }
        if (movementRepository.existsByReversesId(original.getId())) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.alreadyCancelled");
        }

        Product product = lockProduct(original.getProduct().getId());
        StorageLocation location = original.getStorageLocation();
        MovementType inverse = original.getType() == MovementType.IN ? MovementType.OUT : MovementType.IN;

        if (inverse == MovementType.OUT) {
            applyExit(product, location, original.getQuantity());
        } else {
            changeBalance(product, location, original.getQuantity());
            product.setStockQuantity(product.getStockQuantity() + original.getQuantity());
        }

        StockMovement correction = movementRepository.saveAndFlush(StockMovement.builder()
                .product(product)
                .type(inverse)
                .quantity(original.getQuantity())
                .storageLocation(location)
                .permit(original.getPermit())
                .supplier(original.getSupplier())
                .recipient(original.getRecipient())
                .reason(reason != null && !reason.isBlank()
                        ? reason.trim()
                        : messages.get("movement.reason.cancellation", String.valueOf(original.getId())))
                .externalReference(original.getExternalReference())
                .purchaseOrder(original.getPurchaseOrder())
                .unitPrice(original.getUnitPrice())
                .reverses(original)
                .user(currentUser())
                .build());

        // Entrée issue d'une réception de PO : la quantité reçue de la ligne diminue.
        if (original.getPurchaseOrder() != null && original.getType() == MovementType.IN) {
            receiptTracker.receiptCancelled(original.getPurchaseOrder().getId(), product.getId(),
                    original.getQuantity(), correction.getUser(),
                    messages.get("movement.reason.cancellation", String.valueOf(original.getId())));
        }

        product.setAverageUnitCost(recomputeAverageCost(product.getId()));
        return toResponse(correction, Map.of());
    }

    /**
     * PMP recalculé en rejouant l'historique du produit, sans les mouvements
     * annulés ni leurs contre-mouvements :
     * PMP = (Q stock x PMP + Q entrée x P entrée) / (Q stock + Q entrée) à chaque entrée.
     */
    double recomputeAverageCost(Long productId) {
        List<StockMovement> history = movementRepository.findByProductIdOrderByMovementDateAscIdAsc(productId);
        Set<Long> reversed = new HashSet<>();
        for (StockMovement m : history) {
            if (m.getReverses() != null) {
                reversed.add(m.getReverses().getId());
            }
        }
        long quantity = 0;
        double average = 0.0;
        for (StockMovement m : history) {
            if (m.getReverses() != null || reversed.contains(m.getId())) {
                continue;
            }
            if (m.getType() == MovementType.IN) {
                average = weightedAverage(quantity, average, m.getQuantity(), m.getUnitPrice());
                quantity += m.getQuantity();
            } else {
                quantity = Math.max(0, quantity - m.getQuantity());
            }
        }
        return average;
    }

    static double weightedAverage(long stockQuantity, double currentAverage, int entryQuantity, double entryPrice) {
        long total = stockQuantity + entryQuantity;
        if (total <= 0) {
            return currentAverage;
        }
        return (stockQuantity * currentAverage + entryQuantity * entryPrice) / total;
    }

    // ----------------------------------------------------------- stock par lieu

    private void applyEntry(Product product, StorageLocation location, int quantity, double priceMro) {
        product.setAverageUnitCost(weightedAverage(
                product.getStockQuantity(), product.getAverageUnitCost(), quantity, priceMro));
        product.setStockQuantity(product.getStockQuantity() + quantity);
        changeBalance(product, location, quantity);
    }

    /** Contrôle bloquant : une sortie ne rend jamais négatif le stock du lieu concerné. */
    private void applyExit(Product product, StorageLocation location, int quantity) {
        StockBalance balance = stockBalanceRepository
                .findByProductIdAndStorageLocationId(product.getId(), location.getId())
                .orElse(null);
        int available = balance != null ? balance.getQuantity() : 0;
        if (available < quantity) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "error.movement.insufficientStock", product.getName(), location.getName(), available, quantity);
        }
        balance.setQuantity(available - quantity);
        product.setStockQuantity(product.getStockQuantity() - quantity);
    }

    private void changeBalance(Product product, StorageLocation location, int delta) {
        StockBalance balance = stockBalanceRepository
                .findByProductIdAndStorageLocationId(product.getId(), location.getId())
                .orElseGet(() -> StockBalance.builder().product(product).storageLocation(location).quantity(0).build());
        balance.setQuantity(balance.getQuantity() + delta);
        stockBalanceRepository.save(balance);
    }

    // ------------------------------------------------------------------- outils

    private Product lockProduct(Long productId) {
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new BusinessException(HttpStatus.NOT_FOUND, "error.product.notFound", String.valueOf(productId)));
    }

    private User currentUser() {
        Object principal = SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        String username = principal instanceof UserDetails userDetails
                ? userDetails.getUsername()
                : principal.toString();
        return userService.getByUsername(username);
    }

    private Map<Long, Long> reversalsOf(List<StockMovement> movements) {
        if (movements.isEmpty()) {
            return Map.of();
        }
        Map<Long, Long> reversals = new HashMap<>();
        for (Object[] row : movementRepository.findReversals(movements.stream().map(StockMovement::getId).toList())) {
            reversals.put((Long) row[0], (Long) row[1]);
        }
        return reversals;
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private StockMovementResponse toResponse(StockMovement m, Map<Long, Long> reversals) {
        Double unitPrice = Currency.toMru(m.getUnitPrice());
        return StockMovementResponse.builder()
                .id(m.getId())
                .productId(m.getProduct().getId())
                .productName(m.getProduct().getName())
                .productReference(m.getProduct().getReference())
                .productCategory(m.getProduct().getCategory() != null ? m.getProduct().getCategory().getName() : null)
                .type(m.getType())
                .quantity(m.getQuantity())
                .storageLocationId(m.getStorageLocation().getId())
                .storageLocationName(m.getStorageLocation().getName())
                .permitId(m.getPermit() != null ? m.getPermit().getId() : null)
                .permitCode(m.getPermit() != null ? m.getPermit().getCode() : null)
                .permitLabel(m.getPermit() != null ? m.getPermit().getLabel() : null)
                .reason(m.getReason())
                .externalReference(m.getExternalReference())
                .supplierId(m.getSupplier() != null ? m.getSupplier().getId() : null)
                .supplierNif(m.getSupplier() != null ? m.getSupplier().getNif() : null)
                .supplierName(m.getSupplier() != null ? m.getSupplier().getName() : null)
                .recipient(m.getRecipient())
                .unitPrice(unitPrice)
                .totalValue(unitPrice != null ? unitPrice * m.getQuantity() : null)
                .userId(m.getUser().getId())
                .userName(m.getUser().getUsername())
                .userFullName(m.getUser().getFullName())
                .purchaseOrderId(m.getPurchaseOrder() != null ? m.getPurchaseOrder().getId() : null)
                .purchaseOrderNumber(m.getPurchaseOrder() != null ? m.getPurchaseOrder().getNumber() : null)
                .reversesId(m.getReverses() != null ? m.getReverses().getId() : null)
                .reversedById(reversals.get(m.getId()))
                .movementDate(m.getMovementDate())
                .build();
    }
}
