package com.montagegold.stock.dto.auth;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

/** Choix de la langue de l'interface, mémorisé dans le profil (fr ou en). */
@Getter
@Setter
public class LanguageRequest {

    @NotBlank(message = "{validation.language}")
    @Pattern(regexp = "^(fr|en)$", message = "{validation.language}")
    private String language;
}
