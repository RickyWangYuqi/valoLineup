package cn.valolineup.mall.controller;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.common.jwt.AdminAccess;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/goods")
public class AdminGoodsController {
    private static final Logger log = LoggerFactory.getLogger(AdminGoodsController.class);
    private final JdbcTemplate db;
    private final String secret;

    public AdminGoodsController(JdbcTemplate db, @Value("${VALO_JWT_SECRET}") String secret) {
        this.db = db;
        this.secret = secret;
    }

    public record Item(long id, String name, String type, int points, int stock, int version) {}

    @GetMapping
    public ApiResponse<List<Item>> list(@RequestHeader(value="Authorization", required=false) String auth) {
        AdminAccess.require(auth, secret);
        return ApiResponse.ok(db.query("""
                SELECT g.id,g.name,g.type,g.points,s.total,s.version FROM t_goods g
                JOIN t_stock s ON s.goods_id=g.id WHERE g.status=1 AND g.deleted=0 ORDER BY g.id
                """, (rs, i) -> new Item(rs.getLong(1), rs.getString(2), rs.getString(3),
                        rs.getInt(4), rs.getInt(5), rs.getInt(6))));
    }

    @PostMapping("/{id}/restock")
    @Transactional
    public ApiResponse<Void> restock(@RequestHeader(value="Authorization", required=false) String auth,
                                     @PathVariable long id, @RequestBody JsonNode body) {
        long actor = AdminAccess.require(auth, secret);
        int amount = body.path("amount").asInt();
        if (!body.path("amount").isInt() || amount < 1 || amount > 10000)
            throw new BizException(ErrorCode.PARAM_INVALID, "每次可补 1 到 10000 件");
        int stock = body.path("stock").asInt();
        if (!body.path("stock").isInt() || !body.path("version").isInt() || stock > Integer.MAX_VALUE - amount)
            throw new BizException(ErrorCode.PARAM_INVALID, "请重新核对库存和数量");
        int updated = db.update("""
                UPDATE t_stock SET total=total+?, version=version+1
                WHERE goods_id=? AND total=? AND version=?
                AND EXISTS (SELECT 1 FROM t_goods WHERE id=? AND status=1 AND deleted=0)
                """, amount, id, stock, body.get("version").asInt(), id);
        if (updated != 1) throw new BizException(ErrorCode.PARAM_INVALID, "库存或商品状态已变动，请刷新后确认");
        log.info("ops_restock operator={} goods={} amount={} stock={}", actor, id, amount, stock + amount);
        return ApiResponse.ok();
    }
}
