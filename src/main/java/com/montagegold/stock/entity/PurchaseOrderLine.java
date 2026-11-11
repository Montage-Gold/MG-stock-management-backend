package com.montagegold.stock.entity;

import jakarta.persistence.*;
import lombok.*;

/** Ligne de bon de commande : produit, quantités commandée / reçue, prix unitaire (MRO). */
@Entity
@Table(name = "purchase_order_lines")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PurchaseOrderLine {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "purchase_order_id", nullable = false)
    private PurchaseOrder purchaseOrder;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    @Column(nullable = false)
    private Integer orderedQuantity;

    @Builder.Default
    @Column(nullable = false)
    private Integer receivedQuantity = 0;

    /** Prix unitaire en MRO : alimente le prix d'entrée, donc le PMP. */
    @Column(nullable = false)
    private Double unitPrice;

    public int remainingQuantity() {
        return Math.max(0, orderedQuantity - receivedQuantity);
    }
}
