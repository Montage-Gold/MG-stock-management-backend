package com.montagegold.stock.dto.po;

import com.montagegold.stock.enums.PurchaseOrderAction;
import com.montagegold.stock.enums.PurchaseOrderStatus;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Bon de commande ; montants en MRU. Lignes et historique : fiche détaillée uniquement. */
@Getter
@Setter
@Builder
public class PurchaseOrderResponse {

    private Long id;
    private String number;
    private Long supplierId;
    private String supplierName;
    private String supplierNif;
    private Long permitId;
    private String permitCode;
    private String permitLabel;
    private Long deliveryLocationId;
    private String deliveryLocationName;
    private PurchaseOrderStatus status;
    private LocalDate orderDate;
    private LocalDate expectedDate;
    private LocalDateTime sentDate;
    private String comment;
    private String statusReason;
    private String createdBy;
    private String approvedBy;
    private LocalDateTime createdDate;
    private LocalDateTime updatedDate;
    /** Montant total : somme (quantité commandée x prix unitaire). */
    private Double totalAmount;
    /** Indicateur d'écart commandé / reçu. */
    private Long orderedQuantity;
    private Long receivedQuantity;
    private List<LineResponse> lines;
    private List<HistoryEntry> history;

    public record LineResponse(Long id, Long productId, String productReference, String productName,
                               Integer orderedQuantity, Integer receivedQuantity, Integer remainingQuantity,
                               Double unitPrice, Double amount) {
    }

    public record HistoryEntry(PurchaseOrderAction action, PurchaseOrderStatus fromStatus,
                               PurchaseOrderStatus toStatus, String comment, String userName,
                               LocalDateTime changedAt) {
    }
}
