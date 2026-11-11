package com.montagegold.stock.dto.po;

import com.montagegold.stock.enums.PurchaseOrderStatus;

/** Vue légère pour les listes de filtres. */
public record PurchaseOrderLite(Long id, String number, String supplierName, PurchaseOrderStatus status) {
}
