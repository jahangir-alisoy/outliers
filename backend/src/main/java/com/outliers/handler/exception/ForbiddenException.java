package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class ForbiddenException extends ApiException {
    public ForbiddenException() {
        this(ErrorCode.FORBIDDEN);
    }

    public ForbiddenException(ErrorCode code) {
        super(HttpStatus.FORBIDDEN, code);
    }
}
