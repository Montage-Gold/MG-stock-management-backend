package com.montagegold.stock.dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
public class PermitResponse {

    private Long id;
    private String code;
    private String label;
    private boolean active;
    /** Utilisé par au moins un mouvement : suppression impossible, désactivation seulement. */
    private boolean used;
    private LocalDateTime createdDate;
}
