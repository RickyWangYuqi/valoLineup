package cn.valolineup.content.service;

import cn.valolineup.common.api.PageResult;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.content.entity.SubmissionEntity;
import cn.valolineup.content.entity.SubmissionImageEntity;
import cn.valolineup.content.mapper.SubmissionImageMapper;
import cn.valolineup.content.mapper.SubmissionMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SubmissionService {

    private final SubmissionMapper submissionMapper;
    private final SubmissionImageMapper imageMapper;

    public SubmissionService(SubmissionMapper submissionMapper, SubmissionImageMapper imageMapper) {
        this.submissionMapper = submissionMapper;
        this.imageMapper = imageMapper;
    }

    @Transactional
    public Map<String, Object> create(Long userId, String author, Map<String, Object> body) {
        String title = str(body.get("title")).trim();
        if (title.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写标题");
        }
        Object imagesObj = body.get("images");
        int imageCount = imagesObj instanceof List ? ((List<?>) imagesObj).size() : 0;
        if (imageCount < 1 || imageCount > 10) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请上传 1-10 张点位截图");
        }
        SubmissionEntity s = new SubmissionEntity();
        s.setUserId(userId);
        s.setAuthor(author);
        s.setMapId(toLong(body.get("mapId")));
        s.setAgentId(toLong(body.get("agentId")));
        s.setAbilityId(toLong(body.get("abilityId")));
        s.setSide((int) toLong(body.get("side")));
        s.setArea(str(body.get("area")));
        s.setTitle(title);
        s.setGameVersion(str(body.getOrDefault("gameVersion", "v12.08")));
        s.setMapName(str(body.get("mapName")));
        s.setAgentName(str(body.get("agentName")));
        s.setAbilityName(str(body.get("abilityName")));
        s.setStatus(0);
        submissionMapper.insert(s);

        int sort = 0;
        for (Object o : (List<?>) imagesObj) {
            if (!(o instanceof Map)) {
                continue;
            }
            Map<?, ?> img = (Map<?, ?>) o;
            SubmissionImageEntity image = new SubmissionImageEntity();
            image.setSubmissionId(s.getId());
            image.setImgType(str(img.containsKey("imgType") ? img.get("imgType") : "shot"));
            image.setObjectKey(str(img.get("objectKey")));
            image.setSort(sort++);
            imageMapper.insert(image);
        }
        Map<String, Object> data = new HashMap<>();
        data.put("submissionId", s.getId());
        data.put("status", "pending");
        return data;
    }

    public PageResult<Map<String, Object>> mine(Long userId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 1);
        Page<SubmissionEntity> result = submissionMapper.selectPage(new Page<>(safePage, safeSize),
                new LambdaQueryWrapper<SubmissionEntity>()
                        .eq(SubmissionEntity::getUserId, userId)
                        .orderByDesc(SubmissionEntity::getId));
        List<Map<String, Object>> rows = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return new PageResult<>(rows, result.getTotal(), safePage, safeSize);
    }

    public Map<String, Object> detail(Long userId, Long id) {
        SubmissionEntity s = submissionMapper.selectById(id);
        if (s == null || !s.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投稿不存在");
        }
        Map<String, Object> vo = toVO(s);
        vo.put("images", imagesOf(id));
        return vo;
    }

    /**
     * 运营视角的投稿列表。t_submission 由内容服务独占读写，
     * 运营服务通过 /internal/submissions 取数，不再直连本表。
     */
    public PageResult<Map<String, Object>> adminList(Integer status, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 1);
        Page<SubmissionEntity> result = submissionMapper.selectPage(new Page<>(safePage, safeSize),
                new LambdaQueryWrapper<SubmissionEntity>()
                        .eq(status != null, SubmissionEntity::getStatus, status)
                        .orderByDesc(SubmissionEntity::getId));
        List<Map<String, Object>> rows = result.getRecords().stream()
                .map(this::toVO)
                .collect(Collectors.toList());
        return new PageResult<>(rows, result.getTotal(), safePage, safeSize);
    }

    /** 运营视角的投稿详情（含截图），不做“只能查自己”的限制 */
    public Map<String, Object> adminDetail(Long id) {
        SubmissionEntity s = submissionMapper.selectById(id);
        if (s == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投稿不存在");
        }
        Map<String, Object> vo = toVO(s);
        vo.put("images", imagesOf(id));
        return vo;
    }

    /**
     * 审核结果回写（由运营服务在点位落库成功后调用）。
     * 状态机在这里收口：只有 pending(0) 能被处理，通过时记录生成的点位 ID。
     */
    @Transactional
    public void markReviewed(Long id, boolean pass, String reason, Long lineupId) {
        SubmissionEntity s = submissionMapper.selectById(id);
        if (s == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "投稿不存在");
        }
        if (s.getStatus() == null || s.getStatus() != 0) {
            throw new BizException(ErrorCode.REVIEW_STATE_INVALID, "该投稿已处理");
        }
        if (!pass) {
            if (reason == null || reason.isBlank()) {
                throw new BizException(ErrorCode.PARAM_INVALID, "请填写驳回原因");
            }
            s.setStatus(2);
            s.setRejectReason(reason.trim());
        } else {
            if (lineupId == null) {
                throw new BizException(ErrorCode.PARAM_INVALID, "缺少生成的点位 ID");
            }
            s.setStatus(1);
            s.setLineupId(lineupId);
        }
        submissionMapper.updateById(s);
    }

    public List<Map<String, Object>> imagesOf(Long submissionId) {
        return imageMapper.selectList(new LambdaQueryWrapper<SubmissionImageEntity>()
                        .eq(SubmissionImageEntity::getSubmissionId, submissionId)
                        .orderByAsc(SubmissionImageEntity::getSort))
                .stream().map(i -> {
                    Map<String, Object> m = new HashMap<>();
                    m.put("imgType", i.getImgType());
                    m.put("objectKey", i.getObjectKey());
                    return m;
                }).collect(Collectors.toList());
    }

    private Map<String, Object> toVO(SubmissionEntity s) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", s.getId());
        m.put("title", s.getTitle());
        m.put("userId", s.getUserId());
        m.put("mapId", s.getMapId());
        m.put("agentId", s.getAgentId());
        m.put("abilityId", s.getAbilityId());
        m.put("side", s.getSide());
        m.put("area", s.getArea());
        m.put("gameVersion", s.getGameVersion());
        m.put("status", s.getStatus());
        m.put("reason", s.getRejectReason() == null ? "" : s.getRejectReason());
        m.put("author", s.getAuthor());
        m.put("lineupId", s.getLineupId());
        m.put("createdAt", s.getCreateTime() == null ? "" : s.getCreateTime().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        m.put("mapName", s.getMapName());
        m.put("agentName", s.getAgentName());
        m.put("abilityName", s.getAbilityName());
        return m;
    }

    private long toLong(Object o) {
        return Long.parseLong(String.valueOf(o));
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
