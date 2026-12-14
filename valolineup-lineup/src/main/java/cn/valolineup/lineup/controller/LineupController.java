package cn.valolineup.lineup.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.lineup.config.TunableConfig;
import cn.valolineup.lineup.service.LineupService;
import cn.valolineup.lineup.vo.LineupDetailVO;
import cn.valolineup.lineup.vo.LineupListVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/lineups")
public class LineupController {

    private final LineupService lineupService;
    private final TunableConfig tunable;

    public LineupController(LineupService lineupService, TunableConfig tunable) {
        this.lineupService = lineupService;
        this.tunable = tunable;
    }

    @GetMapping
    public ApiResponse<PageResult<LineupListVO>> list(@RequestParam(required = false) Long mapId,
                                                      @RequestParam(required = false) Integer side,
                                                      @RequestParam(required = false) Long agentId,
                                                      @RequestParam(required = false) Long abilityId,
                                                      @RequestParam(required = false) String q,
                                                      @RequestParam(required = false) String sort,
                                                      @RequestParam(defaultValue = "1") int page,
                                                      @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(lineupService.query(mapId, side, agentId, abilityId, q, sort, page, size));
    }

    @GetMapping("/stats")
    public ApiResponse<java.util.Map<String, Object>> stats() {
        return ApiResponse.ok(lineupService.stats());
    }

    @GetMapping("/hot")
    public ApiResponse<java.util.List<java.util.Map<String, Object>>> hot(
            @RequestParam(required = false) Integer limit) {
        // 不传就用 Nacos 下发的 app.tunable.hot-keywords-limit（默认 6），这样改配置不用重启
        int n = limit != null ? limit : tunable.getHotKeywordsLimit();
        return ApiResponse.ok(lineupService.hotKeywords(n));
    }

    @GetMapping("/{id}")
    public ApiResponse<LineupDetailVO> detail(@PathVariable Long id) {
        return ApiResponse.ok(lineupService.detail(id));
    }
}
