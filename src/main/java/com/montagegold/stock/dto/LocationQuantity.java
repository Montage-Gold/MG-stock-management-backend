package com.montagegold.stock.dto;

/** Quantité disponible d'un produit dans un lieu de stockage. */
public record LocationQuantity(Long storageLocationId, String storageLocationName, Integer quantity) {
}
