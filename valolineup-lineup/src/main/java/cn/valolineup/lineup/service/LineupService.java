package cn.valolineup.lineup.service;

import cn.valolineup.common.api.PageResult;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.lineup.client.CatalogClient;
import cn.valolineup.lineup.entity.LineupEntity;
import cn.valolineup.lineup.entity.LineupImageEntity;
import cn.valolineup.lineup.mapper.LineupImageMapper;
import cn.valolineup.lineup.mapper.LineupMapper;
import cn.valolineup.lineup.vo.ImageVO;
import cn.valolineup.lineup.vo.LineupDetailVO;
import cn.valolineup.lineup.vo.LineupListVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import net.sourceforge.pinyin4j.PinyinHelper;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class LineupService {

    private final LineupMapper lineupMapper;
    private final LineupImageMapper imageMapper;
    private final CatalogClient catalogClient;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final cn.valolineup.lineup.config.TunableConfig tunable;
    private final CatalogLookupService catalogLookup;

    private static final String DETAIL_CACHE = "lineup:detail:";

    private volatile long dictLoadedAt = 0L;
    private Map<Long, CatalogClient.MapDto> maps = new HashMap<>();
    private Map<Long, CatalogClient.AgentDto> agents = new HashMap<>();
    private Map<Long, CatalogClient.AbilityDto> abilities = new HashMap<>();

    /** id -> 标题+区域的拼音首字母，随字典缓存一起刷新 */
    private Map<Long, String> pinyinIndex = new HashMap<>();

    public LineupService(LineupMapper lineupMapper, LineupImageMapper imageMapper,
                         CatalogClient catalogClient, StringRedisTemplate redis, ObjectMapper objectMapper,
                         cn.valolineup.lineup.config.TunableConfig tunable, CatalogLookupService catalogLookup) {
        this.lineupMapper = lineupMapper;
        this.imageMapper = imageMapper;
        this.catalogClient = catalogClient;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.tunable = tunable;
        this.catalogLookup = catalogLookup;
    }

    /** 字典变化很少，缓存 60 秒，避免每次都远程调用 */
    private synchronized void ensureDict() {
        if (System.currentTimeMillis() - dictLoadedAt < 60_000L && !maps.isEmpty()) {
            return;
        }
        CatalogLookupService.Dict dict = catalogLookup.load();
        maps = dict.maps().stream()
                .collect(Collectors.toMap(CatalogClient.MapDto::getId, m -> m));
        agents = dict.agents().stream()
                .collect(Collectors.toMap(CatalogClient.AgentDto::getId, a -> a));
        abilities = dict.abilities().stream()
                .collect(Collectors.toMap(CatalogClient.AbilityDto::getId, a -> a));
        pinyinIndex = new HashMap<>();
        dictLoadedAt = System.currentTimeMillis();
    }

    private String initials(String text) {
        if (text == null || text.isBlank()) {
            return "";
        }
        StringBuilder sb = new StringBuilder();
        for (char c : text.toCharArray()) {
            if (c < 128) {
                if (Character.isLetterOrDigit(c)) {
                    sb.append(Character.toLowerCase(c));
                }
                continue;
            }
            String[] arr = PinyinHelper.toHanyuPinyinStringArray(c);
            if (arr != null && arr.length > 0 && !arr[0].isEmpty()) {
                sb.append(Character.toLowerCase(arr[0].charAt(0)));
            }
        }
        return sb.toString();
    }

    private void refreshPinyinIndex() {
        if (!pinyinIndex.isEmpty()) {
            return;
        }
        Map<Long, String> index = new HashMap<>();
        for (LineupEntity e : lineupMapper.selectList(new LambdaQueryWrapper<LineupEntity>()
                .select(LineupEntity::getId, LineupEntity::getTitle, LineupEntity::getArea))) {
            index.put(e.getId(), initials((e.getTitle() == null ? "" : e.getTitle())
                    + (e.getArea() == null ? "" : e.getArea())));
        }
        pinyinIndex = index;
    }

    /** 点位标题/区域变动后必须让拼音索引失效，否则新点位搜不到 */
    private void invalidatePinyinIndex() {
        pinyinIndex = new HashMap<>();
    }

    /** 收藏数回写：互动服务收藏/取消收藏后调用，供 sort=hot 排序与详情页展示 */
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> bumpCollections(Long id, int delta) {
        int rows = lineupMapper.update(null,
                new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<LineupEntity>()
                        .eq(LineupEntity::getId, id)
                        .setSql("collections = GREATEST(collections + (" + delta + "), 0)"));
        evictDetail(id);
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("updated", rows);
        return data;
    }

    /** 记录热词，按次数倒序取前 N */
    private void recordKeyword(String keyword) {
        try {
            redis.opsForZSet().incrementScore("lineup:hot", keyword.trim(), 1);
        } catch (Exception ignore) {
            // 热词统计失败不影响检索
        }
    }

    public List<Map<String, Object>> hotKeywords(int limit) {
        int n = Math.min(Math.max(limit, 1), 20);
        List<Map<String, Object>> rows = new java.util.ArrayList<>();
        try {
            java.util.Set<org.springframework.data.redis.core.ZSetOperations.TypedTuple<String>> set =
                    redis.opsForZSet().reverseRangeWithScores("lineup:hot", 0, n - 1);
            if (set != null) {
                for (org.springframework.data.redis.core.ZSetOperations.TypedTuple<String> t : set) {
                    Map<String, Object> m = new HashMap<>();
                    m.put("keyword", t.getValue());
                    m.put("count", t.getScore() == null ? 0 : t.getScore().intValue());
                    rows.add(m);
                }
            }
        } catch (Exception ignore) {
            // Redis 不可用时退化为空列表
        }
        return rows;
    }

    public PageResult<LineupListVO> query(Long mapId, Integer side, Long agentId, Long abilityId,
                                          String keyword, String sort, int page, int size, boolean recordSearch) {
        ensureDict();
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 1);

        List<Long> matchedIds = new java.util.ArrayList<>();
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            if (recordSearch) recordKeyword(kw);
            refreshPinyinIndex();
            String lower = kw.toLowerCase();

            for (Map.Entry<Long, String> e : pinyinIndex.entrySet()) {
                if (e.getValue().contains(lower)) {
                    matchedIds.add(e.getKey());
                }
            }
            for (CatalogClient.AgentDto a : agents.values()) {
                if ((a.getNameCn() != null && a.getNameCn().contains(kw))
                        || (a.getCode() != null && a.getCode().equalsIgnoreCase(kw))) {
                    lineupMapper.selectList(new LambdaQueryWrapper<LineupEntity>()
                                    .eq(LineupEntity::getAgentId, a.getId()).select(LineupEntity::getId))
                            .forEach(x -> matchedIds.add(x.getId()));
                }
            }
            for (CatalogClient.MapDto m : maps.values()) {
                if ((m.getNameCn() != null && m.getNameCn().contains(kw))
                        || (m.getCode() != null && m.getCode().equalsIgnoreCase(kw))) {
                    lineupMapper.selectList(new LambdaQueryWrapper<LineupEntity>()
                                    .eq(LineupEntity::getMapId, m.getId()).select(LineupEntity::getId))
                            .forEach(x -> matchedIds.add(x.getId()));
                }
            }
        }

        LambdaQueryWrapper<LineupEntity> wrapper = new LambdaQueryWrapper<LineupEntity>()
                .eq(LineupEntity::getStatus, 1)
                .eq(mapId != null, LineupEntity::getMapId, mapId)
                .eq(side != null, LineupEntity::getSide, side)
                .eq(agentId != null, LineupEntity::getAgentId, agentId)
                .eq(abilityId != null, LineupEntity::getAbilityId, abilityId);

        if (keyword != null && !keyword.isBlank()) {
            List<Long> ids = matchedIds.stream().distinct().collect(Collectors.toList());
            wrapper.and(w -> {
                w.like(LineupEntity::getTitle, keyword).or().like(LineupEntity::getArea, keyword);
                if (!ids.isEmpty()) {
                    w.or().in(LineupEntity::getId, ids);
                }
            });
        }

        String order = sort == null ? "" : sort;
        if ("recent".equals(order) || "verified".equals(order)) {
            wrapper.orderByDesc(LineupEntity::getVerifiedAt).orderByDesc(LineupEntity::getId);
        } else if ("new".equals(order)) {
            wrapper.orderByDesc(LineupEntity::getId);
        } else {
            wrapper.orderByDesc(LineupEntity::getCollections).orderByDesc(LineupEntity::getId);
        }

        Page<LineupEntity> result = lineupMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<LineupListVO> rows = result.getRecords().stream().map(this::toListVO).collect(Collectors.toList());
        fillCovers(rows);
        return new PageResult<>(rows, result.getTotal(), safePage, safeSize);
    }

    /** 首页统计：总数 / 待复核 / 英雄数 / 地图数 */
    public Map<String, Object> stats() {
        ensureDict();
        long total = lineupMapper.selectCount(new LambdaQueryWrapper<LineupEntity>()
                .eq(LineupEntity::getStatus, 1));
        long stale = 0;
        for (LineupEntity e : lineupMapper.selectList(new LambdaQueryWrapper<LineupEntity>()
                .eq(LineupEntity::getStatus, 1)
                .select(LineupEntity::getId, LineupEntity::getVerifiedAt))) {
            if (isStale(e.getVerifiedAt())) {
                stale++;
            }
        }
        Map<String, Object> data = new HashMap<>();
        data.put("total", total);
        data.put("stale", stale);
        data.put("agents", agents.size());
        data.put("maps", maps.size());
        return data;
    }

    /** 版本复核候选：按地图 / 英雄圈定，最多 800 条（导入后点位 598 条，一次可全量圈定） */
    public List<Map<String, Object>> recheckCandidates(List<Long> mapIds, List<Long> agentIds) {
        ensureDict();
        LambdaQueryWrapper<LineupEntity> wrapper = new LambdaQueryWrapper<LineupEntity>()
                .orderByDesc(LineupEntity::getId)
                .last("LIMIT 800");
        if (mapIds != null && !mapIds.isEmpty()) {
            wrapper.in(LineupEntity::getMapId, mapIds);
        }
        if (agentIds != null && !agentIds.isEmpty()) {
            wrapper.in(LineupEntity::getAgentId, agentIds);
        }
        List<LineupEntity> list = lineupMapper.selectList(wrapper);
        List<Long> ids = list.stream().map(LineupEntity::getId).collect(Collectors.toList());
        Map<Long, String> covers = new HashMap<>();
        if (!ids.isEmpty()) {
            imageMapper.selectList(new LambdaQueryWrapper<LineupImageEntity>()
                            .in(LineupImageEntity::getLineupId, ids)
                            .orderByAsc(LineupImageEntity::getSort))
                    .forEach(img -> covers.putIfAbsent(img.getLineupId(), img.getObjectKey()));
        }
        return list.stream().map(e -> {
            LineupListVO vo = toListVO(e);
            Map<String, Object> m = new HashMap<>();
            m.put("id", vo.getId());
            m.put("title", vo.getTitle());
            m.put("mapId", vo.getMapId());
            m.put("mapName", vo.getMapName());
            m.put("agentId", vo.getAgentId());
            m.put("agentName", vo.getAgentName());
            m.put("abilityName", vo.getAbilityName());
            m.put("side", vo.getSide());
            m.put("area", vo.getArea());
            m.put("gameVersion", vo.getGameVersion());
            m.put("verifiedAt", vo.getVerifiedAt());
            m.put("status", vo.getStatus());
            m.put("stale", vo.isStale());
            m.put("coverKey", covers.get(vo.getId()));
            return m;
        }).collect(Collectors.toList());
    }

    /** 应用复核结果：有效→更新版本与校验时间并保持上架；失效→下架 */
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> recheckApply(String version, List<Long> validIds, List<Long> invalidIds) {
        String today = LocalDate.now().toString();
        int valid = 0;
        int invalid = 0;
        if (validIds != null && !validIds.isEmpty()) {
            valid = lineupMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<LineupEntity>()
                    .in(LineupEntity::getId, validIds)
                    .set(LineupEntity::getGameVersion, version)
                    .set(LineupEntity::getVerifiedAt, today)
                    .set(LineupEntity::getStatus, 1));
        }
        if (invalidIds != null && !invalidIds.isEmpty()) {
            invalid = lineupMapper.update(null, new com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<LineupEntity>()
                    .in(LineupEntity::getId, invalidIds)
                    .set(LineupEntity::getVerifiedAt, today)
                    .set(LineupEntity::getStatus, 0));
        }
        if (validIds != null) {
            validIds.forEach(this::evictDetail);
        }
        if (invalidIds != null) {
            invalidIds.forEach(this::evictDetail);
        }
        dictLoadedAt = 0L;
        invalidatePinyinIndex();
        Map<String, Object> data = new HashMap<>();
        data.put("valid", valid);
        data.put("invalid", invalid);
        data.put("version", version);
        return data;
    }

    /** 运营列表：含未上架点位，可按状态与关键字过滤 */
    public PageResult<LineupListVO> adminQuery(Long mapId, Integer status, String keyword, int page, int size) {
        ensureDict();
        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 1);
        LambdaQueryWrapper<LineupEntity> wrapper = new LambdaQueryWrapper<LineupEntity>()
                .eq(status != null, LineupEntity::getStatus, status)
                .eq(mapId != null, LineupEntity::getMapId, mapId)
                .and(keyword != null && !keyword.isBlank(),
                        w -> w.like(LineupEntity::getTitle, keyword).or().like(LineupEntity::getArea, keyword))
                .orderByDesc(LineupEntity::getId);
        Page<LineupEntity> result = lineupMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<LineupListVO> rows = result.getRecords().stream().map(this::toListVO).collect(Collectors.toList());
        fillCovers(rows);
        return new PageResult<>(rows, result.getTotal(), safePage, safeSize);
    }

    /** 运营详情：不做上架状态校验，便于编辑已下架点位 */
    public LineupDetailVO adminDetail(Long id) {
        ensureDict();
        LineupEntity entity = lineupMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.LINEUP_NOT_FOUND);
        }
        LineupDetailVO vo = new LineupDetailVO();
        copy(entity, vo);
        vo.setImages(imagesOf(id));
        vo.setTip("");
        return vo;
    }

    /** 运营修改：字段可选，images 传入时整体替换（保持顺序） */
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> adminUpdate(Long id, Map<String, Object> body) {
        LineupEntity entity = lineupMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.LINEUP_NOT_FOUND);
        }
        Long oldMapId = entity.getMapId();
        Long oldAgentId = entity.getAgentId();

        if (body.containsKey("title") && !String.valueOf(body.get("title")).isBlank()) {
            entity.setTitle(String.valueOf(body.get("title")).trim());
        }
        if (body.containsKey("area")) {
            entity.setArea(String.valueOf(body.get("area")));
        }
        if (body.containsKey("side")) {
            entity.setSide(Integer.valueOf(String.valueOf(body.get("side"))));
        }
        if (body.containsKey("mapId")) {
            entity.setMapId(Long.valueOf(String.valueOf(body.get("mapId"))));
        }
        if (body.containsKey("agentId")) {
            entity.setAgentId(Long.valueOf(String.valueOf(body.get("agentId"))));
        }
        if (body.containsKey("abilityId")) {
            entity.setAbilityId(Long.valueOf(String.valueOf(body.get("abilityId"))));
        }
        if (body.containsKey("gameVersion")) {
            entity.setGameVersion(String.valueOf(body.get("gameVersion")));
        }
        if (body.containsKey("author")) {
            entity.setAuthor(String.valueOf(body.get("author")));
        }
        if (body.containsKey("difficulty")) {
            entity.setDifficulty(Integer.valueOf(String.valueOf(body.get("difficulty"))));
        }
        if (body.containsKey("status")) {
            entity.setStatus(Integer.valueOf(String.valueOf(body.get("status"))));
        }
        entity.setVerifiedAt(LocalDate.now().toString());
        lineupMapper.updateById(entity);
        evictDetail(id);
        invalidatePinyinIndex();

        Object images = body.get("images");
        if (images instanceof List) {
            imageMapper.delete(new LambdaQueryWrapper<LineupImageEntity>()
                    .eq(LineupImageEntity::getLineupId, id));
            int sort = 0;
            for (Object o : (List<?>) images) {
                if (!(o instanceof Map)) {
                    continue;
                }
                Map<?, ?> img = (Map<?, ?>) o;
                LineupImageEntity image = new LineupImageEntity();
                image.setLineupId(id);
                image.setImgType(img.get("imgType") == null ? "shot" : String.valueOf(img.get("imgType")));
                image.setObjectKey(String.valueOf(img.get("objectKey")));
                image.setSort(sort++);
                imageMapper.insert(image);
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("oldMapId", oldMapId);
        data.put("oldAgentId", oldAgentId);
        data.put("mapId", entity.getMapId());
        data.put("agentId", entity.getAgentId());
        return data;
    }

    private List<ImageVO> imagesOf(Long id) {
        return imageMapper.selectList(new LambdaQueryWrapper<LineupImageEntity>()
                        .eq(LineupImageEntity::getLineupId, id)
                        .orderByAsc(LineupImageEntity::getSort))
                .stream()
                .map(i -> new ImageVO(i.getImgType(), i.getObjectKey(), i.getSort()))
                .collect(Collectors.toList());
    }

    /** 流控触发时的统一处理：抛出业务异常，由全局异常处理返回 10003 */
    public LineupDetailVO detailBlocked(Long id, com.alibaba.csp.sentinel.slots.block.BlockException ex) {
        throw new cn.valolineup.common.error.BizException(
                cn.valolineup.common.error.ErrorCode.TOO_MANY_REQUESTS, "点位详情请求过于频繁，请稍后再试");
    }

    @com.alibaba.csp.sentinel.annotation.SentinelResource(value = "lineupDetail", blockHandler = "detailBlocked")
    public LineupDetailVO detail(Long id) {
        String cacheKey = DETAIL_CACHE + id;
        try {
            String cached = redis.opsForValue().get(cacheKey);
            if (cached != null) {
                return objectMapper.readValue(cached, LineupDetailVO.class);
            }
        } catch (Exception ignore) {
            // 缓存不可用时走数据库
        }
        ensureDict();
        LineupEntity entity = lineupMapper.selectById(id);
        if (entity == null) {
            throw new BizException(ErrorCode.LINEUP_NOT_FOUND);
        }
        if (entity.getStatus() != null && entity.getStatus() == 0) {
            throw new BizException(ErrorCode.LINEUP_OFFLINE);
        }
        LineupDetailVO vo = new LineupDetailVO();
        copy(entity, vo);
        List<LineupImageEntity> images = imageMapper.selectList(new LambdaQueryWrapper<LineupImageEntity>()
                .eq(LineupImageEntity::getLineupId, id)
                .orderByAsc(LineupImageEntity::getSort));
        vo.setImages(images.stream()
                .map(i -> new ImageVO(i.getImgType(), i.getObjectKey(), i.getSort()))
                .collect(Collectors.toList()));
        vo.setTip("版本更新后请以截图为准，超过校验时间的点位会标记待复核。");
        try {
            redis.opsForValue().set(cacheKey, objectMapper.writeValueAsString(vo),
                    java.time.Duration.ofSeconds(Math.max(10, tunable.getDetailCacheSeconds())));
        } catch (Exception ignore) {
            // 序列化失败不影响返回
        }
        return vo;
    }

    private void evictDetail(Long id) {
        try {
            redis.delete(DETAIL_CACHE + id);
        } catch (Exception ignore) {
            // ignore
        }
    }

    public List<LineupListVO> batch(String ids) {
        ensureDict();
        List<Long> idList = java.util.Arrays.stream(ids.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .map(Long::valueOf)
                .collect(Collectors.toList());
        if (idList.isEmpty()) {
            return java.util.Collections.emptyList();
        }
        List<LineupListVO> rows = lineupMapper.selectBatchIds(idList).stream()
                .map(this::toListVO)
                .collect(Collectors.toList());
        fillCovers(rows);
        return rows;
    }

    /**
     * 审核通过后由运营服务调用：把投稿落成正式点位，并同步图片与计数。
     */
    @org.springframework.transaction.annotation.Transactional
    public Map<String, Object> createFromSubmission(Map<String, Object> body) {
        LineupEntity e = new LineupEntity();
        e.setMapId(Long.valueOf(String.valueOf(body.get("mapId"))));
        e.setAgentId(Long.valueOf(String.valueOf(body.get("agentId"))));
        e.setAbilityId(Long.valueOf(String.valueOf(body.get("abilityId"))));
        e.setSide(Integer.valueOf(String.valueOf(body.get("side"))));
        e.setArea(String.valueOf(body.get("area")));
        e.setTitle(String.valueOf(body.get("title")));
        e.setGameVersion(String.valueOf(body.getOrDefault("gameVersion", "v12.08")));
        e.setStatus(1);
        e.setDifficulty(1);
        e.setCollections(0);
        e.setViews(0);
        e.setAuthor(String.valueOf(body.getOrDefault("author", "匿名")));
        e.setVerifiedAt(java.time.LocalDate.now().toString());
        lineupMapper.insert(e);

        Object images = body.get("images");
        if (images instanceof List) {
            int sort = 0;
            for (Object o : (List<?>) images) {
                if (!(o instanceof Map)) {
                    continue;
                }
                Map<?, ?> img = (Map<?, ?>) o;
                LineupImageEntity image = new LineupImageEntity();
                image.setLineupId(e.getId());
                image.setImgType(img.get("imgType") == null ? "shot" : String.valueOf(img.get("imgType")));
                image.setObjectKey(String.valueOf(img.get("objectKey")));
                image.setSort(sort++);
                imageMapper.insert(image);
            }
        }

        Map<String, Object> data = new HashMap<>();
        data.put("id", e.getId());
        invalidatePinyinIndex();
        return data;
    }

    private LineupListVO toListVO(LineupEntity e) {
        LineupListVO vo = new LineupListVO();
        copy(e, vo);
        return vo;
    }

    private void copy(LineupEntity e, LineupListVO vo) {
        vo.setId(e.getId());
        vo.setMapId(e.getMapId());
        vo.setAgentId(e.getAgentId());
        vo.setAbilityId(e.getAbilityId());
        vo.setSide(e.getSide());
        vo.setArea(e.getArea());
        vo.setTitle(e.getTitle());
        vo.setGameVersion(e.getGameVersion());
        vo.setVerifiedAt(e.getVerifiedAt());
        vo.setAuthor(e.getAuthor());
        vo.setDifficulty(e.getDifficulty());
        vo.setCollections(e.getCollections());
        vo.setViews(e.getViews());
        vo.setStatus(e.getStatus());

        CatalogClient.MapDto map = maps.get(e.getMapId());
        if (map != null) {
            vo.setMapName(map.getNameCn());
            vo.setMapCode(map.getCode());
        }
        CatalogClient.AgentDto agent = agents.get(e.getAgentId());
        if (agent != null) {
            vo.setAgentName(agent.getNameCn());
        }
        CatalogClient.AbilityDto ability = abilities.get(e.getAbilityId());
        if (ability != null) {
            vo.setAbilityName(ability.getNameCn());
            vo.setAbilityKey(ability.getKeyBind());
        }
        vo.setStale(isStale(e.getVerifiedAt()));
    }

    /** 列表只取每个点位排序第一张图作为封面，避免 N+1 */
    private void fillCovers(List<LineupListVO> rows) {
        if (rows.isEmpty()) {
            return;
        }
        List<Long> ids = rows.stream().map(LineupListVO::getId).collect(Collectors.toList());
        List<LineupImageEntity> images = imageMapper.selectList(new LambdaQueryWrapper<LineupImageEntity>()
                .in(LineupImageEntity::getLineupId, ids)
                .orderByAsc(LineupImageEntity::getSort));
        Map<Long, String> covers = new HashMap<>();
        for (LineupImageEntity img : images) {
            covers.putIfAbsent(img.getLineupId(), img.getObjectKey());
        }
        rows.forEach(r -> r.setCoverKey(covers.get(r.getId())));
    }

    private boolean isStale(String verifiedAt) {
        if (verifiedAt == null || verifiedAt.isBlank()) {
            return false;
        }
        try {
            LocalDate d = LocalDate.parse(verifiedAt.substring(0, 10));
            return ChronoUnit.DAYS.between(d, LocalDate.now()) > 90;
        } catch (Exception e) {
            return false;
        }
    }
}
