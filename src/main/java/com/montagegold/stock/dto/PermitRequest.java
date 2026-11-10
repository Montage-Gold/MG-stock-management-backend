package com.montagegold.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class PermitRequest {

    @NotBlank(message = "{validation.required.permitCode}")
    @Size(max = 50, message = "{validation.size.permitCode}")
    private String code;

    @Size(max = 150, message = "{validation.size.label}")
    private String label;

    private boolean active = true;
}
