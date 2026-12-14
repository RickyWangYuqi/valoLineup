package cn.valolineup.lineup.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.lineup.service.LineupService;
import cn.valolineup.lineup.vo.LineupDetailVO;
import cn.valolineup.lineup.vo.LineupListVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/internal/lineups/admin")
public class InternalAdminLineupController {

    private final LineupService lineupService;

    public InternalAdminLineupController(LineupService lineupService) {
        this.lineupService = lineupService;
    }

    @GetMapping
    public ApiResponse<PageResult<LineupListVO>> list(@RequestParam(required = false) Long mapId,
                                                     @RequestParam(required = false) Integer status,
                                                     @RequestParam(required = false) String q,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.ok(lineupService.adminQuery(mapId, status, q, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<LineupDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(lineupService.adminDetail(id));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(lineupService.adminUpdate(id, body));
    }
}
