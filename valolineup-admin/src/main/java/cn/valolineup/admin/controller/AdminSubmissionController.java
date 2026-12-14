package cn.valolineup.admin.controller;

import cn.valolineup.admin.service.ReviewService;
import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/submissions")
public class AdminSubmissionController {

    private final ReviewService reviewService;

    public AdminSubmissionController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    private void requireAdmin(String role) {
        if (!"admin".equals(role)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
    }

    @GetMapping
    public ApiResponse<PageResult<Map<String, Object>>> list(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size) {
        requireAdmin(role);
        return ApiResponse.ok(reviewService.list(status, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id) {
        requireAdmin(role);
        return ApiResponse.ok(reviewService.detail(id));
    }

    @PutMapping("/{id}/review")
    public ApiResponse<Void> review(
            @RequestHeader(value = "X-User-Role", required = false) String role,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        requireAdmin(role);
        boolean pass = Boolean.parseBoolean(String.valueOf(body.get("pass")));
        Object reason = body.get("reason");
        reviewService.review(id, pass, reason == null ? null : String.valueOf(reason));
        return ApiResponse.ok();
    }
}
