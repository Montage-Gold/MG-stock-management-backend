package com.montagegold.stock.dto;

import java.util.List;

/**
 * Synthèse d'un rapport (CDC 3.6) calculée à partir des seuls mouvements de
 * stock, contre-mouvements d'annulation inclus (totaux nets). Valeurs en MRU,
 * au prix de valorisation de chaque mouvement (PMP en vigueur à sa date).
 * Les identifiants (références, codes de permit) ne sont jamais traduits.
 */
public record ReportSummary(Totals totals, List<Line> byProduct, List<Line> byPermit,
                            List<Line> byPurchaseOrder) {

    /** Totaux entrées / sorties / net, en quantité et en valeur. */
    public record Totals(long movementCount, long inQuantity, double inValue,
                         long outQuantity, double outValue, long netQuantity, double netValue) {
    }

    /**
     * Ligne de synthèse : par produit (key = référence, label = nom, detail = catégorie)
     * par permit (key = code, label = libellé) ou par PO (key = numéro, label = fournisseur).
     */
    public record Line(Long id, String key, String label, String detail, long movementCount,
                       long inQuantity, double inValue, long outQuantity, double outValue,
                       long netQuantity, double netValue) {
    }
}
