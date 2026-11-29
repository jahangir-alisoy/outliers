package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class UnauthorizedException extends ApiException {
    public UnauthorizedException() {
        this(ErrorCode.UNAUTHORIZED);
    }

    public UnauthorizedException(ErrorCode code) {
        super(HttpStatus.UNAUTHORIZED, code);
    }
}
