package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class PayloadTooLargeException extends ApiException {
    public PayloadTooLargeException() {
        super(HttpStatus.CONTENT_TOO_LARGE, ErrorCode.FILE_TOO_LARGE);
    }
}
