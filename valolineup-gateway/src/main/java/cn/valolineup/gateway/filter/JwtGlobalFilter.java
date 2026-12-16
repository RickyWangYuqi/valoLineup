package cn.valolineup.gateway.filter;

import cn.valolineup.common.jwt.JwtUtil;
import io.jsonwebtoken.Claims;
import org.slf4j.MDC;
import org.springframework.web.util.UriUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Component
public class JwtGlobalFilter implements GlobalFilter, Ordered {

    private static final String HEADER = "X-Trace-Id";

    @Value("${app.jwt.secret}")
    private String secret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getURI().getPath();

        String traceId = request.getHeaders().getFirst(HEADER);
        if (traceId == null || traceId.isBlank()) {
            traceId = UUID.randomUUID().toString().replace("-", "").substring(0, 16);
        }
        final String trace = traceId;

        ServerHttpRequest.Builder builder = request.mutate().header(HEADER, trace);

        if (isPublic(path, request.getMethod())) {
            return chain.filter(exchange.mutate().request(builder.build()).build());
        }

        String auth = request.getHeaders().getFirst("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, 20001, "请先登录", trace);
        }
        try {
            Claims claims = JwtUtil.parse(auth.substring(7), secret);
            // refresh 令牌只能换新令牌，不能当访问令牌用：它没有角色语义，也不该具备业务访问能力
            if ("refresh".equals(String.valueOf(claims.get("typ")))) {
                return reject(exchange, HttpStatus.UNAUTHORIZED, 20002, "请使用访问令牌，不要使用刷新令牌", trace);
            }
            if (path.startsWith("/api/v1/admin") && !"admin".equals(String.valueOf(claims.get("role")))) {
                return reject(exchange, HttpStatus.FORBIDDEN, 20003, "没有运营权限", trace);
            }
            builder.header("X-User-Id", claims.getSubject())
                    .header("X-User-Role", String.valueOf(claims.get("role")))
                    // HTTP headers must carry an ASCII-safe value, even for Chinese display names.
                    .header("X-User-Nickname", UriUtils.encode(String.valueOf(claims.get("nickname")), StandardCharsets.UTF_8));
            return chain.filter(exchange.mutate().request(builder.build()).build());
        } catch (Exception e) {
            return reject(exchange, HttpStatus.UNAUTHORIZED, 20002, "登录已过期，请重新登录", trace);
        }
    }

    private boolean isPublic(String path, HttpMethod method) {
        if (path.startsWith("/actuator")) return true;
        // Swagger / OpenAPI 文档：现场演示需要直接打开，不做鉴权
        if (path.startsWith("/swagger-ui")) return true;
        if (path.startsWith("/swagger")) return true;
        if (path.startsWith("/v3/api-docs")) return true;
        if (path.startsWith("/api-docs")) return true;
        if (path.startsWith("/webjars")) return true;
        if (path.startsWith("/api/v1/auth/")) return true;
        if (path.startsWith("/api/v1/catalog/")) return true;
        if (HttpMethod.GET.equals(method) && path.startsWith("/api/v1/lineups")) return true;
        if (path.startsWith("/api/v1/maps")) return true;
        return false;
    }

    private Mono<Void> reject(ServerWebExchange exchange, HttpStatus status, int code, String message, String trace) {
        exchange.getResponse().setStatusCode(status);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
        String body = "{\"code\":" + code + ",\"message\":\"" + message + "\",\"data\":null,\"traceId\":\"" + trace + "\"}";
        DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return exchange.getResponse().writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
