package com.montagegold.stock.security;

import com.montagegold.stock.config.Messages;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** Repond 403 avec l'enveloppe JSON standard (role insuffisant). */
@Component
public class RestAccessDeniedHandler implements AccessDeniedHandler {

    private final Messages messages;

    public RestAccessDeniedHandler(Messages messages) {
        this.messages = messages;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        RestAuthenticationEntryPoint.writeJson(response, HttpServletResponse.SC_FORBIDDEN,
                messages.get(Messages.localeOf(request), "error.forbidden"));
    }
}
