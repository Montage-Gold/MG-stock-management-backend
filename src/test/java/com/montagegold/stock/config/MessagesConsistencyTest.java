package com.montagegold.stock.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/** Les deux langues de l'API (CDC 3.10) doivent définir exactement les mêmes clés. */
class MessagesConsistencyTest {

    private static Properties load(String name) throws IOException {
        Properties properties = new Properties();
        try (var reader = new InputStreamReader(
                MessagesConsistencyTest.class.getResourceAsStream("/" + name), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }

    @Test
    void frenchAndEnglishHaveTheSameKeys() throws IOException {
        Properties fr = load("messages.properties");
        Properties en = load("messages_en.properties");
        assertThat(en.stringPropertyNames()).containsExactlyInAnyOrderElementsOf(fr.stringPropertyNames());
    }

    @Test
    void englishIsResolvedAndFrenchIsTheDefault() {
        Messages messages = TestMessages.create();
        assertThat(messages.get(java.util.Locale.ENGLISH, "error.movement.alreadyCancelled"))
                .isEqualTo("This movement has already been cancelled");
        assertThat(messages.get(java.util.Locale.GERMAN, "error.movement.alreadyCancelled"))
                .isEqualTo("Ce mouvement a déjà été annulé");
    }
}
