package cn.valolineup.mall.config;

import feign.RequestInterceptor;
import org.apache.seata.core.context.RootContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 把全局事务 XID 透传到下游服务；下游凭 XID 注册分支、写 undo_log。
 */
@Configuration
public class SeataFeignXidConfig {

    @Bean
    public RequestInterceptor seataXidInterceptor() {
        return template -> {
            String xid = RootContext.getXID();
            if (xid != null && !xid.isEmpty()) {
                template.header("TX_XID", xid);
            }
        };
    }
}
