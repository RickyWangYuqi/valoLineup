package cn.valolineup.auth;

import cn.valolineup.common.jwt.JwtUtil;
import io.jsonwebtoken.Claims;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JwtUtilTest {

    private static final String SECRET = java.util.UUID.randomUUID().toString();
    private static final String OTHER = java.util.UUID.randomUUID().toString();

    @Test
    void createAndParse() {
        String token = JwtUtil.create(7L, "creator", "测试玩家", SECRET, 60_000L);
        assertNotNull(token);
        Claims claims = JwtUtil.parse(token, SECRET);
        assertEquals("7", claims.getSubject());
        assertEquals("creator", claims.get("role"));
        assertEquals("测试玩家", claims.get("nickname"));
    }

    @Test
    void wrongSecretRejected() {
        String token = JwtUtil.create(1L, "creator", "测试玩家", SECRET, 60_000L);
        assertThrows(Exception.class, () -> JwtUtil.parse(token, OTHER));
    }

    @Test
    void expiredRejected() {
        String token = JwtUtil.create(1L, "creator", "测试玩家", SECRET, -1_000L);
        assertThrows(Exception.class, () -> JwtUtil.parse(token, SECRET));
    }

    @Test
    void tamperedRejected() {
        String token = JwtUtil.create(1L, "creator", "测试玩家", SECRET, 60_000L);
        String broken = token.substring(0, token.length() - 3) + "abc";
        assertThrows(Exception.class, () -> JwtUtil.parse(broken, SECRET));
    }
}
