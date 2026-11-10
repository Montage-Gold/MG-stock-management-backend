package com.montagegold.stock.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.Setter;

/**
 * Création / modification d'un produit. La référence (générée par catégorie),
 * le stock (calculé à partir des mouvements) et le PMP (calculé) ne sont pas saisis.
 */
@Getter
@Setter
public class ProductRequest {

    @NotBlank(message = "Le nom du produit est requis")
    @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
    private String name;

    @Size(max = 255, message = "La description ne doit pas dépasser 255 caractères")
    private String description;

    @NotNull(message = "La catégorie est requise")
    private Long categoryId;

    @NotNull(message = "Le seuil minimum est requis")
    @Min(value = 0, message = "Le seuil minimum ne peut pas être négatif")
    private Integer minThreshold;
}
