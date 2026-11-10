package com.montagegold.stock.exception;

import org.springframework.http.HttpStatus;

/**
 * Erreur métier portant une clé de message (messages*.properties) et ses
 * paramètres : le texte est résolu dans la langue de la requête (CDC 3.10).
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String code;
    private final transient Object[] args;

    public BusinessException(HttpStatus status, String code, Object... args) {
        super(code);
        this.status = status;
        this.code = code;
        this.args = args;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getCode() {
        return code;
    }

    public Object[] getArgs() {
        return args.clone();
    }
}
