package com.platform.core.domain.exception;

import java.util.Objects;

public abstract class PlatformException extends RuntimeException {

    private final ErrorCode errorCode;
    private final String clientDetail;

    protected PlatformException(ErrorCode errorCode) {
        this(errorCode, null, null);
    }

    protected PlatformException(ErrorCode errorCode, Throwable cause) {
        this(errorCode, null, cause);
    }

    /**
     * @param clientDetail a specific message that is safe to return to API clients: it may describe API inputs and
     *                     business rules only, never internals; blank or null falls back to the code's safe message
     */
    protected PlatformException(ErrorCode errorCode, String clientDetail, Throwable cause) {
        super(resolveDetail(errorCode, clientDetail), cause);
        this.errorCode = errorCode;
        this.clientDetail = resolveDetail(errorCode, clientDetail);
    }

    public final ErrorCode errorCode() {
        return errorCode;
    }

    public final String clientDetail() {
        return clientDetail;
    }

    private static String resolveDetail(ErrorCode errorCode, String clientDetail) {
        Objects.requireNonNull(errorCode, "errorCode");
        return clientDetail == null || clientDetail.isBlank() ? errorCode.safeMessage() : clientDetail;
    }
}
