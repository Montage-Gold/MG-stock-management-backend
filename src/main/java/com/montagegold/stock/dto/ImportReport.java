package com.montagegold.stock.dto;

import java.util.List;

/**
 * Résultat d'un import Excel : compteurs et erreurs ligne par ligne
 * (numéro de ligne tel qu'affiché dans Excel, en-tête = ligne 1).
 */
public record ImportReport(int total, int created, int updated, int skipped, List<RowError> errors) {

    public record RowError(int row, String message) {
    }
}
