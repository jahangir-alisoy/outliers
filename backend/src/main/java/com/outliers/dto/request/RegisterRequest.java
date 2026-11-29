package com.outliers.dto.request;

import com.outliers.util.enums.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RegisterRequest(@NotBlank @Email @Size(max = 160) String email,
                              @NotBlank @Size(min = 6, max = 100) String password,
                              @NotBlank @Size(max = 60) String firstName,
                              @NotBlank @Size(max = 60) String lastName,
                              @NotNull Role role,
                              String language) {
}
