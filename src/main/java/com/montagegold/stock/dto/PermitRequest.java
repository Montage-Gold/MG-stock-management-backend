package com.montagegold.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PermitRequest {

    @NotBlank(message = "L'identifiant du permit est requis")
    @Size(max = 50, message = "L'identifiant ne doit pas dépasser 50 caractères")
    private String code;

    @Size(max = 150, message = "Le libellé ne doit pas dépasser 150 caractères")
    private String label;

    private boolean active = true;
}
