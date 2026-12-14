package cn.valolineup.gateway.filter;

import cn.valolineup.common.web.TraceIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * 下游不可用（实例下线、连接失败、超时）时返回统一 JSON，而不是 500 错误页。
 * 前端据此展示「稍后再试」，页面本身不崩。
 */
@Component
public class DownstreamFallbackFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(DownstreamFallbackFilter.class);

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        return chain.filter(exchange).onErrorResume(ex -> {
            if (exchange.getResponse().isCommitted()) {
                return Mono.error(ex);
            }
            String path = exchange.getRequest().getURI().getPath();
            log.warn("downstream unavailable: {} {} -> {}", exchange.getRequest().getMethod(), path, ex.getMessage());
            return reject(exchange);
        });
    }

    private Mono<Void> reject(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.SERVICE_UNAVAILABLE);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String trace = exchange.getRequest().getHeaders().getFirst(TraceIds.HEADER);
        if (trace == null || trace.isBlank()) {
            trace = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        String body = "{\"code\":50301,\"message\":\"服务暂时不可用，请稍后再试\",\"data\":null,\"traceId\":\""
                + trace + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
