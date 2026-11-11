package com.montagegold.stock.service;

import com.montagegold.stock.dto.ReportSummary;
import com.montagegold.stock.dto.StockMovementResponse;
import com.montagegold.stock.enums.MovementType;
import com.montagegold.stock.specification.MovementSpecifications.MovementFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * Reporting (CDC 3.6) : rapports filtrés construits uniquement à partir des
 * mouvements de stock, avec les mêmes filtres que l'historique — les totaux
 * sont donc identiques à ceux de l'historique pour les mêmes critères.
 */
@Service
@RequiredArgsConstructor
public class ReportService {

    private final StockMovementService stockMovementService;

    public ReportSummary summary(MovementFilter filter) {
        return summarize(stockMovementService.findAllForExport(filter));
    }

    public List<StockMovementResponse> movements(MovementFilter filter) {
        return stockMovementService.findAllForExport(filter);
    }

    /** Totaux et synthèses par produit et par permit (fonction pure, testée unitairement). */
    public static ReportSummary summarize(List<StockMovementResponse> movements) {
        Accumulator total = new Accumulator();
        Map<Long, Accumulator> byProduct = new LinkedHashMap<>();
        Map<Long, Accumulator> byPermit = new LinkedHashMap<>();
        Map<Long, StockMovementResponse> productSample = new LinkedHashMap<>();
        Map<Long, StockMovementResponse> permitSample = new LinkedHashMap<>();
        Map<Long, Accumulator> byOrder = new LinkedHashMap<>();
        Map<Long, StockMovementResponse> orderSample = new LinkedHashMap<>();

        for (StockMovementResponse m : movements) {
            total.add(m);
            byProduct.computeIfAbsent(m.getProductId(), k -> new Accumulator()).add(m);
            productSample.putIfAbsent(m.getProductId(), m);
            if (m.getPermitId() != null) {
                byPermit.computeIfAbsent(m.getPermitId(), k -> new Accumulator()).add(m);
                permitSample.putIfAbsent(m.getPermitId(), m);
            }
            if (m.getPurchaseOrderId() != null) {
                byOrder.computeIfAbsent(m.getPurchaseOrderId(), k -> new Accumulator()).add(m);
                orderSample.putIfAbsent(m.getPurchaseOrderId(), m);
            }
        }

        List<ReportSummary.Line> products = lines(byProduct, productSample,
                m -> new String[]{m.getProductReference(), m.getProductName(), m.getProductCategory()});
        List<ReportSummary.Line> permits = lines(byPermit, permitSample,
                m -> new String[]{m.getPermitCode(), m.getPermitLabel(), null});

        List<ReportSummary.Line> orders = lines(byOrder, orderSample,
                m -> new String[]{m.getPurchaseOrderNumber(), m.getSupplierName(), null});

        return new ReportSummary(total.totals(), products, permits, orders);
    }

    private static List<ReportSummary.Line> lines(Map<Long, Accumulator> groups,
                                                  Map<Long, StockMovementResponse> samples,
                                                  Function<StockMovementResponse, String[]> describe) {
        return groups.entrySet().stream()
                .map(e -> {
                    String[] d = describe.apply(samples.get(e.getKey()));
                    return e.getValue().line(e.getKey(), d[0], d[1], d[2]);
                })
                .sorted(Comparator.comparing(ReportSummary.Line::key,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
    }

    private static double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** Cumul entrées / sorties (quantités et valeurs MRU). */
    private static final class Accumulator {
        private long count;
        private long inQuantity;
        private double inValue;
        private long outQuantity;
        private double outValue;

        void add(StockMovementResponse m) {
            count++;
            double value = m.getTotalValue() != null ? m.getTotalValue() : 0.0;
            if (m.getType() == MovementType.IN) {
                inQuantity += m.getQuantity();
                inValue += value;
            } else {
                outQuantity += m.getQuantity();
                outValue += value;
            }
        }

        ReportSummary.Totals totals() {
            return new ReportSummary.Totals(count, inQuantity, round(inValue), outQuantity, round(outValue),
                    inQuantity - outQuantity, round(inValue - outValue));
        }

        ReportSummary.Line line(Long id, String key, String label, String detail) {
            return new ReportSummary.Line(id, key, label, detail, count, inQuantity, round(inValue),
                    outQuantity, round(outValue), inQuantity - outQuantity, round(inValue - outValue));
        }
    }
}
