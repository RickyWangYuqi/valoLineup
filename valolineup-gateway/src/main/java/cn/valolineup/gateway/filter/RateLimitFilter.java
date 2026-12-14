package cn.valolineup.gateway.filter;

import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.common.web.TraceIds;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.env.Environment;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;

/**
 * 简易限流：按 IP + 读写类型每分钟计数，Redis 故障时直接放行。
 * lite 档只做单机演示，full 档可替换为 Sentinel 网关流控。
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);

    private final ReactiveStringRedisTemplate redis;

    private final Environment env;

    public RateLimitFilter(ReactiveStringRedisTemplate redis, Environment env) {
        this.redis = redis;
        this.env = env;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();
        if (path.startsWith("/actuator")
                || path.startsWith("/swagger-ui")
                || path.startsWith("/swagger")
                || path.startsWith("/v3/api-docs")
                || path.startsWith("/api-docs")
                || path.startsWith("/webjars")) {
            // 文档页会一口气加载几十个 js/css，且不属于业务流量，不参与限流
            return chain.filter(exchange);
        }
        String ip = request.getRemoteAddress() == null || request.getRemoteAddress().getAddress() == null
                ? "unknown"
                : request.getRemoteAddress().getAddress().getHostAddress();
        boolean read = "GET".equalsIgnoreCase(request.getMethod().name());
        int limit = read ? env.getProperty("app.rate-limit.get-per-minute", Integer.class, 120)
                : env.getProperty("app.rate-limit.write-per-minute", Integer.class, 40);
        String bucket = String.valueOf(System.currentTimeMillis() / 60_000L);
        String key = "rl:" + ip + ":" + (read ? "r" : "w") + ":" + bucket;

        return redis.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count != null && count == 1L) {
                        return redis.expire(key, Duration.ofSeconds(70)).thenReturn(count);
                    }
                    return Mono.just(count == null ? 0L : count);
                })
                .flatMap(count -> {
                    if (count > limit) {
                        return reject(exchange);
                    }
                    return chain.filter(exchange);
                })
                .onErrorResume(e -> {
                    log.warn("rate limit skipped: {}", e.getMessage());
                    return chain.filter(exchange);
                });
    }

    private Mono<Void> reject(ServerWebExchange exchange) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String trace = exchange.getRequest().getHeaders().getFirst(TraceIds.HEADER);
        if (trace == null || trace.isBlank()) {
            trace = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        // 与《API 接口文档·通用约定》《验收清单 V21》一致：限流统一返回 10003
        String body = "{\"code\":" + ErrorCode.TOO_MANY_REQUESTS.getCode() + ",\"message\":\""
                + ErrorCode.TOO_MANY_REQUESTS.getMessage() + "\",\"data\":null,\"traceId\":\"" + trace + "\"}";
        DataBuffer buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -200;
    }
}
