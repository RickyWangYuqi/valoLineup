package cn.valolineup.auth;

import cn.valolineup.auth.dto.LoginRequest;
import cn.valolineup.auth.dto.LoginResponse;
import cn.valolineup.auth.dto.RegisterRequest;
import cn.valolineup.auth.entity.UserEntity;
import cn.valolineup.auth.mapper.UserMapper;
import cn.valolineup.auth.service.AuthService;
import cn.valolineup.common.error.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    private static final String ACCOUNT = java.util.UUID.randomUUID().toString();
    private static final String PASSWORD = java.util.UUID.randomUUID().toString();
    private static final String SECRET = java.util.UUID.randomUUID().toString();

    @Mock
    private UserMapper userMapper;

    private AuthService authService;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @BeforeEach
    void setUp() {
        authService = new AuthService(userMapper, encoder);
        ReflectionTestUtils.setField(authService, "secret", SECRET);
        ReflectionTestUtils.setField(authService, "accessTtl", 7_200_000L);
        ReflectionTestUtils.setField(authService, "refreshTtl", 604_800_000L);
    }

    private UserEntity user(String account, String rawPassword, int status) {
        UserEntity u = new UserEntity();
        u.setId(1L);
        u.setUsername(account);
        u.setNickname("测试玩家");
        u.setRole("creator");
        u.setStatus(status);
        u.setPasswordHash(encoder.encode(rawPassword));
        return u;
    }

    @Test
    void loginReturnsAccessAndRefreshToken() {
        when(userMapper.selectOne(any())).thenReturn(user(ACCOUNT, PASSWORD, 1));
        LoginRequest req = new LoginRequest();
        req.setAccount(ACCOUNT);
        req.setPassword(PASSWORD);

        LoginResponse res = authService.login(req);

        assertNotNull(res.getToken());
        assertNotNull(res.getRefreshToken());
        assertEquals("creator", res.getRole());
        assertEquals("测试玩家", res.getNickname());
    }

    @Test
    void loginWithWrongPasswordFails() {
        when(userMapper.selectOne(any())).thenReturn(user(ACCOUNT, PASSWORD, 1));
        LoginRequest req = new LoginRequest();
        req.setAccount(ACCOUNT);
        req.setPassword("wrong");

        BizException e = assertThrows(BizException.class, () -> authService.login(req));
        assertEquals(10001, e.getCode());
    }

    @Test
    void disabledAccountRejected() {
        when(userMapper.selectOne(any())).thenReturn(user(ACCOUNT, PASSWORD, 0));
        LoginRequest req = new LoginRequest();
        req.setAccount(ACCOUNT);
        req.setPassword(PASSWORD);

        BizException e = assertThrows(BizException.class, () -> authService.login(req));
        assertEquals(20003, e.getCode());
    }

    @Test
    void registerDuplicateAccountFails() {
        when(userMapper.selectCount(any())).thenReturn(1L);
        RegisterRequest req = new RegisterRequest();
        req.setAccount(ACCOUNT);
        req.setPassword(PASSWORD);
        req.setNickname("测试玩家");

        BizException e = assertThrows(BizException.class, () -> authService.register(req));
        assertEquals(10001, e.getCode());
    }

    @Test
    void registerCreatesUser() {
        when(userMapper.selectCount(any())).thenReturn(0L);
        doAnswer(inv -> {
            ((UserEntity) inv.getArgument(0)).setId(9L);
            return 1;
        }).when(userMapper).insert(any(UserEntity.class));

        RegisterRequest req = new RegisterRequest();
        req.setAccount("newbie");
        req.setPassword(PASSWORD);
        req.setNickname("新同学");

        LoginResponse res = authService.register(req);

        assertEquals(9L, res.getUserId());
        assertEquals("creator", res.getRole());
        assertNotNull(res.getToken());
    }

    private LoginResponse loginOnce() {
        when(userMapper.selectOne(any())).thenReturn(user(ACCOUNT, PASSWORD, 1));
        LoginRequest req = new LoginRequest();
        req.setAccount(ACCOUNT);
        req.setPassword(PASSWORD);
        return authService.login(req);
    }

    @Test
    void refreshWithAccessTokenFails() {
        // 用 access token 冒充 refresh token，应被 typ 校验拦下
        LoginResponse first = loginOnce();
        BizException e = assertThrows(BizException.class, () -> authService.refresh(first.getToken()));
        assertEquals(20002, e.getCode());
    }

    @Test
    void refreshWithRefreshTokenSucceeds() {
        when(userMapper.selectById(1L)).thenReturn(user(ACCOUNT, PASSWORD, 1));
        LoginResponse first = loginOnce();

        LoginResponse refreshed = authService.refresh(first.getRefreshToken());

        assertNotNull(refreshed.getToken());
        assertNotNull(refreshed.getRefreshToken());
    }
}
