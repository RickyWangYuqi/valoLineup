package cn.valolineup.admin.client;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.util.Map;

@FeignClient(name = "valolineup-user")
public interface UserClient {

    @PostMapping("/internal/points/grant")
    ApiResponse<Map<String, Object>> grant(@RequestBody Map<String, Object> body);
}
