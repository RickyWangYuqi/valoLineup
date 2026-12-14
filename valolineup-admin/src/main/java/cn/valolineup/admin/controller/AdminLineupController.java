package cn.valolineup.admin.controller;

import cn.valolineup.admin.client.CatalogClient;
import cn.valolineup.admin.client.LineupClient;
import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/lineups")
public class AdminLineupController {

    private static final Logger log = LoggerFactory.getLogger(AdminLineupController.class);

    private final LineupClient lineupClient;
    private final CatalogClient catalogClient;

    public AdminLineupController(LineupClient lineupClient, CatalogClient catalogClient) {
        this.lineupClient = lineupClient;
        this.catalogClient = catalogClient;
    }

    private void requireAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    @GetMapping
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam(required = false) Long mapId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size) {
        requireAdmin(role);
        return lineupClient.adminList(mapId, status, q, page, size);
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id) {
        requireAdmin(role);
        return lineupClient.adminDetail(id);
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        requireAdmin(role);
        ApiResponse<Map<String, Object>> res = lineupClient.adminUpdate(id, body);
        if (res.getCode() != 0 || res.getData() == null) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "保存失败，请稍后重试");
        }
        Map<String, Object> d = res.getData();
        try {
            long oldMap = Long.parseLong(String.valueOf(d.get("oldMapId")));
            long newMap = Long.parseLong(String.valueOf(d.get("mapId")));
            long oldAgent = Long.parseLong(String.valueOf(d.get("oldAgentId")));
            long newAgent = Long.parseLong(String.valueOf(d.get("agentId")));
            if (oldMap != newMap) {
                catalogClient.lineupCount(oldMap, oldAgent, -1);
                catalogClient.lineupCount(newMap, newAgent, 1);
            } else if (oldAgent != newAgent) {
                catalogClient.lineupCount(newMap, oldAgent, -1);
                catalogClient.lineupCount(newMap, newAgent, 1);
            }
        } catch (Exception e) {
            log.warn("adjust lineup count failed: {}", e.getMessage());
        }
        return ApiResponse.ok(d);
    }
}
