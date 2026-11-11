package com.montagegold.stock.service;

import com.montagegold.stock.dto.ReportSummary;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.entity.PurchaseOrder;
import com.montagegold.stock.entity.PurchaseOrderLine;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Règles des bons de commande (CDC 3.7). */
class PurchaseOrderRulesTest {

    private static PurchaseOrder order(int... orderedThenReceived) {
        PurchaseOrder po = PurchaseOrder.builder().build();
        for (int i = 0; i < orderedThenReceived.length; i += 2) {
            po.getLines().add(PurchaseOrderLine.builder()
                    .orderedQuantity(orderedThenReceived[i])
                    .receivedQuantity(orderedThenReceived[i + 1])
                    .unitPrice(100.0)
                    .build());
        }
        return po;
    }

    @Test
    void numberIsYearPlusFourDigitSequence() {
        assertThat(PurchaseOrderService.format(2026, 1)).isEqualTo("PO-2026-0001");
        assertThat(PurchaseOrderService.format(2026, 12345)).isEqualTo("PO-2026-12345");
    }

    @Test
    void statusFollowsReceivedQuantities() {
        assertThat(PurchaseOrderReceiptTracker.receptionStatus(order(10, 0, 5, 0), PurchaseOrderStatus.SENT))
                .isEqualTo(PurchaseOrderStatus.SENT);
        assertThat(PurchaseOrderReceiptTracker.receptionStatus(order(10, 4, 5, 0), PurchaseOrderStatus.SENT))
                .isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        assertThat(PurchaseOrderReceiptTracker.receptionStatus(order(10, 10, 5, 6), PurchaseOrderStatus.PARTIALLY_RECEIVED))
                .isEqualTo(PurchaseOrderStatus.RECEIVED);
        // Annulation d'une réception : un PO reçu redevient partiellement reçu.
        assertThat(PurchaseOrderReceiptTracker.receptionStatus(order(10, 3, 5, 5), PurchaseOrderStatus.RECEIVED))
                .isEqualTo(PurchaseOrderStatus.PARTIALLY_RECEIVED);
        // Un PO clôturé ne change plus de statut.
        assertThat(PurchaseOrderReceiptTracker.receptionStatus(order(10, 3), PurchaseOrderStatus.CLOSED))
                .isEqualTo(PurchaseOrderStatus.CLOSED);
    }

    @Test
    void remainingQuantityNeverNegative() {
        PurchaseOrderLine line = PurchaseOrderLine.builder().orderedQuantity(5).receivedQuantity(7).build();
        assertThat(line.remainingQuantity()).isZero();
    }

    @Test
    void reportGroupsReceiptsByPurchaseOrder() {
        StockMovementResponse receipt = StockMovementResponse.builder()
                .productId(1L).productReference("INF-001").type(MovementType.IN).quantity(4)
                .unitPrice(150.0).totalValue(600.0)
                .purchaseOrderId(9L).purchaseOrderNumber("PO-2026-0001").supplierName("Fournisseur A")
                .build();
        StockMovementResponse manual = StockMovementResponse.builder()
                .productId(1L).productReference("INF-001").type(MovementType.IN).quantity(1)
                .unitPrice(150.0).totalValue(150.0)
                .build();

        ReportSummary summary = ReportService.summarize(List.of(receipt, manual));

        assertThat(summary.byPurchaseOrder()).hasSize(1);
        ReportSummary.Line line = summary.byPurchaseOrder().get(0);
        assertThat(line.key()).isEqualTo("PO-2026-0001");
        assertThat(line.label()).isEqualTo("Fournisseur A");
        assertThat(line.inQuantity()).isEqualTo(4);
        assertThat(line.inValue()).isEqualTo(600.0);
        assertThat(summary.totals().inQuantity()).isEqualTo(5);
    }
}
