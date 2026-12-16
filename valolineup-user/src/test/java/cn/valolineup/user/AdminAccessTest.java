package cn.valolineup.user;

import cn.valolineup.common.error.BizException;
import cn.valolineup.common.jwt.AdminAccess;
import cn.valolineup.common.jwt.JwtUtil;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AdminAccessTest {
    private final String secret = UUID.randomUUID().toString();

    @Test void needsValidAdminToken() {
        assertThrows(BizException.class, () -> AdminAccess.require(null, secret));
        assertThrows(BizException.class, () -> AdminAccess.require("Bearer invalid", secret));
        String user = JwtUtil.create(10, "creator", "member", secret, 60000);
        assertThrows(BizException.class, () -> AdminAccess.require("Bearer " + user, secret));
    }

    @Test void operatorComesFromSignedSubject() {
        String admin = JwtUtil.create(11, "admin", "operator", secret, 60000);
        assertEquals(11, AdminAccess.require("Bearer " + admin, secret));
        assertThrows(BizException.class, () -> AdminAccess.require("Bearer " + admin, secret + "x"));
    }
}
