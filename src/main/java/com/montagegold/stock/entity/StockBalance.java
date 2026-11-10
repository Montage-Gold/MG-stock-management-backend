package com.montagegold.stock.entity;

import jakarta.persistence.*;
import lombok.*;

/**
 * Quantité disponible d'un produit dans un lieu de stockage. Mise à jour
 * uniquement par les mouvements (sous verrou du produit), jamais saisie.
 */
@Entity
@Table(name = "stock_balances",
        uniqueConstraints = @UniqueConstraint(columnNames = {"product_id", "storage_location_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class StockBalance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "storage_location_id", nullable = false)
    private StorageLocation storageLocation;

    @Builder.Default
    @Column(nullable = false)
    private Integer quantity = 0;
}
