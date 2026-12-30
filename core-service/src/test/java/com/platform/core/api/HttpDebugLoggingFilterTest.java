package com.platform.core.api;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.platform.observability.LogContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class HttpDebugLoggingFilterTest {

    private final HttpDebugLoggingFilter filter = new HttpDebugLoggingFilter();
    private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
    private Logger filterLogger;
    private Level originalLevel;

    @BeforeEach
    void setUp() {
        LogContext.init("test-tid", "test-sid");
        filterLogger = (Logger) LoggerFactory.getLogger(HttpDebugLoggingFilter.class);
        originalLevel = filterLogger.getLevel();
        filterLogger.setLevel(Level.DEBUG);
        appender.start();
        filterLogger.addAppender(appender);
    }

    @AfterEach
    void tearDown() {
        filterLogger.detachAppender(appender);
        filterLogger.setLevel(originalLevel);
        appender.stop();
        LogContext.clear();
    }

    private MockHttpServletRequest jsonPost(String uri, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", uri);
        request.setContentType("application/json");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        return request;
    }

    private MockFilterChain chainWriting(int status, String responseBody) {
        return new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res)
                    throws java.io.IOException {
                req.getInputStream().readAllBytes();
                ((jakarta.servlet.http.HttpServletResponse) res).setStatus(status);
                res.setContentType("application/json");
                res.getOutputStream().write(responseBody.getBytes(StandardCharsets.UTF_8));
            }
        };
    }

    @Test
    void logsRequestAndResponseWithCorrelationContextAndStillDeliversTheBody() throws Exception {
        MockHttpServletRequest request = jsonPost("/api/v1/transfers", "{\"amount\":10}");
        request.addHeader("Idempotency-Key", "key-1");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, chainWriting(201, "{\"id\":\"abc\"}"));

        assertThat(response.getContentAsString()).isEqualTo("{\"id\":\"abc\"}");
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(appender.list).hasSize(2).extracting(ILoggingEvent::getLevel).containsOnly(Level.DEBUG);
        String incoming = appender.list.get(0).getFormattedMessage();
        assertThat(incoming).contains("POST", "/api/v1/transfers", "Idempotency-Key=key-1", "{\"amount\":10}");
        String outgoing = appender.list.get(1).getFormattedMessage();
        assertThat(outgoing).contains("201", "{\"id\":\"abc\"}");
        assertThat(appender.list.get(1).getMDCPropertyMap())
                .containsEntry("TID", "test-tid").containsEntry("SID", "test-sid");
    }

    @Test
    void doesNothingButContinueTheChainWhenDebugIsDisabled() throws Exception {
        filterLogger.setLevel(Level.INFO);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(jsonPost("/api/v1/transfers", "{}"), response, chainWriting(200, "ok"));

        assertThat(appender.list).isEmpty();
        assertThat(response.getContentAsString()).isEqualTo("ok");
    }

    @Test
    void redactsSensitiveFieldsAndTruncatesLargeBodies() throws Exception {
        String body = "{\"password\":\"hunter2\",\"token\": \"abc123\",\"note\":\"" + "x".repeat(5000) + "\"}";
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(jsonPost("/api/v1/login", body), response, chainWriting(200, "{}"));

        String incoming = appender.list.get(0).getFormattedMessage();
        assertThat(incoming).doesNotContain("hunter2", "abc123");
        assertThat(incoming).contains("\"password\":\"***\"").contains("truncated");
        assertThat(incoming.length()).isLessThan(2500);
    }

    @Test
    void skipsActuatorAndDocumentationNoise() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/actuator/health");
        filter.doFilter(request, new MockHttpServletResponse(), chainWriting(200, "{}"));

        assertThat(appender.list).isEmpty();
    }
}
