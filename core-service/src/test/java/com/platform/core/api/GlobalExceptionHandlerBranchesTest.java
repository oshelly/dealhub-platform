package com.platform.core.api;

import com.platform.core.domain.exception.ConflictException;
import com.platform.core.domain.exception.ErrorCode;
import com.platform.core.domain.exception.PlatformException;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Direct unit tests for handler branches that are not reachable through simple MVC fixtures. */
class GlobalExceptionHandlerBranchesTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @SuppressWarnings("unused")
    void sample(String body) {
    }

    private MethodParameter parameter() throws NoSuchMethodException {
        Method method = getClass().getDeclaredMethod("sample", String.class);
        return new MethodParameter(method, 0);
    }

    private String mismatchDetail(Object value, Class<?> type) {
        ResponseEntity<ProblemDetail> response = handler.handleTypeMismatch(
                new MethodArgumentTypeMismatchException(value, type, "field", null, null));
        return response.getBody().getDetail();
    }

    @Test
    void describesEveryExpectedTypeFamily() {
        assertThat(mismatchDetail("x", long.class)).isEqualTo("field: invalid value 'x' (expected: a whole number)");
        assertThat(mismatchDetail("x", Integer.class)).contains("a whole number");
        assertThat(mismatchDetail("x", Long.class)).contains("a whole number");
        assertThat(mismatchDetail("x", short.class)).contains("a whole number");
        assertThat(mismatchDetail("x", Short.class)).contains("a whole number");
        assertThat(mismatchDetail("x", int.class)).contains("a whole number");
        assertThat(mismatchDetail("x", BigInteger.class)).contains("a whole number");
        assertThat(mismatchDetail("x", BigDecimal.class)).contains("a decimal number");
        assertThat(mismatchDetail("x", double.class)).contains("a decimal number");
        assertThat(mismatchDetail("x", float.class)).contains("a decimal number");
        assertThat(mismatchDetail("x", Double.class)).contains("a decimal number");
        assertThat(mismatchDetail("x", boolean.class)).contains("true or false");
        assertThat(mismatchDetail("x", Boolean.class)).contains("true or false");
        assertThat(mismatchDetail("x", UUID.class)).contains("a UUID");
        assertThat(mismatchDetail("x", Object.class)).contains("a valid value");
        assertThat(mismatchDetail("x", null)).contains("a valid value");
    }

    @Test
    void echoesRejectedValuesOnlyInBoundedSingleLineForm() {
        String detail = mismatchDetail("a".repeat(80) + "\nsecond", UUID.class);

        assertThat(detail).contains("'" + "a".repeat(50) + "...'").doesNotContain("\n");
        assertThat(mismatchDetail("line1\r\n\tline2", UUID.class)).contains("'line1   line2'");
        assertThat(mismatchDetail(null, UUID.class)).contains("invalid value ''");
    }

    @Test
    void mapsEveryErrorCodeCarriedByAPlatformExceptionToItsStatus() {
        assertThat(statusOf(ErrorCode.INVALID_REQUEST)).isEqualTo(400);
        assertThat(statusOf(ErrorCode.VALIDATION_FAILED)).isEqualTo(400);
        assertThat(statusOf(ErrorCode.BUSINESS_RULE_VIOLATION)).isEqualTo(422);
        assertThat(statusOf(ErrorCode.RESOURCE_NOT_FOUND)).isEqualTo(404);
        assertThat(statusOf(ErrorCode.CONFLICT)).isEqualTo(409);
        assertThat(statusOf(ErrorCode.EXTERNAL_DEPENDENCY_FAILURE)).isEqualTo(502);
        assertThat(statusOf(ErrorCode.EXTERNAL_DEPENDENCY_UNAVAILABLE)).isEqualTo(503);
        assertThat(statusOf(ErrorCode.INTERNAL_ERROR)).isEqualTo(500);
    }

    private int statusOf(ErrorCode code) {
        PlatformException exception = new PlatformException(code) { };
        return handler.handlePlatformException(exception).getStatusCode().value();
    }

    @Test
    void mergesMultipleErrorsOnTheSameFieldAndReportsGlobalErrors() throws Exception {
        BeanPropertyBindingResult result = new BeanPropertyBindingResult(new Object(), "request");
        result.addError(new FieldError("request", "amount", "must be positive"));
        result.addError(new FieldError("request", "amount", "must be less than 1000"));
        result.addError(new FieldError("request", "note", null, false, null, null, null));
        result.addError(new ObjectError("request", "fields are inconsistent"));
        result.addError(new ObjectError("request", new String[0], null, null));

        ResponseEntity<ProblemDetail> response = handler.handleValidation(
                new MethodArgumentNotValidException(parameter(), result));

        @SuppressWarnings("unchecked")
        Map<String, String> errors = (Map<String, String>) response.getBody().getProperties().get("errors");
        assertThat(response.getStatusCode().value()).isEqualTo(400);
        assertThat(errors.get("amount")).isEqualTo("must be positive; must be less than 1000");
        assertThat(errors.get("note")).isEqualTo("invalid value");
        assertThat(errors.get("request")).isEqualTo("fields are inconsistent; invalid value");
    }

    @Test
    void emptyValidationErrorsFallBackToTheSafeMessage() throws Exception {
        ResponseEntity<ProblemDetail> response = handler.handleValidation(
                new MethodArgumentNotValidException(parameter(),
                        new BeanPropertyBindingResult(new Object(), "request")));

        assertThat(response.getBody().getDetail()).isEqualTo(ErrorCode.VALIDATION_FAILED.safeMessage());
    }

    @Test
    void conflictFromPlatformExceptionKeepsItsSpecificDetail() {
        ResponseEntity<ProblemDetail> response = handler.handlePlatformException(new ConflictException("x: y"));

        assertThat(response.getBody().getDetail()).isEqualTo("x: y");
    }
}
