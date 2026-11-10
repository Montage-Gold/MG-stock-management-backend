package com.montagegold.stock.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Vue allégée pour les listes déroulantes et la recherche avec suggestions
 * (sélection du produit d'un mouvement).
 */
@Getter
@Setter
@Builder
public class ProductLiteResponse {

    private Long id;
    private String reference;
    private String name;
    private String description;
    private String category;
    private Integer stockQuantity;
    /** Renseigné par la recherche avec suggestions uniquement. */
    private List<LocationQuantity> stockByLocation;
}
