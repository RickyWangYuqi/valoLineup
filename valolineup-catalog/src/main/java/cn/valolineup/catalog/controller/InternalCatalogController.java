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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 供其他服务读取的字典接口，网关不对外开放 /internal/** */
@RestController
@RequestMapping("/internal/catalog")
public class InternalCatalogController {

    private final MapMapper mapMapper;
    private final AgentMapper agentMapper;
    private final AbilityMapper abilityMapper;

    public InternalCatalogController(MapMapper mapMapper, AgentMapper agentMapper, AbilityMapper abilityMapper) {
        this.mapMapper = mapMapper;
        this.agentMapper = agentMapper;
        this.abilityMapper = abilityMapper;
    }

    @GetMapping("/maps")
    public ApiResponse<List<MapEntity>> maps() {
        return ApiResponse.ok(mapMapper.selectList(new LambdaQueryWrapper<MapEntity>()
                .orderByAsc(MapEntity::getSort).orderByAsc(MapEntity::getId)));
    }

    @GetMapping("/agents")
    public ApiResponse<List<AgentEntity>> agents() {
        return ApiResponse.ok(agentMapper.selectList(new LambdaQueryWrapper<AgentEntity>()
                .orderByAsc(AgentEntity::getSort).orderByAsc(AgentEntity::getId)));
    }

    @GetMapping("/abilities")
    public ApiResponse<List<AbilityEntity>> abilities() {
        return ApiResponse.ok(abilityMapper.selectList(new LambdaQueryWrapper<AbilityEntity>()
                .orderByAsc(AbilityEntity::getAgentId).orderByAsc(AbilityEntity::getSort)));
    }
}
