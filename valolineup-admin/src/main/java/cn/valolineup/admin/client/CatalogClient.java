package cn.valolineup.admin.client;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "valolineup-catalog")
public interface CatalogClient {

    @PostMapping("/internal/catalog/lineup-created")
    ApiResponse<Void> lineupCreated(@RequestParam("mapId") Long mapId, @RequestParam("agentId") Long agentId);

    @PostMapping("/internal/catalog/lineup-count")
    ApiResponse<Void> lineupCount(@RequestParam("mapId") Long mapId,
                                  @RequestParam("agentId") Long agentId,
                                  @RequestParam("delta") int delta);
}
