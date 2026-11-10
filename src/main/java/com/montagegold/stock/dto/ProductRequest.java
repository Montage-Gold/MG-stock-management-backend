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

    @NotBlank(message = "{validation.required.productName}")
    @Size(max = 100, message = "{validation.size.name100}")
    private String name;

    @Size(max = 255, message = "{validation.size.description255}")
    private String description;

    @NotNull(message = "{validation.required.category}")
    private Long categoryId;

    @NotNull(message = "{validation.required.minThreshold}")
    @Min(value = 0, message = "{validation.min.minThreshold}")
    private Integer minThreshold;
}
