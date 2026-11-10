package com.montagegold.stock.dto.auth;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LoginRequest {

    @NotBlank(message = "{validation.required.username}")
    private String username;

    @NotBlank(message = "{validation.required.password}")
    private String password;
}
