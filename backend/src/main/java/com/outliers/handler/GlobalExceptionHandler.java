package com.outliers.handler;

import com.outliers.dto.response.ErrorResponse;
import com.outliers.handler.exception.ApiException;
import com.outliers.util.enums.ErrorCode;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.io.IOException;
import java.util.Map;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Map<HttpStatus, ErrorCode> STATUS_CODES = Map.of(
            HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST,
            HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED,
            HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN,
            HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND,
            HttpStatus.CONFLICT, ErrorCode.CONFLICT,
            HttpStatus.CONTENT_TOO_LARGE, ErrorCode.FILE_TOO_LARGE);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ErrorResponse> handleApiException(ApiException exception) {
        return error(exception.getStatus(), exception.getCode());
    }

    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ErrorResponse> handleAuthenticationException() {
        return error(HttpStatus.UNAUTHORIZED, ErrorCode.UNAUTHORIZED);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorResponse> handleAccessDeniedException() {
        return error(HttpStatus.FORBIDDEN, ErrorCode.FORBIDDEN);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleIllegalArgumentException() {
        return error(HttpStatus.BAD_REQUEST, ErrorCode.BAD_REQUEST);
    }

    @ExceptionHandler(MultipartException.class)
    public ResponseEntity<ErrorResponse> handleMultipartException() {
        return error(HttpStatus.BAD_REQUEST, ErrorCode.EMPTY_FILE);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErrorResponse> handleDataIntegrityViolationException(DataIntegrityViolationException exception) {
        log.warn("Data integrity violation: {}", exception.getMostSpecificCause().getMessage());
        return error(HttpStatus.CONFLICT, ErrorCode.CONFLICT);
    }

    @ExceptionHandler(IOException.class)
    public @Nullable ResponseEntity<ErrorResponse> handleIoException(IOException exception, HttpServletResponse response) {
        if (response.isCommitted()) {
            return null;
        }
        log.error("I/O error", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.GENERIC);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception exception) {
        log.error("Unexpected error", exception);
        return error(HttpStatus.INTERNAL_SERVER_ERROR, ErrorCode.GENERIC);
    }

    @Override
    protected @Nullable ResponseEntity<Object> handleExceptionInternal(@NonNull Exception exception, @Nullable Object body,
                                                                      @NonNull HttpHeaders headers,
                                                                      @NonNull HttpStatusCode statusCode,
                                                                      @NonNull WebRequest request) {
        if (request instanceof ServletWebRequest servletRequest && servletRequest.getResponse() != null
                && servletRequest.getResponse().isCommitted()) {
            return null;
        }
        ErrorResponse error = exception instanceof MethodArgumentNotValidException invalid
                ? ErrorResponse.of(ErrorCode.VALIDATION, fieldOf(invalid))
                : ErrorResponse.of(codeOf(statusCode));
        return ResponseEntity.status(statusCode).headers(headers).body(error);
    }

    private static ErrorCode codeOf(HttpStatusCode statusCode) {
        HttpStatus status = HttpStatus.resolve(statusCode.value());
        return status == null ? ErrorCode.GENERIC : STATUS_CODES.getOrDefault(status, ErrorCode.GENERIC);
    }

    private static @Nullable String fieldOf(MethodArgumentNotValidException exception) {
        FieldError fieldError = exception.getBindingResult().getFieldError();
        return fieldError == null ? null : fieldError.getField();
    }

    private static ResponseEntity<ErrorResponse> error(HttpStatus status, ErrorCode code) {
        return ResponseEntity.status(status).body(ErrorResponse.of(code));
    }
}
