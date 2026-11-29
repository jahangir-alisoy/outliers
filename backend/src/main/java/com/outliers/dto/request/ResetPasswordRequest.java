package com.outliers.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ResetPasswordRequest(@NotBlank @Email @Size(max = 160) String email,
                                   @NotBlank @Size(max = 12) String code,
                                   @NotBlank @Size(min = 6, max = 100) String password) {
}
