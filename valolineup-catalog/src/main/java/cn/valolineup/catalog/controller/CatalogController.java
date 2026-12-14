package cn.valolineup.catalog.controller;

import cn.valolineup.catalog.entity.AbilityEntity;
import cn.valolineup.catalog.entity.AgentEntity;
import cn.valolineup.catalog.entity.MapEntity;
import cn.valolineup.catalog.mapper.AbilityMapper;
import cn.valolineup.catalog.mapper.AgentMapper;
import cn.valolineup.catalog.mapper.MapMapper;
import cn.valolineup.common.api.ApiResponse;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/catalog")
public class CatalogController {

    private final MapMapper mapMapper;
    private final AgentMapper agentMapper;
    private final AbilityMapper abilityMapper;

    public CatalogController(MapMapper mapMapper, AgentMapper agentMapper, AbilityMapper abilityMapper) {
        this.mapMapper = mapMapper;
        this.agentMapper = agentMapper;
        this.abilityMapper = abilityMapper;
    }

    @GetMapping("/maps")
    public ApiResponse<List<MapEntity>> maps() {
        return ApiResponse.ok(mapMapper.selectList(new LambdaQueryWrapper<MapEntity>()
                .orderByAsc(MapEntity::getSort)
                .orderByAsc(MapEntity::getId)));
    }

    @GetMapping("/maps/{mapId}/agents")
    public ApiResponse<List<AgentEntity>> agents(@PathVariable Long mapId) {
        return ApiResponse.ok(agentMapper.selectList(new LambdaQueryWrapper<AgentEntity>()
                .orderByAsc(AgentEntity::getSort)
                .orderByAsc(AgentEntity::getId)));
    }

    @GetMapping("/agents/{agentId}/abilities")
    public ApiResponse<List<AbilityEntity>> abilities(@PathVariable Long agentId) {
        return ApiResponse.ok(abilityMapper.selectList(new LambdaQueryWrapper<AbilityEntity>()
                .eq(AbilityEntity::getAgentId, agentId)
                .orderByAsc(AbilityEntity::getSort)
                .orderByAsc(AbilityEntity::getId)));
    }
}
