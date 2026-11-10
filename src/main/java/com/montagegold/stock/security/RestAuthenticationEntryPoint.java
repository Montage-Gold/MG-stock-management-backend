package com.montagegold.stock.security;

import com.montagegold.stock.config.Messages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;

/**
 * Repond 401 avec l'enveloppe JSON standard lorsque le jeton est absent,
 * expire ou invalide : le front detecte cette reponse pour deconnecter l'utilisateur.
 */
@Component
public class RestAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final Messages messages;

    public RestAuthenticationEntryPoint(Messages messages) {
        this.messages = messages;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        writeJson(response, HttpServletResponse.SC_UNAUTHORIZED,
                messages.get(Messages.localeOf(request), "error.unauthorized"));
    }

    static void writeJson(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getWriter().write(String.format(
                "{\"timestamp\":\"%s\",\"status\":%d,\"message\":\"%s\"}",
                Instant.now(), status, message));
    }
}
