package cn.valolineup.gateway.config;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

import java.net.URI;

/**
 * 网关的 Swagger UI 重定向。
 *
 * <p>8 个业务服务是 Spring MVC，springdoc 会自己把 {@code /swagger-ui/index.html} 注入 configUrl，
 * 所以各服务直接访问即可。网关是 WebFlux，springdoc 只注册了静态资源，页面不会注入 configUrl，
 * 打开会落到 Swagger 官方的 Petstore 示例。这里统一把两个常见地址跳到自托管的聚合页
 * {@code /swagger/index.html}，页面里用 configUrl 拉 {@code /v3/api-docs/swagger-config}
 * （网关的 springdoc 已列出 8 个服务的 /api-docs/xxx）。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class SwaggerUiRedirectFilter implements WebFilter {

    private static final String TARGET = "/swagger/index.html";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String path = exchange.getRequest().getURI().getPath();
        if ("/swagger-ui.html".equals(path) || "/swagger-ui/index.html".equals(path)) {
            exchange.getResponse().setStatusCode(HttpStatus.FOUND);
            exchange.getResponse().getHeaders().setLocation(URI.create(TARGET));
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }
}
