package cn.valolineup.admin.client;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Map;


@FeignClient(name = "valolineup-lineup")
public interface LineupClient {

    @PostMapping("/internal/lineups")
    ApiResponse<Map<String, Object>> create(@RequestBody Map<String, Object> body);

    @GetMapping("/internal/lineups/admin")
    ApiResponse<cn.valolineup.common.api.PageResult<Map<String, Object>>> adminList(
            @RequestParam(required = false) Long mapId,
            @RequestParam(required = false) Integer status,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "20") int size);

    @GetMapping("/internal/lineups/admin/{id}")
    ApiResponse<Map<String, Object>> adminDetail(@PathVariable("id") Long id);

    @GetMapping("/internal/lineups/recheck")
    ApiResponse<java.util.List<Map<String, Object>>> recheckCandidates(
            @RequestParam(required = false) String mapIds,
            @RequestParam(required = false) String agentIds);

    @PostMapping("/internal/lineups/recheck")
    ApiResponse<Map<String, Object>> recheckApply(@RequestBody Map<String, Object> body);

    @PutMapping("/internal/lineups/admin/{id}")
    ApiResponse<Map<String, Object>> adminUpdate(@PathVariable("id") Long id, @RequestBody Map<String, Object> body);
}
