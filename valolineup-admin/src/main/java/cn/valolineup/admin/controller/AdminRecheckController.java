package cn.valolineup.admin.controller;

import cn.valolineup.admin.client.LineupClient;
import cn.valolineup.admin.entity.RecheckLogEntity;
import cn.valolineup.admin.mapper.RecheckLogMapper;
import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/recheck")
public class AdminRecheckController {

    private final LineupClient lineupClient;
    private final RecheckLogMapper recheckLogMapper;

    public AdminRecheckController(LineupClient lineupClient, RecheckLogMapper recheckLogMapper) {
        this.lineupClient = lineupClient;
        this.recheckLogMapper = recheckLogMapper;
    }

    private void requireAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    @GetMapping("/candidates")
    public ApiResponse<List<Map<String, Object>>> candidates(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam(required = false) String mapIds,
            @RequestParam(required = false) String agentIds) {
        requireAdmin(role);
        return lineupClient.recheckCandidates(mapIds, agentIds);
    }

    @PostMapping("/apply")
    public ApiResponse<Map<String, Object>> apply(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestHeader(value = "X-User-Nickname", required = false) String nickname,
            @RequestBody Map<String, Object> body) {
        requireAdmin(role);
        ApiResponse<Map<String, Object>> res = lineupClient.recheckApply(body);
        if (res.getCode() != 0 || res.getData() == null) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "复核提交失败，请稍后重试");
        }
        Map<String, Object> data = res.getData();
        RecheckLogEntity log = new RecheckLogEntity();
        log.setVersion(String.valueOf(body.getOrDefault("version", "")));
        log.setMapIds(String.valueOf(body.getOrDefault("mapIds", "")));
        log.setAgentIds(String.valueOf(body.getOrDefault("agentIds", "")));
        log.setValidCount(((Number) data.getOrDefault("valid", 0)).intValue());
        log.setInvalidCount(((Number) data.getOrDefault("invalid", 0)).intValue());
        log.setOperator(nickname == null ? "admin" : UriUtils.decode(nickname, StandardCharsets.UTF_8));
        log.setCreateTime(LocalDateTime.now());
        recheckLogMapper.insert(log);
        data.put("logId", log.getId());
        return ApiResponse.ok(data);
    }
}
