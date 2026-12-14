package cn.valolineup.catalog.controller;

import cn.valolineup.catalog.entity.AgentEntity;
import cn.valolineup.catalog.entity.MapEntity;
import cn.valolineup.catalog.mapper.AgentMapper;
import cn.valolineup.catalog.mapper.MapMapper;
import cn.valolineup.common.api.ApiResponse;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** 点位上架后由运营服务调用，维护地图/英雄的点位数计数 */
@RestController
@RequestMapping("/internal/catalog")
public class InternalCatalogCountController {

    private final MapMapper mapMapper;
    private final AgentMapper agentMapper;

    public InternalCatalogCountController(MapMapper mapMapper, AgentMapper agentMapper) {
        this.mapMapper = mapMapper;
        this.agentMapper = agentMapper;
    }

    @PostMapping("/lineup-count")
    public ApiResponse<Void> count(@RequestParam Long mapId, @RequestParam Long agentId, @RequestParam int delta) {
        mapMapper.update(null, new LambdaUpdateWrapper<MapEntity>()
                .eq(MapEntity::getId, mapId)
                .setSql("lineup_count = GREATEST(lineup_count + (" + delta + "), 0)"));
        agentMapper.update(null, new LambdaUpdateWrapper<AgentEntity>()
                .eq(AgentEntity::getId, agentId)
                .setSql("lineup_count = GREATEST(lineup_count + (" + delta + "), 0)"));
        return ApiResponse.ok();
    }

    @PostMapping("/lineup-created")
    public ApiResponse<Void> created(@RequestParam Long mapId, @RequestParam Long agentId) {
        mapMapper.update(null, new LambdaUpdateWrapper<MapEntity>()
                .eq(MapEntity::getId, mapId)
                .setSql("lineup_count = lineup_count + 1"));
        agentMapper.update(null, new LambdaUpdateWrapper<AgentEntity>()
                .eq(AgentEntity::getId, agentId)
                .setSql("lineup_count = lineup_count + 1"));
        return ApiResponse.ok();
    }
}
