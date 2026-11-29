package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import org.springframework.http.HttpStatus;

public class StorageException extends ApiException {
    public StorageException(Throwable cause) {
        super(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.UPLOAD_FAILED, cause);
    }
}
