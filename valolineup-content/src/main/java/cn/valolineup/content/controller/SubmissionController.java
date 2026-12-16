package cn.valolineup.content.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.content.service.SubmissionService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/submissions")
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping
    public ApiResponse<Map<String, Object>> create(@RequestHeader("X-User-Id") Long userId,
                                                   @RequestHeader(value = "X-User-Nickname", required = false) String nickname,
                                                   @RequestBody Map<String, Object> body) {
        return ApiResponse.ok(submissionService.create(userId, nickname == null ? "匿名" : UriUtils.decode(nickname, StandardCharsets.UTF_8), body));
    }

    @GetMapping("/mine")
    public ApiResponse<PageResult<Map<String, Object>>> mine(@RequestHeader("X-User-Id") Long userId,
                                                             @RequestParam(defaultValue = "1") int page,
                                                             @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.ok(submissionService.mine(userId, page, size));
    }

    @GetMapping("/{id}")
    public ApiResponse<Map<String, Object>> detail(@RequestHeader("X-User-Id") Long userId,
                                                   @PathVariable Long id) {
        return ApiResponse.ok(submissionService.detail(userId, id));
    }
}
