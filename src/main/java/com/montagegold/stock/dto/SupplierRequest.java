package com.montagegold.stock.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SupplierRequest {

    @NotBlank(message = "{validation.required.nif}")
    @Size(max = 50, message = "{validation.size.nif}")
    private String nif;

    @NotBlank(message = "{validation.required.supplierName}")
    @Size(max = 100, message = "{validation.size.name100}")
    private String name;

    @Size(max = 20, message = "{validation.size.phone}")
    private String phone;

    @Email(message = "{validation.email}")
    @Size(max = 100, message = "{validation.size.email}")
    private String email;

    @Size(max = 255, message = "{validation.size.address}")
    private String address;
}
