package cn.valolineup.common.web;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/**
 * 验证 Feign 出站透传：MDC 里有 traceId 就写进 X-Trace-Id，没有就不写。
 */
class TraceFeignInterceptorTest {

    private final TraceFeignInterceptor interceptor = new TraceFeignInterceptor();

    @AfterEach
    void clearMdc() {
        MDC.clear();
    }

    @Test
    @DisplayName("MDC 有 traceId 时透传到 Feign 请求头")
    void propagatesCurrentTraceId() {
        MDC.put(TraceIds.KEY, "abc123abc123abcd");
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertEquals("abc123abc123abcd", template.headers().get(TraceIds.HEADER).iterator().next());
    }

    @Test
    @DisplayName("MDC 没有 traceId 时不写请求头")
    void skipsWhenNoTraceId() {
        RequestTemplate template = new RequestTemplate();

        interceptor.apply(template);

        assertFalse(template.headers().containsKey(TraceIds.HEADER));
    }
}
