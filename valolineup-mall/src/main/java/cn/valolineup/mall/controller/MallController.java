package cn.valolineup.mall.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.mall.service.MallService;
import cn.valolineup.mall.vo.GoodsVO;
import cn.valolineup.mall.vo.OrderVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
public class MallController {

    private final MallService mallService;

    public MallController(MallService mallService) {
        this.mallService = mallService;
    }

    @GetMapping("/api/v1/goods")
    public ApiResponse<List<GoodsVO>> goods(@RequestParam(required = false) String type) {
        return ApiResponse.ok(mallService.goods(type));
    }

    @PostMapping("/api/v1/orders")
    public ApiResponse<OrderVO> redeem(@RequestHeader("X-User-Id") Long userId,
                                       @RequestHeader(value = "X-Request-Id", required = false) String requestId,
                                       @RequestHeader(value = "X-Demo-Fail", required = false) String failMode,
                                       @RequestBody Map<String, Object> body) {
        Long goodsId = Long.valueOf(String.valueOf(body.get("goodsId")));
        return ApiResponse.ok(mallService.redeem(userId, goodsId, requestId, failMode));
    }

    @GetMapping("/api/v1/orders/{orderNo}")
    public ApiResponse<OrderVO> order(@RequestHeader("X-User-Id") Long userId,
                                      @PathVariable String orderNo) {
        return ApiResponse.ok(mallService.order(userId, orderNo));
    }
}
