package com.montagegold.stock.security;

/**
 * Politique de complexité des mots de passe (CDC 3.1) : au moins 8 caractères,
 * dont au moins une lettre et un chiffre. La règle « différent de l'actuel » est
 * vérifiée par AuthService lors du changement.
 */
public final class PasswordPolicy {

    public static final String REGEX = "^(?=.*[A-Za-z])(?=.*[0-9]).{8,}$";

    /** Variante pour un champ facultatif (vide = inchangé). */
    public static final String OPTIONAL_REGEX = "^$|" + REGEX;

    public static final String MESSAGE = "{validation.password.policy}";

    private PasswordPolicy() {
    }
}
