package cn.valolineup.admin.client;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;

/**
 * 运营服务读投稿、回写审核结果一律走内容服务。
 * t_submission 的写权限属于 C07，C09 不再直连该表。
 */
@FeignClient(name = "valolineup-content")
public interface ContentClient {

    @GetMapping("/internal/submissions")
    ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size);

    @GetMapping("/internal/submissions/{id}")
    ApiResponse<Map<String, Object>> detail(@PathVariable("id") Long id);

    @PutMapping("/internal/submissions/{id}/status")
    ApiResponse<Void> markReviewed(@PathVariable("id") Long id, @RequestBody Map<String, Object> body);
}
