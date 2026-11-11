package com.montagegold.stock.dto.po;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.util.List;

/**
 * Réception (partielle ou totale) d'un PO : quantités livrées par ligne et lieu
 * de stockage. Chaque ligne reçue crée une entrée (IN) liée au PO.
 */
@Getter
@Setter
public class ReceptionRequest {

    @NotNull(message = "{validation.required.location}")
    private Long storageLocationId;

    /** N° de bon de livraison, reporté en référence externe des entrées. */
    @Size(max = 100, message = "{validation.size.externalReference}")
    private String deliveryReference;

    /** Validation explicite d'une réception supérieure à la quantité commandée. */
    private boolean confirmOverReceipt;

    @NotEmpty(message = "{validation.required.receptionLines}")
    @Valid
    private List<Line> lines;

    @Getter
    @Setter
    public static class Line {

        @NotNull(message = "{validation.required.poLine}")
        private Long lineId;

        @NotNull(message = "{validation.required.quantity}")
        @Min(value = 0, message = "{validation.min.receivedQuantity}")
        private Integer quantity;
    }
}
