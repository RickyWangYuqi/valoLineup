package cn.valolineup.user.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.seata.core.context.RootContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * 接收上游传入的 TX_XID 并在本线程绑定，使本地写库注册为全局事务的分支。
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class SeataXidFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(SeataXidFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String xid = request.getHeader("TX_XID");
        boolean bound = xid != null && !xid.isBlank();
        if (bound) {
            RootContext.bind(xid);
            log.info("[seata] bind xid={} uri={}", xid, request.getRequestURI());
        }
        try {
            chain.doFilter(request, response);
        } finally {
            if (bound) {
                RootContext.unbind();
            }
        }
    }
}
