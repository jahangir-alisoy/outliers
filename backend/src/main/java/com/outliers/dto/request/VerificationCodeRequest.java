package com.outliers.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record VerificationCodeRequest(@NotBlank @Size(max = 12) String code) {
}
