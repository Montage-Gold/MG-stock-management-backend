package com.montagegold.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CategoryRequest {

    @NotBlank(message = "{validation.required.categoryName}")
    @Size(max = 50, message = "{validation.size.categoryName}")
    private String name;

    /** Préfixe des références produits (ex. INF) : 2 à 10 lettres majuscules ou chiffres. */
    @NotBlank(message = "{validation.required.categoryCode}")
    @Pattern(regexp = "^[A-Za-z0-9]{2,10}$",
            message = "{validation.pattern.categoryCode}")
    private String code;

    @Size(max = 255, message = "{validation.size.description255}")
    private String description;
}
