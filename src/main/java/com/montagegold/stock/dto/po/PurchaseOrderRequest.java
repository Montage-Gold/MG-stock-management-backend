package com.montagegold.stock.dto.po;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

/** Création / modification d'un PO (brouillon uniquement). Prix en MRU. */
@Getter
@Setter
public class PurchaseOrderRequest {

    @NotNull(message = "{validation.required.supplier}")
    private Long supplierId;

    /** Optionnel. */
    private Long permitId;

    @NotNull(message = "{validation.required.deliveryLocation}")
    private Long deliveryLocationId;

    @NotNull(message = "{validation.required.orderDate}")
    private LocalDate orderDate;

    private LocalDate expectedDate;

    @Size(max = 255, message = "{validation.size.comment}")
    private String comment;

    @NotEmpty(message = "{validation.required.poLines}")
    @Valid
    private List<Line> lines;

    @Getter
    @Setter
    public static class Line {

        @NotNull(message = "{validation.required.product}")
        private Long productId;

        @NotNull(message = "{validation.required.quantity}")
        @Min(value = 1, message = "{validation.min.quantity}")
        private Integer quantity;

        @NotNull(message = "{validation.required.unitPrice}")
        @DecimalMin(value = "0.0", message = "{validation.min.poUnitPrice}")
        private Double unitPrice;
    }
}
