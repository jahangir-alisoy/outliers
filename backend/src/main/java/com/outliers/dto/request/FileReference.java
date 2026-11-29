package com.outliers.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FileReference(@NotBlank @Size(max = 300) String url, @NotBlank @Size(max = 200) String name, long size) {
}
