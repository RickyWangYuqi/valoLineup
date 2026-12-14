package cn.valolineup.admin.service;

import cn.valolineup.admin.client.CatalogClient;
import cn.valolineup.admin.client.ContentClient;
import cn.valolineup.admin.client.LineupClient;
import cn.valolineup.admin.client.UserClient;
import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * 审核编排。数据归属：
 * - t_submission / t_submission_image 由 C07 内容服务独占读写，本服务通过 Feign 取数与回写；
 * - t_lineup 由 C05 点位服务独占写，通过 /internal/lineups 落库；
 * - 积分由 C03 用户服务独占写，通过 /internal/points/grant 发放。
 * 三步是顺序编排而非分布式事务：任一步失败都不落半成品——点位落库成功才回写投稿状态，
 * 加分失败只记日志（点位已上架，回滚会伤害已发布内容），由对账补发。
 */
@Service
public class ReviewService {

    private static final Logger log = LoggerFactory.getLogger(ReviewService.class);
    private static final int ACCEPT_POINTS = 50;
    private static final int STATUS_PENDING = 0;

    private final ContentClient contentClient;
    private final LineupClient lineupClient;
    private final UserClient userClient;
    private final CatalogClient catalogClient;

    public ReviewService(ContentClient contentClient, LineupClient lineupClient,
                         UserClient userClient, CatalogClient catalogClient) {
        this.contentClient = contentClient;
        this.lineupClient = lineupClient;
        this.userClient = userClient;
        this.catalogClient = catalogClient;
    }

    public PageResult<Map<String, Object>> list(Integer status, int page, int size) {
        ApiResponse<PageResult<Map<String, Object>>> res = contentClient.list(status, page, size);
        if (res.getCode() != 0 || res.getData() == null) {
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "投稿服务暂时不可用，请稍后再试");
        }
        return res.getData();
    }

    public Map<String, Object> detail(Long id) {
        ApiResponse<Map<String, Object>> res = contentClient.detail(id);
        if (res.getCode() != 0 || res.getData() == null) {
            throw new BizException(res.getCode() == 0 ? ErrorCode.PARAM_INVALID.getCode() : res.getCode(),
                    res.getMessage() == null ? "投稿不存在" : res.getMessage());
        }
        return res.getData();
    }

    /**
     * 审核：通过则先落点位（C05）再回写投稿状态（C07）并加分（C03）；驳回只回写原因。
     */
    public void review(Long id, boolean pass, String reason) {
        Map<String, Object> submission = detail(id);
        Integer status = submission.get("status") == null ? null
                : Integer.valueOf(String.valueOf(submission.get("status")));
        if (status == null || status != STATUS_PENDING) {
            throw new BizException(ErrorCode.REVIEW_STATE_INVALID, "该投稿已处理");
        }

        if (!pass) {
            if (reason == null || reason.isBlank()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "请填写驳回原因");
            }
            markReviewed(id, false, reason, null);
            return;
        }

        Map<String, Object> body = new HashMap<>();
        body.put("mapId", submission.get("mapId"));
        body.put("agentId", submission.get("agentId"));
        body.put("abilityId", submission.get("abilityId"));
        body.put("side", submission.get("side"));
        body.put("area", submission.get("area"));
        body.put("title", submission.get("title"));
        body.put("gameVersion", submission.get("gameVersion"));
        body.put("author", submission.get("author"));
        body.put("images", submission.get("images"));

        ApiResponse<Map<String, Object>> created = lineupClient.create(body);
        if (created.getCode() != 0 || created.getData() == null) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "上架失败，请稍后重试");
        }
        Long lineupId = Long.valueOf(String.valueOf(created.getData().get("id")));
        markReviewed(id, true, null, lineupId);

        try {
            catalogClient.lineupCreated(toLong(submission.get("mapId")), toLong(submission.get("agentId")));
        } catch (Exception e) {
            log.warn("refresh lineup count failed: {}", e.getMessage());
        }

        try {
            Map<String, Object> grant = new HashMap<>();
            grant.put("userId", toLong(submission.get("userId")));
            grant.put("points", ACCEPT_POINTS);
            grant.put("source", "投稿被采纳");
            grant.put("refId", "S-" + id);
            userClient.grant(grant);
        } catch (Exception e) {
            // 点位已上架，加分失败不回滚，记日志后由对账补发
            log.error("grant points failed for submission {}: {}", id, e.getMessage());
        }
    }

    private void markReviewed(Long id, boolean pass, String reason, Long lineupId) {
        Map<String, Object> payload = new HashMap<>();
        payload.put("pass", pass);
        payload.put("reason", reason);
        payload.put("lineupId", lineupId);
        ApiResponse<Void> res = contentClient.markReviewed(id, payload);
        if (res.getCode() != 0) {
            throw new BizException(res.getCode(),
                    res.getMessage() == null ? "审核结果回写失败" : res.getMessage());
        }
    }

    private Long toLong(Object o) {
        return o == null ? null : Long.valueOf(String.valueOf(o));
    }
}
