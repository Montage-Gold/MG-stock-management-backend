package com.montagegold.stock.entity;

import jakarta.persistence.*;
import lombok.*;

/** Compteur annuel des numéros de PO (PO-AAAA-NNNN). */
@Entity
@Table(name = "purchase_order_sequences")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PurchaseOrderSequence {

    @Id
    private Integer year;

    @Column(name = "last_value", nullable = false)
    private Integer lastValue;
}
