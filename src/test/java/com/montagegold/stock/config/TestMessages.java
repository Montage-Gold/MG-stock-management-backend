package com.montagegold.stock.config;

import org.springframework.context.support.ResourceBundleMessageSource;

/** Messages réels (messages*.properties) pour les tests hors contexte Spring. */
public final class TestMessages {

    private TestMessages() {
    }

    public static Messages create() {
        ResourceBundleMessageSource source = new ResourceBundleMessageSource();
        source.setBasename("messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        source.setAlwaysUseMessageFormat(true);
        return new Messages(source);
    }
}
