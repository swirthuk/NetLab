package com.netlab.backend.common.web;

import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ProblemDetail> handleApiException(ApiException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetails.create(
                exception.getStatus(),
                exception.getCode(),
                exception.getMessage(),
                TraceIdFilter.currentTraceId(request)
        );
        problem.setInstance(instance(request));
        return ResponseEntity.status(exception.getStatus()).body(problem);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(
            MethodArgumentNotValidException exception,
            HttpServletRequest request
    ) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : exception.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        ProblemDetail problem = ProblemDetails.create(
                HttpStatus.BAD_REQUEST,
                "VALIDATION_FAILED",
                "Запрос содержит некорректные поля.",
                TraceIdFilter.currentTraceId(request)
        );
        problem.setInstance(instance(request));
        problem.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(problem);
    }

    @ExceptionHandler({
            HttpMessageNotReadableException.class,
            MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class,
            HandlerMethodValidationException.class
    })
    public ResponseEntity<ProblemDetail> handleMalformedRequest(Exception exception, HttpServletRequest request) {
        return badRequest("INVALID_REQUEST", "Некорректный формат запроса.", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ProblemDetail> handleNotFound(NoResourceFoundException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetails.create(
                HttpStatus.NOT_FOUND,
                "NOT_FOUND",
                "Ресурс не найден.",
                TraceIdFilter.currentTraceId(request)
        );
        problem.setInstance(instance(request));
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(problem);
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ProblemDetail> handleAccessDenied(AccessDeniedException exception, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetails.create(
                HttpStatus.FORBIDDEN,
                "FORBIDDEN",
                "Доступ запрещён.",
                TraceIdFilter.currentTraceId(request)
        );
        problem.setInstance(instance(request));
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(problem);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ProblemDetail> handleDataConflict(
            DataIntegrityViolationException exception,
            HttpServletRequest request
    ) {
        log.warn("Data integrity conflict, traceId={}", TraceIdFilter.currentTraceId(request));
        return ResponseEntity.status(HttpStatus.CONFLICT).body(ProblemDetails.create(
                HttpStatus.CONFLICT,
                "DATA_CONFLICT",
                "Операция конфликтует с текущими данными.",
                TraceIdFilter.currentTraceId(request)
        ));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception, HttpServletRequest request) {
        String traceId = TraceIdFilter.currentTraceId(request);
        log.error("Unhandled error, traceId={}", traceId, exception);
        ProblemDetail problem = ProblemDetails.create(
                HttpStatus.INTERNAL_SERVER_ERROR,
                "INTERNAL_ERROR",
                "Внутренняя ошибка сервера.",
                traceId
        );
        problem.setInstance(instance(request));
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    private ResponseEntity<ProblemDetail> badRequest(String code, String detail, HttpServletRequest request) {
        ProblemDetail problem = ProblemDetails.create(
                HttpStatus.BAD_REQUEST,
                code,
                detail,
                TraceIdFilter.currentTraceId(request)
        );
        problem.setInstance(instance(request));
        return ResponseEntity.badRequest().body(problem);
    }

    private static java.net.URI instance(HttpServletRequest request) {
        return java.net.URI.create(request.getRequestURI());
    }
}
