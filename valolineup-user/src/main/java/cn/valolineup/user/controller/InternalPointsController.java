package cn.valolineup.user.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.user.service.PointsService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** 供商城/内容服务调用，网关不开放 /internal/** */
@RestController
@RequestMapping("/internal/points")
public class InternalPointsController {

    private final PointsService pointsService;

    public InternalPointsController(PointsService pointsService) {
        this.pointsService = pointsService;
    }

    @PostMapping("/deduct")
    public ApiResponse<Map<String, Object>> deduct(@RequestBody Map<String, Object> body) {
        Long userId = Long.valueOf(String.valueOf(body.get("userId")));
        int points = Integer.parseInt(String.valueOf(body.get("points")));
        String bizNo = String.valueOf(body.get("bizNo"));
        Integer balance = pointsService.deduct(userId, points, bizNo);
        return ApiResponse.ok(Map.of("ok", true, "balance", balance));
    }

    @PostMapping("/grant")
    public ApiResponse<Map<String, Object>> grant(@RequestBody Map<String, Object> body) {
        try {
            Long userId = Long.valueOf(String.valueOf(body.get("userId")));
            int points = Integer.parseInt(String.valueOf(body.get("points")));
            String source = String.valueOf(body.getOrDefault("source", "补发"));
            String refId = body.get("refId") == null ? null : String.valueOf(body.get("refId"));
            pointsService.grant(userId, points, source, refId);
            return ApiResponse.ok(Map.of("ok", true));
        } catch (BizException e) {
            throw e;
        }
    }
}
