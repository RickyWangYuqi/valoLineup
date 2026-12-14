package cn.valolineup.lineup.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.context.config.annotation.RefreshScope;
import org.springframework.stereotype.Component;

/**
 * 可在 Nacos 配置中心动态刷新的参数。
 * DataId: valolineup-lineup.yml，改动后无需重启，下一次请求即生效。
 */
@Component
@RefreshScope
public class TunableConfig {

    /** 点位详情缓存秒数，默认 300；Nacos 改小后可直接观察 Redis TTL 变化 */
    @Value("${app.tunable.detail-cache-seconds:300}")
    private long detailCacheSeconds;

    /** 热门搜索返回条数 */
    @Value("${app.tunable.hot-keywords-limit:6}")
    private int hotKeywordsLimit;

    public long getDetailCacheSeconds() {
        return detailCacheSeconds;
    }

    public int getHotKeywordsLimit() {
        return hotKeywordsLimit;
    }
}
