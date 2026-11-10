package com.montagegold.stock.dto.auth;

import com.montagegold.stock.security.PasswordPolicy;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class ChangePasswordRequest {

    @NotBlank(message = "{validation.required.currentPassword}")
    private String currentPassword;

    @NotBlank(message = "{validation.required.newPassword}")
    @Pattern(regexp = PasswordPolicy.REGEX, message = PasswordPolicy.MESSAGE)
    private String newPassword;
}
