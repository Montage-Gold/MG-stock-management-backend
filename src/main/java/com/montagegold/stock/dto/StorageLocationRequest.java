package com.montagegold.stock.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StorageLocationRequest {

    @NotBlank(message = "{validation.required.locationName}")
    @Size(max = 50, message = "{validation.size.name50}")
    private String name;
}
