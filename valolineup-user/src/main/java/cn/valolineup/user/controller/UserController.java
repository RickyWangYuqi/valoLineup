package cn.valolineup.user.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.user.service.UserService;
import cn.valolineup.user.vo.UserVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping("/me")
    public ApiResponse<UserVO> me(@RequestHeader("X-User-Id") Long userId) {
        return ApiResponse.ok(userService.me(userId));
    }

    @PutMapping("/me")
    public ApiResponse<UserVO> update(@RequestHeader("X-User-Id") Long userId,
                                      @RequestBody Map<String, String> body) {
        return ApiResponse.ok(userService.update(userId, body.get("nickname")));
    }
}
