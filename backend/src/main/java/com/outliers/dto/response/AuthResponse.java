package com.outliers.dto.response;

public record AuthResponse(String token, MeResponse user) {
}
