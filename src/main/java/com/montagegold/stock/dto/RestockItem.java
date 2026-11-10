package com.montagegold.stock.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/** Ligne de la liste de réapprovisionnement du tableau de bord (CDC 3.5). */
@Getter
@Setter
@Builder
public class RestockItem {

    private Long productId;
    private String reference;
    private String name;
    private String category;
    private Integer stockQuantity;
    private Integer minThreshold;
    /** Quantité manquante pour remonter au-dessus du seuil : seuil - stock + 1. */
    private Integer missingQuantity;
    private List<LocationQuantity> stockByLocation;
    /** Fournisseur le plus fréquent des entrées du produit, si disponible. */
    private Long usualSupplierId;
    private String usualSupplierName;
    /** PMP en MRU. */
    private Double averageUnitCost;
}
