package com.montagegold.stock.dto;

/**
 * Ligne lue dans le fichier d'import des produits (numéro de ligne Excel,
 * en-tête = ligne 1). Le prix est en MRU. {@code parseError} est renseigné
 * lorsqu'une cellule n'a pas pu être lue (ex. texte dans une colonne numérique).
 */
public record ProductImportRow(int row, String name, String description, String category,
                               Integer minThreshold, Integer initialQuantity, String storageLocation,
                               Double unitPrice, String parseError) {
}
