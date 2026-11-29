package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class TooManyRequestsException extends ApiException {
    public TooManyRequestsException(ErrorCode code) {
        super(HttpStatus.TOO_MANY_REQUESTS, code);
    }
}
