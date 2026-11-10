package com.montagegold.stock.dto;

/** Auteur de mouvements, pour le filtre « utilisateur » de l'historique. */
public record UserLiteResponse(Long id, String username, String fullName) {
}
