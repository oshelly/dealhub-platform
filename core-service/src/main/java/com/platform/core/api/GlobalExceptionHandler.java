package com.platform.core.api;

import com.platform.core.domain.exception.ErrorCode;
import com.platform.core.domain.exception.PlatformException;
import com.platform.observability.LogContext;
import jakarta.persistence.OptimisticLockException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Maps exceptions to RFC-7807 problems. Client errors (4xx) name the offending input and the expected constraint,
 * are logged at WARN, and never expose stack traces, SQL errors, or internal class names.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOGGER = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final int MAX_ECHOED_VALUE_LENGTH = 50;

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ProblemDetail> handleIllegalArgument(IllegalArgumentException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ErrorCode.INVALID_REQUEST,
                ErrorCode.INVALID_REQUEST.safeMessage(), Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.merge(error.getField(), reasonOf(error), (first, second) -> first + "; " + second);
        }
        exception.getBindingResult().getGlobalErrors().forEach(error ->
                errors.merge("request", error.getDefaultMessage() == null ? "invalid value" : error.getDefaultMessage(),
                        (first, second) -> first + "; " + second));
        return problem(HttpStatus.BAD_REQUEST, "Validation failed", ErrorCode.VALIDATION_FAILED,
                describe(errors, ErrorCode.VALIDATION_FAILED), errors);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    public ResponseEntity<ProblemDetail> handleMissingHeader(MissingRequestHeaderException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ErrorCode.INVALID_REQUEST,
                "Missing required header: '" + exception.getHeaderName() + "'",
                Map.of(exception.getHeaderName(), "header is required"));
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ProblemDetail> handleMissingParameter(MissingServletRequestParameterException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ErrorCode.INVALID_REQUEST,
                "Missing required parameter: '" + exception.getParameterName() + "'",
                Map.of(exception.getParameterName(), "parameter is required"));
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ProblemDetail> handleTypeMismatch(MethodArgumentTypeMismatchException exception) {
        Map<String, String> errors = Map.of(exception.getName(), typeMismatchReason(exception));
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ErrorCode.INVALID_REQUEST,
                describe(errors, ErrorCode.INVALID_REQUEST), errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ProblemDetail> handleUnreadableBody(HttpMessageNotReadableException exception) {
        return problem(HttpStatus.BAD_REQUEST, "Invalid request", ErrorCode.INVALID_REQUEST,
                "Request body is missing or is not valid JSON.", Map.of());
    }

    @ExceptionHandler({
            OptimisticLockException.class,
            ObjectOptimisticLockingFailureException.class,
            DataIntegrityViolationException.class
    })
    public ResponseEntity<ProblemDetail> handleConflict(Exception exception) {
        return problem(HttpStatus.CONFLICT, "Conflict", ErrorCode.CONFLICT,
                ErrorCode.CONFLICT.safeMessage(), Map.of());
    }

    @ExceptionHandler(PlatformException.class)
    public ResponseEntity<ProblemDetail> handlePlatformException(PlatformException exception) {
        ErrorCode errorCode = exception.errorCode();
        HttpStatus status = statusFor(errorCode);
        return problem(status, status.getReasonPhrase(), errorCode, exception.clientDetail(), Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ProblemDetail> handleUnexpected(Exception exception) {
        LOGGER.error("Unhandled API exception", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "Internal server error", ErrorCode.INTERNAL_ERROR,
                ErrorCode.INTERNAL_ERROR.safeMessage(), Map.of());
    }

    private HttpStatus statusFor(ErrorCode errorCode) {
        return switch (errorCode) {
            case INVALID_REQUEST, VALIDATION_FAILED -> HttpStatus.BAD_REQUEST;
            case BUSINESS_RULE_VIOLATION -> HttpStatus.UNPROCESSABLE_ENTITY;
            case RESOURCE_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case CONFLICT -> HttpStatus.CONFLICT;
            case EXTERNAL_DEPENDENCY_FAILURE -> HttpStatus.BAD_GATEWAY;
            case EXTERNAL_DEPENDENCY_UNAVAILABLE -> HttpStatus.SERVICE_UNAVAILABLE;
            case INTERNAL_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
        };
    }

    private String reasonOf(FieldError error) {
        return error.getDefaultMessage() == null ? "invalid value" : error.getDefaultMessage();
    }

    private String describe(Map<String, String> errors, ErrorCode fallback) {
        if (errors.isEmpty()) {
            return fallback.safeMessage();
        }
        return errors.entrySet().stream()
                .map(entry -> entry.getKey() + ": " + entry.getValue())
                .collect(Collectors.joining("; "));
    }

    private String typeMismatchReason(MethodArgumentTypeMismatchException exception) {
        String value = echoable(exception.getValue());
        Class<?> type = exception.getRequiredType();
        if (type != null && type.isEnum()) {
            String allowed = Arrays.stream(type.getEnumConstants())
                    .map(constant -> "'" + ((Enum<?>) constant).name() + "'")
                    .collect(Collectors.joining(" or "));
            return "unsupported value " + value + " (expected: " + allowed + ")";
        }
        return "invalid value " + value + " (expected: " + expectedTypeDescription(type) + ")";
    }

    private String expectedTypeDescription(Class<?> type) {
        if (type == null) {
            return "a valid value";
        }
        if (type == int.class || type == Integer.class || type == long.class || type == Long.class
                || type == short.class || type == Short.class || type == BigInteger.class) {
            return "a whole number";
        }
        if (Number.class.isAssignableFrom(type) || type == double.class || type == float.class
                || type == BigDecimal.class) {
            return "a decimal number";
        }
        if (type == boolean.class || type == Boolean.class) {
            return "true or false";
        }
        if (type == java.util.UUID.class) {
            return "a UUID";
        }
        return "a valid value";
    }

    /** Echoes a rejected client value only in a bounded, single-line form; internal types are never echoed. */
    private String echoable(Object value) {
        String text = value == null ? "" : value.toString().replaceAll("[\\r\\n\\t]", " ");
        if (text.length() > MAX_ECHOED_VALUE_LENGTH) {
            text = text.substring(0, MAX_ECHOED_VALUE_LENGTH) + "...";
        }
        return "'" + text + "'";
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String title, ErrorCode errorCode,
                                                  String detail, Map<String, String> errors) {
        if (status.is4xxClientError()) {
            LOGGER.warn("API error [{}]: {}", errorCode, detail);
        }
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("tid", LogContext.getTid());
        problem.setProperty("errorCode", errorCode.name());
        problem.setProperty("errors", errors);
        return ResponseEntity.status(status).body(problem);
    }
}
