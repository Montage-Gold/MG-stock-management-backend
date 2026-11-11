package com.montagegold.stock.enums;

/** Actions tracées dans l'historique d'un bon de commande. */
public enum PurchaseOrderAction {
    CREATE,
    SUBMIT,
    APPROVE,
    REJECT,
    SEND,
    RECEIVE,
    RECEIPT_CANCELLED,
    CLOSE,
    CANCEL
}
