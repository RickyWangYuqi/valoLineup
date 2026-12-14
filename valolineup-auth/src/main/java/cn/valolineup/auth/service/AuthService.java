package cn.valolineup.auth.service;

import cn.valolineup.auth.dto.LoginRequest;
import cn.valolineup.auth.dto.LoginResponse;
import cn.valolineup.auth.dto.RegisterRequest;
import cn.valolineup.auth.entity.UserEntity;
import cn.valolineup.auth.mapper.UserMapper;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.common.jwt.JwtUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import io.jsonwebtoken.Claims;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserMapper userMapper;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.jwt.secret}")
    private String secret;

    @Value("${app.jwt.access-ttl}")
    private long accessTtl;

    @Value("${app.jwt.refresh-ttl}")
    private long refreshTtl;

    public AuthService(UserMapper userMapper, PasswordEncoder passwordEncoder) {
        this.userMapper = userMapper;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public LoginResponse register(RegisterRequest req) {
        Long exists = userMapper.selectCount(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getUsername, req.getAccount().trim()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "该账号已注册");
        }
        UserEntity user = new UserEntity();
        user.setUsername(req.getAccount().trim());
        user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                ? req.getAccount().trim() : req.getNickname().trim());
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setRole("creator");
        user.setStatus(1);
        userMapper.insert(user);
        return issue(user);
    }

    public LoginResponse login(LoginRequest req) {
        UserEntity user = userMapper.selectOne(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getUsername, req.getAccount().trim()));
        if (user == null || !passwordEncoder.matches(req.getPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.PARAM_INVALID, "账号或密码不正确");
        }
        if (user.getStatus() != null && user.getStatus() == 0) {
            throw new BizException(ErrorCode.FORBIDDEN, "账号已停用");
        }
        return issue(user);
    }

    public LoginResponse refresh(String refreshToken) {
        try {
            Claims claims = JwtUtil.parse(refreshToken, secret);
            if (!"refresh".equals(String.valueOf(claims.get("typ")))) {
                throw new BizException(ErrorCode.TOKEN_EXPIRED, "刷新令牌无效");
            }
            Long userId = Long.valueOf(claims.getSubject());
            UserEntity user = userMapper.selectById(userId);
            if (user == null) {
                throw new BizException(ErrorCode.UNAUTHORIZED);
            }
            return issue(user);
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED, "登录已过期，请重新登录");
        }
    }

    private LoginResponse issue(UserEntity user) {
        String access = JwtUtil.create(user.getId(), user.getRole(), user.getNickname(), secret, accessTtl);
        String refresh = io.jsonwebtoken.Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("typ", "refresh")
                .issuedAt(new java.util.Date())
                .expiration(new java.util.Date(System.currentTimeMillis() + refreshTtl))
                .signWith(io.jsonwebtoken.security.Keys.hmacShaKeyFor(secret.getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .compact();
        return new LoginResponse(access, refresh, user.getId(), user.getNickname(), user.getRole());
    }
}
