package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class NotFoundException extends ApiException {
    public NotFoundException() {
        super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND);
    }
}
