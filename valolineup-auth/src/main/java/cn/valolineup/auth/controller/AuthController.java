package cn.valolineup.auth.controller;

import cn.valolineup.auth.dto.LoginRequest;
import cn.valolineup.auth.dto.LoginResponse;
import cn.valolineup.auth.dto.RegisterRequest;
import cn.valolineup.auth.dto.TokenRequest;
import cn.valolineup.auth.service.AuthService;
import cn.valolineup.common.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public ApiResponse<LoginResponse> register(@Valid @RequestBody RegisterRequest req) {
        return ApiResponse.ok(authService.register(req));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest req) {
        return ApiResponse.ok(authService.login(req));
    }

    @PostMapping("/refresh")
    public ApiResponse<LoginResponse> refresh(@Valid @RequestBody TokenRequest req) {
        return ApiResponse.ok(authService.refresh(req.getRefreshToken()));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout() {
        // 无状态令牌：客户端丢弃即可；如需强制失效，可在网关加 Redis 黑名单
        return ApiResponse.ok();
    }
}
