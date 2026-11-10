package com.montagegold.stock.entity;

import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "products")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Référence générée : code de la catégorie + séquence propre à la catégorie (ex. INF-001). */
    @Column(nullable = false, unique = true, length = 50)
    private String reference;

    /** Référence d'avant la renumérotation par catégorie (traçabilité). */
    @Column(length = 50)
    private String legacyReference;

    @NotBlank(message = "Le nom du produit est requis")
    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 255)
    private String description;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id", nullable = false)
    private Category category;

    /** Stock total, tous lieux confondus (somme des StockBalance). */
    @Builder.Default
    @Min(value = 0, message = "La quantité ne peut pas être négative")
    @Column(nullable = false)
    private Integer stockQuantity = 0;

    @NotNull(message = "Le seuil minimum est requis")
    @Min(value = 0, message = "Le seuil minimum ne peut pas être négatif")
    @Column(nullable = false)
    private Integer minThreshold;

    /** Prix moyen pondéré (PMP) en MRO, tous lieux confondus ; calculé, jamais saisi. */
    @Builder.Default
    @Column(nullable = false)
    private Double averageUnitCost = 0.0;

    @Column(nullable = false)
    private LocalDateTime createdDate;

    @Column
    private LocalDateTime updatedDate;

    @PrePersist
    public void prePersist() {
        this.createdDate = LocalDateTime.now();
    }

    @PreUpdate
    public void preUpdate() {
        this.updatedDate = LocalDateTime.now();
    }
}
