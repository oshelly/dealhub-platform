package com.platform.core.api;

import com.platform.core.domain.exception.BusinessRuleException;
import com.platform.core.domain.exception.ConflictException;
import com.platform.core.domain.exception.ErrorCode;
import com.platform.core.domain.exception.ExternalDependencyException;
import com.platform.core.domain.exception.ResourceNotFoundException;
import com.platform.observability.LogContext;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.Valid;
import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import java.math.BigDecimal;
import static org.assertj.core.api.Assertions.assertThat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = GlobalExceptionHandlerTest.TestExceptionController.class)
@Import({GlobalExceptionHandler.class, GlobalExceptionHandlerTest.TestExceptionController.class})
class GlobalExceptionHandlerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ListAppender<ILoggingEvent> logAppender = new ListAppender<>();
    private Logger handlerLogger;

    @BeforeEach
    void initializeLogContext() {
        LogContext.init("test-tid", "test-sid");
        handlerLogger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        logAppender.start();
        handlerLogger.addAppender(logAppender);
    }

    @AfterEach
    void clearLogContext() {
        handlerLogger.detachAppender(logAppender);
        logAppender.stop();
        LogContext.clear();
    }

    @Test
    void mapsIllegalArgumentToBadRequestProblemWithTid() throws Exception {
        mockMvc.perform(get("/test/errors/illegal-argument").header("X-TID", "test-tid"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.tid").value("test-tid"));
    }

    @Test
    void mapsValidationFailureToBadRequestProblemWithTid() throws Exception {
        mockMvc.perform(post("/test/errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.tid").value("test-tid"));
    }

    @Test
    void mapsOptimisticLockAndIntegrityFailuresToConflictProblems() throws Exception {
        mockMvc.perform(get("/test/errors/optimistic-lock"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
        mockMvc.perform(get("/test/errors/data-integrity"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));
    }

    @Test
    void mapsPlatformExceptionFamiliesToSafeProblemsWithErrorCodesAndTid() throws Exception {
        mockMvc.perform(get("/test/errors/business-rule"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.errorCode").value("BUSINESS_RULE_VIOLATION"))
                .andExpect(jsonPath("$.detail").value(ErrorCode.BUSINESS_RULE_VIOLATION.safeMessage()))
                .andExpect(jsonPath("$.tid").value("test-tid"));

        mockMvc.perform(get("/test/errors/not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"));

        mockMvc.perform(get("/test/errors/platform-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.errorCode").value("CONFLICT"));

        mockMvc.perform(get("/test/errors/external-failure"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.status").value(502))
                .andExpect(jsonPath("$.errorCode").value("EXTERNAL_DEPENDENCY_FAILURE"))
                .andExpect(jsonPath("$.detail").value(
                        ErrorCode.EXTERNAL_DEPENDENCY_FAILURE.safeMessage()
                ));

        mockMvc.perform(get("/test/errors/external-unavailable"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.errorCode").value("EXTERNAL_DEPENDENCY_UNAVAILABLE"));
    }

    @Test
    void mapsUnexpectedFailuresToSanitizedInternalServerErrorProblem() throws Exception {
        mockMvc.perform(get("/test/errors/unexpected"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.errorCode").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."));
    }

    @Test
    void validationProblemNamesEachOffendingFieldWithSpecificReason() throws Exception {
        mockMvc.perform(post("/test/errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"value\":\"\",\"amount\":0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.errors.value").value("must not be blank"))
                .andExpect(jsonPath("$.errors.amount").value("must be greater than 0"))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("amount: must be greater than 0")))
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("value: must not be blank")))
                .andExpect(jsonPath("$.tid").value("test-tid"));
    }

    @Test
    void missingRequiredHeaderNamesTheHeader() throws Exception {
        mockMvc.perform(get("/test/errors/header"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("Missing required header: 'Idempotency-Key'"))
                .andExpect(jsonPath("$.errors.Idempotency-Key").value("header is required"))
                .andExpect(jsonPath("$.tid").value("test-tid"));
    }

    @Test
    void missingRequiredParameterNamesTheParameter() throws Exception {
        mockMvc.perform(get("/test/errors/param"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Missing required parameter: 'limit'"))
                .andExpect(jsonPath("$.errors.limit").value("parameter is required"));
    }

    @Test
    void typeMismatchStatesRejectedValueAndExpectedType() throws Exception {
        mockMvc.perform(get("/test/errors/param").param("limit", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("limit: invalid value 'abc' (expected: a whole number)"))
                .andExpect(jsonPath("$.errors.limit").value("invalid value 'abc' (expected: a whole number)"));
        mockMvc.perform(get("/test/errors/currency").param("currency", "NIS"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("currency: unsupported value 'NIS' (expected: 'ILS' or 'USD')"));
    }

    @Test
    void malformedBodyDoesNotLeakParserInternals() throws Exception {
        mockMvc.perform(post("/test/errors/validation")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not-json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value("Request body is missing or is not valid JSON."));
    }

    @Test
    void everyClientErrorIsLoggedAtWarnWithErrorCodeAndDetail() throws Exception {
        mockMvc.perform(get("/test/errors/header"));
        mockMvc.perform(get("/test/errors/not-found"));
        mockMvc.perform(get("/test/errors/platform-conflict"));
        mockMvc.perform(get("/test/errors/business-rule"));

        assertThat(logAppender.list).extracting(ILoggingEvent::getLevel)
                .containsOnly(Level.WARN).hasSize(4);
        assertThat(logAppender.list.get(0).getFormattedMessage())
                .isEqualTo("API error [INVALID_REQUEST]: Missing required header: 'Idempotency-Key'");
        assertThat(logAppender.list.get(1).getFormattedMessage()).startsWith("API error [RESOURCE_NOT_FOUND]: ");
        assertThat(logAppender.list.get(2).getFormattedMessage()).startsWith("API error [CONFLICT]: ");
        assertThat(logAppender.list.get(3).getFormattedMessage()).startsWith("API error [BUSINESS_RULE_VIOLATION]: ");
    }

    @Test
    void platformExceptionsCanCarryASpecificSafeDetail() throws Exception {
        mockMvc.perform(get("/test/errors/not-found-detail"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("RESOURCE_NOT_FOUND"))
                .andExpect(jsonPath("$.detail").value("Account 'acc-1' was not found."));
        mockMvc.perform(get("/test/errors/business-rule-detail"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("amount: exceeds the daily limit"));
        mockMvc.perform(get("/test/errors/conflict-detail"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Idempotency-Key: reused with a different request"));
        assertThat(logAppender.list.get(0).getFormattedMessage())
                .isEqualTo("API error [RESOURCE_NOT_FOUND]: Account 'acc-1' was not found.");
    }

    @Test
    void serverErrorsNeverExposeInternalDetails() throws Exception {
        mockMvc.perform(get("/test/errors/unexpected"))
                .andExpect(jsonPath("$.detail").value("An unexpected error occurred."))
                .andExpect(jsonPath("$.errors").isEmpty())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("sensitive internal details"))));
    }

    @RestController
    @RequestMapping("/test/errors")
    public static class TestExceptionController {

        @GetMapping("/illegal-argument")
        void illegalArgument() {
            throw new IllegalArgumentException("Invalid input");
        }

        @GetMapping("/business-rule")
        void businessRule() {
            throw new BusinessRuleException();
        }

        @GetMapping("/not-found")
        void notFound() {
            throw new ResourceNotFoundException();
        }

        @GetMapping("/platform-conflict")
        void platformConflict() {
            throw new ConflictException();
        }

        @GetMapping("/external-failure")
        void externalFailure() {
            throw new ExternalDependencyException(
                    new IllegalStateException("Sensitive dependency failure details")
            );
        }

        @GetMapping("/external-unavailable")
        void externalUnavailable() {
            throw ExternalDependencyException.unavailable();
        }

        @PostMapping("/validation")
        void validation(@Valid @RequestBody TestRequest request) {
        }

        @GetMapping("/optimistic-lock")
        void optimisticLock() {
            throw new OptimisticLockException();
        }

        @GetMapping("/data-integrity")
        void dataIntegrity() {
            throw new DataIntegrityViolationException("conflicting database state");
        }

        @GetMapping("/not-found-detail")
        void notFoundDetail() {
            throw new ResourceNotFoundException("Account 'acc-1' was not found.");
        }

        @GetMapping("/business-rule-detail")
        void businessRuleDetail() {
            throw new BusinessRuleException("amount: exceeds the daily limit");
        }

        @GetMapping("/conflict-detail")
        void conflictDetail() {
            throw new ConflictException("Idempotency-Key: reused with a different request");
        }

        @GetMapping("/header")
        void header(@RequestHeader("Idempotency-Key") String key) {
        }

        @GetMapping("/param")
        void param(@RequestParam("limit") int limit) {
        }

        @GetMapping("/currency")
        void currency(@RequestParam("currency") TestCurrency currency) {
        }

        @GetMapping("/unexpected")
        void unexpected() {
            throw new IllegalStateException("sensitive internal details");
        }
    }

    public record TestRequest(@NotBlank String value, @Positive BigDecimal amount) {
    }

    public enum TestCurrency {
        ILS, USD
    }
}
