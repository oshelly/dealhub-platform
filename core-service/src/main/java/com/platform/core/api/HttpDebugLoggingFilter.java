package com.platform.core.api;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingRequestWrapper;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

/**
 * Local-development aid: logs each HTTP exchange (method, URI, {@code Idempotency-Key}, bodies, status) at DEBUG.
 * It does nothing unless {@code com.platform.core} is at DEBUG. It runs inside the correlation filter, so every line
 * carries {@code TID} and {@code SID} from the MDC. Sensitive JSON fields are redacted and bodies are truncated.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class HttpDebugLoggingFilter extends OncePerRequestFilter {

    private static final Logger LOGGER = LoggerFactory.getLogger(HttpDebugLoggingFilter.class);
    private static final String IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final int MAX_BODY_CHARS = 2000;
    private static final Pattern SENSITIVE_JSON_FIELD = Pattern.compile(
            "(\"(?:password|passwd|secret|token|authorization|api[-_]?key|pan|cvv)\"\s*:\s*)\"[^\"]*\"",
            Pattern.CASE_INSENSITIVE);

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !LOGGER.isDebugEnabled()
                || path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {
        ContentCachingRequestWrapper requestWrapper = new ContentCachingRequestWrapper(request, MAX_BODY_CHARS * 4);
        ContentCachingResponseWrapper responseWrapper = new ContentCachingResponseWrapper(response);
        try {
            filterChain.doFilter(requestWrapper, responseWrapper);
        } finally {
            LOGGER.debug("HTTP request: {} {} {}={} body={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    IDEMPOTENCY_KEY,
                    request.getHeader(IDEMPOTENCY_KEY),
                    sanitize(requestWrapper.getContentAsByteArray()));
            LOGGER.debug("HTTP response: {} {} status={} body={}",
                    request.getMethod(),
                    request.getRequestURI(),
                    responseWrapper.getStatus(),
                    sanitize(responseWrapper.getContentAsByteArray()));
            responseWrapper.copyBodyToResponse();
        }
    }

    private String sanitize(byte[] body) {
        if (body.length == 0) {
            return "<empty>";
        }
        String text = new String(body, StandardCharsets.UTF_8).replaceAll("[\r\n]+", " ");
        text = SENSITIVE_JSON_FIELD.matcher(text).replaceAll("$1\"***\"");
        if (text.length() > MAX_BODY_CHARS) {
            return text.substring(0, MAX_BODY_CHARS) + "...(truncated)";
        }
        return text;
    }
}
