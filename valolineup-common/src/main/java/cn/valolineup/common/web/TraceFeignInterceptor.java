package cn.valolineup.common.web;

import feign.RequestInterceptor;
import feign.RequestTemplate;
import org.springframework.stereotype.Component;

/**
 * Feign 出站时把当前请求的 traceId 带过去，服务之间也能用同一个 16 位 id 串日志。
 *
 * <p>入站由 {@link TraceIdFilter} 负责：读 {@code X-Trace-Id}（没有就生成）写进 MDC 与响应头。
 * 本类补的是出站方向——之前在 Feign 调用里没有透传，导致 lineup → catalog 这一跳会各自生成新 id。
 *
 * <p>放在 common 里，8 个 Servlet 服务都会扫描到（网关不扫描 common，因此不受影响）。
 */
@Component
public class TraceFeignInterceptor implements RequestInterceptor {

    @Override
    public void apply(RequestTemplate template) {
        String traceId = TraceIds.current();
        if (traceId != null && !traceId.isEmpty() && !template.headers().containsKey(TraceIds.HEADER)) {
            template.header(TraceIds.HEADER, traceId);
        }
    }
}
