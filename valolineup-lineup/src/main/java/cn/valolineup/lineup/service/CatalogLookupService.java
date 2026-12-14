package cn.valolineup.lineup.service;

import cn.valolineup.lineup.client.CatalogClient;
import com.alibaba.csp.sentinel.annotation.SentinelResource;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 字典查询单独成 Bean，@SentinelResource 才能被 AOP 代理（同类内部调用不会经过代理）。
 * catalogLookup 熔断打开后直接返回空字典，详情仍可展示，只是名称显示为未知。
 */
@Service
public class CatalogLookupService {

    private final CatalogClient catalogClient;

    public CatalogLookupService(CatalogClient catalogClient) {
        this.catalogClient = catalogClient;
    }

    @SentinelResource(value = "catalogLookup", fallback = "fallback")
    public Dict load() {
        return new Dict(
                catalogClient.maps().getData(),
                catalogClient.agents().getData(),
                catalogClient.abilities().getData());
    }

    /** 熔断/异常时的降级结果：空字典 */
    public Dict fallback(Throwable t) {
        return new Dict(List.of(), List.of(), List.of());
    }

    public record Dict(List<CatalogClient.MapDto> maps,
                       List<CatalogClient.AgentDto> agents,
                       List<CatalogClient.AbilityDto> abilities) {
    }
}
