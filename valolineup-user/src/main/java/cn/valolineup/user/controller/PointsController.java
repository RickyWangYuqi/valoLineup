package cn.valolineup.user.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.user.service.PointsService;
import cn.valolineup.user.vo.AccountVO;
import cn.valolineup.user.vo.RecordVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/points")
public class PointsController {

    private final PointsService pointsService;

    public PointsController(PointsService pointsService) {
        this.pointsService = pointsService;
    }

    @GetMapping("/account")
    public ApiResponse<AccountVO> account(@RequestHeader("X-User-Id") Long userId) {
        return ApiResponse.ok(pointsService.account(userId));
    }

    @PostMapping("/checkin")
    public ApiResponse<AccountVO> checkin(@RequestHeader("X-User-Id") Long userId) {
        return ApiResponse.ok(pointsService.checkin(userId));
    }

    @GetMapping("/records")
    public ApiResponse<PageResult<RecordVO>> records(@RequestHeader("X-User-Id") Long userId,
                                                     @RequestParam(defaultValue = "1") int page,
                                                     @RequestParam(defaultValue = "10") int size,
                                                     @RequestParam(required = false) String source) {
        return ApiResponse.ok(pointsService.records(userId, page, size, source));
    }
}
