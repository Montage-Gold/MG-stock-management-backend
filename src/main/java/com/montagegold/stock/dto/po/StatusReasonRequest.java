package com.montagegold.stock.dto.po;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

/** Motif d'un rejet, d'une annulation ou d'une clôture manuelle. */
@Getter
@Setter
public class StatusReasonRequest {

    @Size(max = 255, message = "{validation.size.reason}")
    private String reason;
}
