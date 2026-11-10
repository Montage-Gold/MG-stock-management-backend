package com.montagegold.stock.config;

import com.montagegold.stock.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Résolution des textes de l'API dans la langue de la requête (en-tête
 * Accept-Language envoyé par l'interface ; français par défaut).
 */
@Component
@RequiredArgsConstructor
public class Messages {

    private final MessageSource messageSource;

    /** Langue par défaut de l'application (CDC 3.10). */
    public static final Locale DEFAULT_LOCALE = Locale.FRENCH;

    /**
     * Langue d'une requête traitée hors Spring MVC (filtres de sécurité) :
     * Accept-Language si présent, français sinon.
     */
    public static Locale localeOf(HttpServletRequest request) {
        return request.getHeader("Accept-Language") != null ? request.getLocale() : DEFAULT_LOCALE;
    }

    public String get(String code, Object... args) {
        return get(LocaleContextHolder.getLocale(), code, args);
    }

    public String get(Locale locale, String code, Object... args) {
        return messageSource.getMessage(code, args, code, locale);
    }

    public String get(BusinessException exception) {
        return get(exception.getCode(), exception.getArgs());
    }
}
