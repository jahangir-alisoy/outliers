package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class BadRequestException extends ApiException {
    public BadRequestException() {
        this(ErrorCode.BAD_REQUEST);
    }

    public BadRequestException(ErrorCode code) {
        super(HttpStatus.BAD_REQUEST, code);
    }
}
