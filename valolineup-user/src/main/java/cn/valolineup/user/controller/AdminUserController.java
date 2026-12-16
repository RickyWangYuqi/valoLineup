package cn.valolineup.user.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.common.jwt.AdminAccess;
import cn.valolineup.user.service.PointsService;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/users")
public class AdminUserController {
    private static final Logger log = LoggerFactory.getLogger(AdminUserController.class);
    private final JdbcTemplate db;
    private final PointsService points;
    private final String secret;

    public AdminUserController(JdbcTemplate db, PointsService points, @Value("${VALO_JWT_SECRET}") String secret) {
        this.db = db;
        this.points = points;
        this.secret = secret;
    }

    public record Member(long id, String nickname, String role, int balance, int version) {}

    private long operator(String auth) {
        long id = AdminAccess.require(auth, secret);
        if (db.queryForObject("SELECT COUNT(*) FROM t_user WHERE id=? AND status=1 AND deleted=0 AND role='admin'",
                Integer.class, id) != 1) throw new BizException(ErrorCode.FORBIDDEN);
        return id;
    }

    private Member find(String field, Object value, boolean lock) {
        String sql = """
                SELECT u.id, u.nickname, u.role, COALESCE(a.balance,0), COALESCE(a.version,0)
                FROM t_user u LEFT JOIN t_points_account a ON a.user_id=u.id AND a.deleted=0
                WHERE u.deleted=0 AND u.status=1 AND
                """ + (field.equals("account") ? "u.username=?" : "u.id=?") + (lock ? " FOR UPDATE" : "");
        List<Member> rows = db.query(sql, (rs, i) -> new Member(rs.getLong(1), rs.getString(2),
                rs.getString(3), rs.getInt(4), rs.getInt(5)), value);
        if (rows.isEmpty()) throw new BizException(ErrorCode.PARAM_INVALID, "未找到启用中的用户，请核对账号或编号");
        return rows.get(0);
    }

    // 账号可能是手机号或邮箱。放在请求体里，避免出现在访问日志和地址栏。
    @PostMapping("/lookup")
    public ApiResponse<Member> lookup(@RequestHeader(value="Authorization", required=false) String auth,
                                       @RequestBody JsonNode body) {
        operator(auth);
        String account = body.path("account").asText("").trim();
        if (!account.isEmpty() && account.length() <= 64) return ApiResponse.ok(find("account", account, false));
        if (!body.path("id").isIntegralNumber() || !body.path("id").canConvertToLong() || body.path("id").asLong() < 1)
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写完整账号或有效的用户编号");
        return ApiResponse.ok(find("id", body.get("id").asLong(), false));
    }

    @PostMapping("/{id}/points")
    @Transactional
    public ApiResponse<Member> credit(@RequestHeader(value="Authorization", required=false) String auth,
                                      @PathVariable long id, @RequestBody JsonNode body) {
        long actor = operator(auth);
        int amount = body.path("amount").asInt();
        if (!body.path("amount").isInt() || amount < 1 || amount > 1000)
            throw new BizException(ErrorCode.PARAM_INVALID, "每次可补 1 到 1000 个积分");
        Member before = find("id", id, true);
        if (!body.path("balance").isInt() || body.get("balance").asInt() != before.balance()
                || !body.path("version").isInt() || body.get("version").asInt() != before.version())
            throw new BizException(ErrorCode.PARAM_INVALID, "积分已变动，请重新查询后确认");
        if (before.balance() > Integer.MAX_VALUE - amount)
            throw new BizException(ErrorCode.PARAM_INVALID, "积分余额将超出范围");
        points.grant(id, amount, "运营补分", "ops-" + actor + "-" + (before.version() + 1));
        int updated = db.update("UPDATE t_points_account SET version=version+1 WHERE user_id=? AND version=? AND deleted=0",
                id, before.version());
        if (updated != 1) throw new BizException(ErrorCode.PARAM_INVALID, "积分已变动，请重新查询后确认");
        Member after = find("id", id, false);
        log.info("ops_credit operator={} user={} amount={} balance={}", actor, id, amount, after.balance());
        return ApiResponse.ok(after);
    }

    @PostMapping("/{id}/promote")
    @Transactional
    public ApiResponse<Member> promote(@RequestHeader(value="Authorization", required=false) String auth,
                                       @PathVariable long id, @RequestBody JsonNode body) {
        long actor = operator(auth);
        if (actor == id || !body.path("confirmId").isIntegralNumber() || !body.get("confirmId").canConvertToLong()
                || body.get("confirmId").asLong() != id)
            throw new BizException(ErrorCode.PARAM_INVALID, "请核对要授权的用户编号");
        int changed = db.update("UPDATE t_user SET role='admin' WHERE id=? AND role='creator' AND status=1 AND deleted=0", id);
        if (changed != 1) throw new BizException(ErrorCode.PARAM_INVALID, "只能授权启用中的普通用户，请重新查询");
        Member after = find("id", id, false);
        log.info("ops_promote operator={} user={} role=admin", actor, id);
        return ApiResponse.ok(after);
    }
}
