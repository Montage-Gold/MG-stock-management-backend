package com.montagegold.stock.dto;

import com.montagegold.stock.enums.MovementType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class StockMovementRequest {

    @NotNull(message = "{validation.required.product}")
    private Long productId;

    @NotNull(message = "{validation.required.movementType}")
    private MovementType type;

    @NotNull(message = "{validation.required.quantity}")
    @Min(value = 1, message = "{validation.min.quantity}")
    private Integer quantity;

    /** Lieu de destination (entrée) ou de sortie (sortie). */
    @NotNull(message = "{validation.required.location}")
    private Long storageLocationId;

    /** Obligatoire pour une sortie. */
    private Long permitId;

    @Size(max = 255, message = "{validation.size.comment}")
    private String reason;

    @Size(max = 100, message = "{validation.size.externalReference}")
    private String externalReference;

    @Size(max = 150, message = "{validation.size.recipient}")
    private String recipient;

    private Long supplierId;

    /** Prix unitaire en MRU, optionnel ; à l'entrée il alimente le PMP. Ignoré pour une sortie. */
    @DecimalMin(value = "0.01", message = "{validation.min.unitPrice}")
    private Double unitPrice;
}
