package com.montagegold.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryRequest {

    @NotBlank(message = "Le nom de la catégorie est requis")
    @Size(max = 50, message = "Le nom de la catégorie ne doit pas dépasser 50 caractères")
    private String name;

    /** Préfixe des références produits (ex. INF) : 2 à 10 lettres majuscules ou chiffres. */
    @NotBlank(message = "Le code de la catégorie est requis")
    @Pattern(regexp = "^[A-Za-z0-9]{2,10}$",
            message = "Le code doit contenir 2 à 10 lettres ou chiffres, sans espace")
    private String code;

    @Size(max = 255, message = "La description ne doit pas dépasser 255 caractères")
    private String description;
}
