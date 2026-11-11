package com.montagegold.stock.enums;

/**
 * Cycle de vie d'un bon de commande (CDC 3.7). Le rejet n'est pas un statut :
 * il renvoie le PO en brouillon (tracé dans l'historique).
 */
public enum PurchaseOrderStatus {
    DRAFT,
    SUBMITTED,
    APPROVED,
    SENT,
    PARTIALLY_RECEIVED,
    RECEIVED,
    CLOSED,
    CANCELLED
}
