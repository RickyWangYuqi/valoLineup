package cn.valolineup.catalog.controller;

import cn.valolineup.catalog.entity.MapEntity;
import cn.valolineup.catalog.mapper.MapMapper;
import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/maps")
public class AdminMapController {

    private final MapMapper mapMapper;

    public AdminMapController(MapMapper mapMapper) {
        this.mapMapper = mapMapper;
    }

    private void requireAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    @GetMapping
    public ApiResponse<List<MapEntity>> list(@RequestHeader(value = "X-User-Role", required = false) String role) {
        requireAdmin(role);
        return ApiResponse.ok(mapMapper.selectList(new LambdaQueryWrapper<MapEntity>()
                .orderByAsc(MapEntity::getSort).orderByAsc(MapEntity::getId)));
    }

    @PostMapping
    public ApiResponse<MapEntity> create(@RequestHeader(value = "X-User-Role", required = false) String role,
                                         @RequestBody Map<String, Object> body) {
        requireAdmin(role);
        String code = str(body.get("code"));
        String nameCn = str(body.get("nameCn"));
        if (code.isBlank() || nameCn.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写地图代号与名称");
        }
        Long exists = mapMapper.selectCount(new LambdaQueryWrapper<MapEntity>()
                .eq(MapEntity::getCode, code.trim().toUpperCase()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "地图代号已存在");
        }
        MapEntity m = new MapEntity();
        m.setCode(code.trim().toUpperCase());
        m.setNameCn(nameCn.trim());
        m.setSites(str(body.get("sites")));
        m.setCoverUrl(str(body.get("coverUrl")));
        m.setNote(str(body.get("note")));
        m.setLineupCount(0);
        m.setSort((int) (System.currentTimeMillis() % 1000));
        mapMapper.insert(m);
        return ApiResponse.ok(m);
    }

    @PutMapping("/{id}")
    public ApiResponse<MapEntity> update(@RequestHeader(value = "X-User-Role", required = false) String role,
                                         @PathVariable Long id,
                                         @RequestBody Map<String, Object> body) {
        requireAdmin(role);
        MapEntity m = mapMapper.selectById(id);
        if (m == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "地图不存在");
        }
        if (body.containsKey("code")) {
            String code = str(body.get("code")).trim().toUpperCase();
            if (!code.isBlank() && !code.equals(m.getCode())) {
                Long exists = mapMapper.selectCount(new LambdaQueryWrapper<MapEntity>()
                        .eq(MapEntity::getCode, code));
                if (exists != null && exists > 0) {
                    throw new BizException(ErrorCode.PARAM_INVALID, "地图代号已存在");
                }
                m.setCode(code);
            }
        }
        if (body.containsKey("nameCn") && !str(body.get("nameCn")).isBlank()) {
            m.setNameCn(str(body.get("nameCn")).trim());
        }
        if (body.containsKey("sites")) {
            m.setSites(str(body.get("sites")));
        }
        if (body.containsKey("coverUrl")) {
            m.setCoverUrl(str(body.get("coverUrl")));
        }
        if (body.containsKey("note")) {
            m.setNote(str(body.get("note")));
        }
        mapMapper.updateById(m);
        return ApiResponse.ok(m);
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
