package com.sprint.mission.discodeit.exception;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;
import java.util.NoSuchElementException;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(DiscodeitException.class)
    public ResponseEntity<ErrorResponse> handleDiscodeitException(DiscodeitException e) {
        HttpStatus status = switch (e.getErrorCode()) {
            case USER_NOT_FOUND, CHANNEL_NOT_FOUND, MESSAGE_NOT_FOUND, USER_STATUS_NOT_FOUND,
                 READ_STATUS_NOT_FOUND, BINARY_CONTENT_NOT_FOUND, STORAGE_FILE_NOT_FOUND,
                 RESOURCE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case DUPLICATE_USER, PRIVATE_CHANNEL_UPDATE, INVALID_CREDENTIALS, DUPLICATE_USER_STATUS,
                 STORAGE_FILE_ALREADY_EXISTS, BAD_REQUEST -> HttpStatus.BAD_REQUEST;
            case STORAGE_IO_ERROR, INTERNAL_SERVER_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };

        if (status.is5xxServerError()) {
            logServerError(e);
        }
        return ResponseEntity.status(status).body(ErrorResponse.from(e, status.value()));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorResponse> handleBadRequest(IllegalArgumentException e) {
        return buildResponse(e, ErrorCode.BAD_REQUEST, HttpStatus.BAD_REQUEST);
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(NoSuchElementException e) {
        return buildResponse(e, ErrorCode.RESOURCE_NOT_FOUND, HttpStatus.NOT_FOUND);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorResponse> handleUnexpectedException(Exception e) {
        logServerError(e);
        return buildResponse(e, ErrorCode.INTERNAL_SERVER_ERROR, HttpStatus.INTERNAL_SERVER_ERROR);
    }

    private ResponseEntity<ErrorResponse> buildResponse(Exception e, ErrorCode code, HttpStatus status) {
        // 일반 예외의 메시지에는 이메일이나 내부 경로가 포함될 수 있다.
        ErrorResponse body = new ErrorResponse(
            Instant.now(), code.name(), code.getMessage(), Map.of(), e.getClass().getSimpleName(), status.value()
        );
        return ResponseEntity.status(status).body(body);
    }

    private void logServerError(Exception e) {
        Throwable cause = e.getCause() == null ? e : e.getCause();
        StackTraceElement[] trace = cause.getStackTrace();
        log.error("서버 오류 - 예외={}, 원인={}, 발생 위치={}",
            e.getClass().getName(), cause.getClass().getName(), trace.length == 0 ? "알 수 없음" : trace[0]);
    }
}
