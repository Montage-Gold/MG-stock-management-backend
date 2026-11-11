package com.montagegold.stock.service;

import com.montagegold.stock.dto.ReportSummary;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.enums.MovementType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Règles du reporting (CDC 3.6). */
class ReportServiceTest {

    private static StockMovementResponse movement(long productId, String reference, MovementType type,
                                                  int quantity, double unitPrice, Long permitId, String permitCode) {
        return StockMovementResponse.builder()
                .productId(productId)
                .productReference(reference)
                .productName("Produit " + reference)
                .productCategory("IT")
                .type(type)
                .quantity(quantity)
                .unitPrice(unitPrice)
                .totalValue(unitPrice * quantity)
                .permitId(permitId)
                .permitCode(permitCode)
                .build();
    }

    @Test
    void totalsAreNetAndIncludeCancellations() {
        List<StockMovementResponse> movements = List.of(
                movement(1, "INF-001", MovementType.IN, 10, 100, null, null),
                movement(1, "INF-001", MovementType.IN, 10, 200, null, null),
                // Annulation de la 2e entrée : contre-mouvement de sortie au même prix.
                movement(1, "INF-001", MovementType.OUT, 10, 200, null, null),
                movement(1, "INF-001", MovementType.OUT, 4, 100, 7L, "PRM-7"));

        ReportSummary.Totals totals = ReportService.summarize(movements).totals();

        assertThat(totals.movementCount()).isEqualTo(4);
        assertThat(totals.inQuantity()).isEqualTo(20);
        assertThat(totals.inValue()).isEqualTo(3000.0);
        assertThat(totals.outQuantity()).isEqualTo(14);
        assertThat(totals.outValue()).isEqualTo(2400.0);
        assertThat(totals.netQuantity()).isEqualTo(6);
        assertThat(totals.netValue()).isEqualTo(600.0);
    }

    @Test
    void summariesGroupByProductAndPermitAndKeepIdentifiersUntranslated() {
        List<StockMovementResponse> movements = List.of(
                movement(2, "MOB-002", MovementType.IN, 5, 10, null, null),
                movement(1, "INF-001", MovementType.OUT, 2, 50, 7L, "PRM-7"),
                movement(1, "INF-001", MovementType.OUT, 1, 50, 8L, "PRM-8"),
                movement(1, "INF-001", MovementType.OUT, 3, 50, 7L, "PRM-7"));

        ReportSummary summary = ReportService.summarize(movements);

        assertThat(summary.byProduct()).extracting(ReportSummary.Line::key).containsExactly("INF-001", "MOB-002");
        ReportSummary.Line inf = summary.byProduct().get(0);
        assertThat(inf.outQuantity()).isEqualTo(6);
        assertThat(inf.netQuantity()).isEqualTo(-6);
        assertThat(inf.detail()).isEqualTo("IT");

        assertThat(summary.byPermit()).extracting(ReportSummary.Line::key).containsExactly("PRM-7", "PRM-8");
        assertThat(summary.byPermit().get(0).outQuantity()).isEqualTo(5);
        assertThat(summary.byPermit().get(0).outValue()).isEqualTo(250.0);
    }

    @Test
    void emptyReport() {
        ReportSummary summary = ReportService.summarize(List.of());
        assertThat(summary.totals().movementCount()).isZero();
        assertThat(summary.byProduct()).isEmpty();
        assertThat(summary.byPermit()).isEmpty();
    }
}
