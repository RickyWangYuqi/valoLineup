package cn.valolineup.content.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.content.service.SubmissionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 供运营服务（C09）读取投稿与回写审核结果。
 * t_submission / t_submission_image 由内容服务独占读写，运营服务不再直连该库表。
 * 网关只路由 /api/v1，/internal/** 不对外暴露。
 */
@RestController
@RequestMapping("/internal/submissions")
public class InternalSubmissionController {

    private final SubmissionService submissionService;

    public InternalSubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @GetMapping
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(submissionService.adminList(status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@PathVariable Long id) {
        return ApiResponse.ok(submissionService.adminDetail(id));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<Void> markReviewed(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean pass = Boolean.parseBoolean(String.valueOf(body.get("pass")));
        Object reason = body.get("reason");
        Object lineupId = body.get("lineupId");
        submissionService.markReviewed(
                id,
                pass,
                reason == null ? null : String.valueOf(reason),
                lineupId == null ? null : Long.valueOf(String.valueOf(lineupId)));
        return ApiResponse.ok();
    }
}
