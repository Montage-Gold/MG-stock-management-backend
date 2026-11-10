package com.montagegold.stock.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "categories")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String name;

    /** Code court unique, préfixe des références produits (ex. INF). */
    @Column(nullable = false, unique = true, length = 10)
    private String code;

    @Column(length = 255)
    private String description;

    /** Dernier numéro attribué dans la séquence de références de la catégorie. */
    @Builder.Default
    @Column(nullable = false)
    private Integer lastSequence = 0;

    @Column(nullable = false)
    private LocalDateTime createdDate;

    @PrePersist
    public void prePersist() {
        this.createdDate = LocalDateTime.now();
    }
}
