package cn.valolineup.lineup.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.lineup.service.LineupService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/internal/lineups/recheck")
public class InternalRecheckController {

    private final LineupService lineupService;

    public InternalRecheckController(LineupService lineupService) {
        this.lineupService = lineupService;
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> candidates(@RequestParam(required = false) String mapIds,
                                                            @RequestParam(required = false) String agentIds) {
        return ApiResponse.ok(lineupService.recheckCandidates(parse(mapIds), parse(agentIds)));
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> apply(@RequestBody Map<String, Object> body) {
        String version = String.valueOf(body.getOrDefault("version", ""));
        List<Long> valid = toIds(body.get("validIds"));
        List<Long> invalid = toIds(body.get("invalidIds"));
        return ApiResponse.ok(lineupService.recheckApply(version, valid, invalid));
    }

    private List<Long> parse(String csv) {
        List<Long> ids = new ArrayList<>();
        if (csv == null || csv.isBlank()) {
            return ids;
        }
        for (String s : csv.split(",")) {
            if (!s.isBlank()) {
                ids.add(Long.valueOf(s.trim()));
            }
        }
        return ids;
    }

    private List<Long> toIds(Object o) {
        List<Long> ids = new ArrayList<>();
        if (o instanceof List) {
            for (Object x : (List<?>) o) {
                ids.add(Long.valueOf(String.valueOf(x)));
            }
        }
        return ids;
    }
}
