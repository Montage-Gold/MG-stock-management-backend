package com.montagegold.stock.dto;

import com.montagegold.stock.enums.MovementType;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/** Montants exprimés en MRU. */
@Getter
@Setter
@Builder
public class StockMovementResponse {

    private Long id;
    private Long productId;
    private String productName;
    private String productReference;
    private String productCategory;
    private MovementType type;
    private Integer quantity;
    private Long storageLocationId;
    private String storageLocationName;
    private Long permitId;
    private String permitCode;
    private String permitLabel;
    /** Bon de commande à l'origine de l'entrée (réception de PO). */
    private Long purchaseOrderId;
    private String purchaseOrderNumber;
    private String reason;
    private String externalReference;
    private Long supplierId;
    private String supplierNif;
    private String supplierName;
    private String recipient;
    /** Prix de valorisation : prix d'entrée, ou PMP en vigueur pour une sortie. */
    private Double unitPrice;
    /** quantité x prix de valorisation. */
    private Double totalValue;
    private Long userId;
    private String userName;
    private String userFullName;
    private Long reversesId;
    /** Id du contre-mouvement si ce mouvement a été annulé. */
    private Long reversedById;
    private LocalDateTime movementDate;
}
