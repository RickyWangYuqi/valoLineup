package cn.valolineup.catalog.controller;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/internal")
public class ScaffoldController {

    @Value("${spring.application.name}")
    private String appName;

    @GetMapping("/info")
    public ApiResponse<Map<String, Object>> info() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("service", appName);
        data.put("stage", "CATALOG_READY");
        data.put("runtime", "lite");
        data.put("time", OffsetDateTime.now().toString());
        return ApiResponse.ok(data);
    }
}
