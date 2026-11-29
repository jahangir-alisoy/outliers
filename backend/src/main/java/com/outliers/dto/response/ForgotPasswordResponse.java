package com.outliers.dto.response;

public record ForgotPasswordResponse(boolean sent, boolean emailed) {
}
