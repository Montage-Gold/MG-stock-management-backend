package com.montagegold.stock.service;

import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.entity.PurchaseOrderLine;
import com.montagegold.stock.entity.PurchaseOrderStatusChange;
import com.montagegold.stock.entity.User;
import com.montagegold.stock.enums.PurchaseOrderAction;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import com.montagegold.stock.repository.PurchaseOrderLineRepository;
import com.montagegold.stock.repository.PurchaseOrderRepository;
import com.montagegold.stock.repository.PurchaseOrderStatusChangeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Suivi des quantités reçues d'un PO lorsqu'une entrée issue d'une réception
 * est annulée (contre-mouvement) : la quantité reçue de la ligne diminue et le
 * statut redevient « partiellement reçu » ou « envoyé ». Utilisé par
 * StockMovementService (sans dépendance circulaire avec PurchaseOrderService).
 */
@Component
@RequiredArgsConstructor
public class PurchaseOrderReceiptTracker {

    private final PurchaseOrderRepository purchaseOrderRepository;
    private final PurchaseOrderLineRepository lineRepository;
    private final PurchaseOrderStatusChangeRepository historyRepository;

    public void receiptCancelled(Long purchaseOrderId, Long productId, int quantity, User user, String comment) {
        PurchaseOrder po = purchaseOrderRepository.findByIdForUpdate(purchaseOrderId).orElse(null);
        if (po == null) {
            return;
        }
        PurchaseOrderLine line = lineRepository.findByPurchaseOrderIdAndProductId(purchaseOrderId, productId)
                .orElse(null);
        if (line != null) {
            line.setReceivedQuantity(Math.max(0, line.getReceivedQuantity() - quantity));
        }
        PurchaseOrderStatus from = po.getStatus();
        PurchaseOrderStatus to = receptionStatus(po, from);
        po.setStatus(to);
        historyRepository.save(PurchaseOrderStatusChange.builder()
                .purchaseOrder(po)
                .action(PurchaseOrderAction.RECEIPT_CANCELLED)
                .fromStatus(from)
                .toStatus(to)
                .comment(comment)
                .user(user)
                .build());
    }

    /** Statut après une variation des quantités reçues (inchangé si clôturé ou annulé). */
    static PurchaseOrderStatus receptionStatus(PurchaseOrder po, PurchaseOrderStatus current) {
        if (current == PurchaseOrderStatus.CLOSED || current == PurchaseOrderStatus.CANCELLED) {
            return current;
        }
        if (po.isFullyReceived()) {
            return PurchaseOrderStatus.RECEIVED;
        }
        return po.hasReceptions() ? PurchaseOrderStatus.PARTIALLY_RECEIVED : PurchaseOrderStatus.SENT;
    }
}
