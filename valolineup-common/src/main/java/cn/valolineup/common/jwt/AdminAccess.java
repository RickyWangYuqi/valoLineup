package cn.valolineup.common.jwt;

import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import io.jsonwebtoken.Claims;

/** 对运营写入再次验签，禁止仅凭客户端传来的角色或用户编号操作。 */
public final class AdminAccess {
    private AdminAccess() {}

    public static long require(String authorization, String secret) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        try {
            Claims claims = JwtUtil.parse(authorization.substring(7), secret);
            if ("refresh".equals(claims.get("typ")) || !"admin".equals(claims.get("role"))) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
            return Long.parseLong(claims.getSubject());
        } catch (BizException e) {
            throw e;
        } catch (RuntimeException e) {
            throw new BizException(ErrorCode.TOKEN_EXPIRED);
        }
    }
}
