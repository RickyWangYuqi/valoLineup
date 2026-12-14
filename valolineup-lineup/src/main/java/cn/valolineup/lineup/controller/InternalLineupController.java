package cn.valolineup.lineup.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.lineup.service.LineupService;
import cn.valolineup.lineup.vo.LineupListVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** 供互动/内容服务批量取点位摘要，网关不开放 /internal/** */
@RestController
@RequestMapping("/internal/lineups")
public class InternalLineupController {

    private final LineupService lineupService;

    public InternalLineupController(LineupService lineupService) {
        this.lineupService = lineupService;
    }

    @GetMapping("/batch")
    public ApiResponse<List<LineupListVO>> batch(@RequestParam("ids") String ids) {
        return ApiResponse.ok(lineupService.batch(ids));
    }

    /** 收藏数回写：互动服务在收藏/取消收藏成功后调用，delta 为 +1 / -1 */
    @PostMapping("/{id}/collect")
    public ApiResponse<Map<String, Object>> collect(@PathVariable Long id,
                                                    @RequestParam(value = "delta", defaultValue = "1") int delta) {
        return ApiResponse.ok(lineupService.bumpCollections(id, delta));
    }
}
