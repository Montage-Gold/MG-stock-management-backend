package com.montagegold.stock.util;

/**
 * Conversion monétaire centralisée (CDC 3.2) : les montants sont stockés en
 * MRO (devise de base) et exposés en MRU dans l'API et l'interface.
 * 1 MRU = 10 MRO.
 */
public final class Currency {

    public static final double MRO_PER_MRU = 10.0;

    private Currency() {
    }

    /** MRU (saisie / affichage) vers MRO (stockage). */
    public static Double toMro(Double mru) {
        return mru == null ? null : mru * MRO_PER_MRU;
    }

    /** MRO (stockage) vers MRU (saisie / affichage). */
    public static Double toMru(Double mro) {
        return mro == null ? null : mro / MRO_PER_MRU;
    }
}
