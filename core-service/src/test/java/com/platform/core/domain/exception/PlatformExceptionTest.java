package com.platform.core.domain.exception;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PlatformExceptionTest {

    @Test
    void usesTheSafeMessageWhenNoDetailIsGiven() {
        assertThat(new BusinessRuleException().clientDetail())
                .isEqualTo(ErrorCode.BUSINESS_RULE_VIOLATION.safeMessage());
        assertThat(new ResourceNotFoundException().errorCode()).isEqualTo(ErrorCode.RESOURCE_NOT_FOUND);
        assertThat(new ConflictException().errorCode()).isEqualTo(ErrorCode.CONFLICT);
    }

    @Test
    void usesTheSpecificDetailWhenProvided() {
        PlatformException exception = new ConflictException("Idempotency-Key: reused");

        assertThat(exception.clientDetail()).isEqualTo("Idempotency-Key: reused");
        assertThat(exception.getMessage()).isEqualTo("Idempotency-Key: reused");
    }

    @Test
    void blankDetailFallsBackToTheSafeMessage() {
        assertThat(new ResourceNotFoundException("   ").clientDetail())
                .isEqualTo(ErrorCode.RESOURCE_NOT_FOUND.safeMessage());
    }

    @Test
    void keepsTheCauseWithoutExposingItInTheClientDetail() {
        IllegalStateException cause = new IllegalStateException("db password leaked");

        BusinessRuleException business = new BusinessRuleException(cause);
        ExternalDependencyException failure = new ExternalDependencyException(cause);
        ExternalDependencyException unavailable = ExternalDependencyException.unavailable(cause);

        assertThat(business.getCause()).isSameAs(cause);
        assertThat(business.clientDetail()).doesNotContain("password");
        assertThat(failure.errorCode()).isEqualTo(ErrorCode.EXTERNAL_DEPENDENCY_FAILURE);
        assertThat(unavailable.errorCode()).isEqualTo(ErrorCode.EXTERNAL_DEPENDENCY_UNAVAILABLE);
        assertThat(unavailable.getCause()).isSameAs(cause);
        assertThat(new ExternalDependencyException().errorCode()).isEqualTo(ErrorCode.EXTERNAL_DEPENDENCY_FAILURE);
        assertThat(ExternalDependencyException.unavailable().getCause()).isNull();
    }

    @Test
    void exceptionWithoutAnErrorCodeIsRejected() {
        assertThatThrownBy(() -> new PlatformException(null) { })
                .isInstanceOf(NullPointerException.class);
    }
}
