package com.outliers.handler.exception;

import com.outliers.util.enums.ErrorCode;
import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class ApiException extends RuntimeException {
    private final HttpStatus status;
    private final ErrorCode code;

    public ApiException(HttpStatus status, ErrorCode code) {
        super(code.code());
        this.status = status;
        this.code = code;
    }

    public ApiException(HttpStatus status, ErrorCode code, Throwable cause) {
        super(code.code(), cause);
        this.status = status;
        this.code = code;
    }
}
