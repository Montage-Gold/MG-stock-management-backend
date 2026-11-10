package com.montagegold.stock.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/** Montants exprimés en MRU. */
@Getter
@Setter
@Builder
public class ProductResponse {

    private Long id;
    private String reference;
    private String legacyReference;
    private String name;
    private String description;
    private Long categoryId;
    private String category;
    private String categoryCode;
    /** Stock total, tous lieux confondus. */
    private Integer stockQuantity;
    private List<LocationQuantity> stockByLocation;
    private Integer minThreshold;
    /** Prix moyen pondéré (PMP), en lecture seule. */
    private Double averageUnitCost;
    /** Valeur du stock du produit : quantité x PMP. */
    private Double stockValue;
    private boolean inAlert;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;
}
