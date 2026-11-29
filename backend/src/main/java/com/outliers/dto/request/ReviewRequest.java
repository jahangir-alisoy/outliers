package com.outliers.dto.request;

import jakarta.validation.constraints.Size;

public record ReviewRequest(boolean approved, @Size(max = 2000) String feedback) {
}
