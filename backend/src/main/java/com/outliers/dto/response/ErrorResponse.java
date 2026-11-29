package com.outliers.dto.response;

import com.outliers.util.enums.ErrorCode;
import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorResponse(String message, String field) {
    public static ErrorResponse of(ErrorCode code) {
        return new ErrorResponse(code.code(), null);
    }

    public static ErrorResponse of(ErrorCode code, String field) {
        return new ErrorResponse(code.code(), field);
    }
}
