package cn.valolineup.interaction.service;

import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.interaction.client.LineupClient;
import cn.valolineup.interaction.entity.CollectionEntity;
import cn.valolineup.interaction.entity.CollectionItemEntity;
import cn.valolineup.interaction.mapper.CollectionItemMapper;
import cn.valolineup.interaction.mapper.CollectionMapper;
import cn.valolineup.interaction.vo.GroupVO;
import cn.valolineup.interaction.vo.ItemVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CollectionService {

    private final CollectionMapper collectionMapper;
    private final CollectionItemMapper itemMapper;
    private final LineupClient lineupClient;

    public CollectionService(CollectionMapper collectionMapper, CollectionItemMapper itemMapper, LineupClient lineupClient) {
        this.collectionMapper = collectionMapper;
        this.itemMapper = itemMapper;
        this.lineupClient = lineupClient;
    }

    public Map<String, Object> groups(Long userId) {
        List<CollectionEntity> list = collectionMapper.selectList(new LambdaQueryWrapper<CollectionEntity>()
                .eq(CollectionEntity::getUserId, userId)
                .orderByAsc(CollectionEntity::getSort)
                .orderByAsc(CollectionEntity::getId));
        List<GroupVO> groups = new ArrayList<>();
        long total = 0;
        for (CollectionEntity c : list) {
            Long count = itemMapper.selectCount(new LambdaQueryWrapper<CollectionItemEntity>()
                    .eq(CollectionItemEntity::getCollectionId, c.getId()));
            total += count == null ? 0 : count;
            groups.add(new GroupVO(c.getId(), c.getName(), count == null ? 0 : count));
        }
        Map<String, Object> data = new HashMap<>();
        data.put("groups", groups);
        data.put("total", total);
        return data;
    }

    @Transactional
    public GroupVO createGroup(Long userId, String name) {
        if (name == null || name.isBlank()) {
            throw new BizException(ErrorCode.PARAM_INVALID, "请填写分组名");
        }
        Long exists = collectionMapper.selectCount(new LambdaQueryWrapper<CollectionEntity>()
                .eq(CollectionEntity::getUserId, userId)
                .eq(CollectionEntity::getName, name.trim()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "分组已存在");
        }
        CollectionEntity c = new CollectionEntity();
        c.setUserId(userId);
        c.setName(name.trim());
        c.setIsPublic(0);
        c.setSort((int) (System.currentTimeMillis() % 1000));
        collectionMapper.insert(c);
        return new GroupVO(c.getId(), c.getName(), 0L);
    }

    public List<ItemVO> items(Long userId, Long groupId) {
        List<CollectionEntity> owned = collectionMapper.selectList(new LambdaQueryWrapper<CollectionEntity>()
                .eq(CollectionEntity::getUserId, userId));
        if (owned.isEmpty()) {
            return new ArrayList<>();
        }
        Map<Long, Long> ownedIds = owned.stream().collect(Collectors.toMap(CollectionEntity::getId, CollectionEntity::getId));
        LambdaQueryWrapper<CollectionItemEntity> wrapper = new LambdaQueryWrapper<CollectionItemEntity>()
                .orderByDesc(CollectionItemEntity::getId);
        if (groupId != null) {
            if (!ownedIds.containsKey(groupId)) {
                throw new BizException(ErrorCode.FORBIDDEN);
            }
            wrapper.eq(CollectionItemEntity::getCollectionId, groupId);
        } else {
            wrapper.in(CollectionItemEntity::getCollectionId, ownedIds.keySet());
        }
        List<CollectionItemEntity> rows = itemMapper.selectList(wrapper);
        if (rows.isEmpty()) {
            return new ArrayList<>();
        }
        String ids = rows.stream().map(r -> String.valueOf(r.getLineupId())).distinct()
                .collect(Collectors.joining(","));
        Map<Long, LineupClient.LineupBrief> briefs = new HashMap<>();
        try {
            List<LineupClient.LineupBrief> list = lineupClient.batch(ids).getData();
            if (list != null) {
                list.forEach(b -> briefs.put(b.getId(), b));
            }
        } catch (Exception ignore) {
            // 点位服务不可用时仍返回收藏记录，前端降级展示
        }
        List<ItemVO> result = new ArrayList<>();
        for (CollectionItemEntity r : rows) {
            ItemVO vo = new ItemVO();
            vo.setId(r.getId());
            vo.setGroupId(r.getCollectionId());
            vo.setLineupId(r.getLineupId());
            vo.setLineup(briefs.get(r.getLineupId()));
            result.add(vo);
        }
        return result;
    }

    @Transactional
    public Long addItem(Long userId, Long groupId, Long lineupId) {
        CollectionEntity group = collectionMapper.selectById(groupId);
        if (group == null || !group.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN, "分组不存在");
        }
        Long exists = itemMapper.selectCount(new LambdaQueryWrapper<CollectionItemEntity>()
                .eq(CollectionItemEntity::getCollectionId, groupId)
                .eq(CollectionItemEntity::getLineupId, lineupId));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.DUPLICATE_SUBMISSION, "该点位已在此分组中");
        }
        CollectionItemEntity item = new CollectionItemEntity();
        item.setCollectionId(groupId);
        item.setLineupId(lineupId);
        try {
            itemMapper.insert(item);
        } catch (org.springframework.dao.DuplicateKeyException e) {
            throw new BizException(ErrorCode.DUPLICATE_SUBMISSION, "该点位已在此分组中");
        }
        // 收藏数回写：点位服务不可用不影响收藏本身，排序会暂时失真
        try {
            lineupClient.bumpCollect(lineupId, 1);
        } catch (Exception ignore) {
            // 尽力而为，失败由下次收藏/取消收藏修正
        }
        return item.getId();
    }

    @Transactional
    public void removeItem(Long userId, Long itemId) {
        CollectionItemEntity item = itemMapper.selectById(itemId);
        if (item == null) {
            return;
        }
        CollectionEntity group = collectionMapper.selectById(item.getCollectionId());
        if (group == null || !group.getUserId().equals(userId)) {
            throw new BizException(ErrorCode.FORBIDDEN);
        }
        itemMapper.hardDelete(itemId);
        try {
            lineupClient.bumpCollect(item.getLineupId(), -1);
        } catch (Exception ignore) {
            // 同上，尽力而为
        }
    }

    public boolean contains(Long userId, Long lineupId) {
        List<CollectionEntity> owned = collectionMapper.selectList(new LambdaQueryWrapper<CollectionEntity>()
                .eq(CollectionEntity::getUserId, userId));
        if (owned.isEmpty()) {
            return false;
        }
        List<Long> ids = owned.stream().map(CollectionEntity::getId).collect(Collectors.toList());
        Long count = itemMapper.selectCount(new LambdaQueryWrapper<CollectionItemEntity>()
                .in(CollectionItemEntity::getCollectionId, ids)
                .eq(CollectionItemEntity::getLineupId, lineupId));
        return count != null && count > 0;
    }

    public Map<String, Object> firstItem(Long userId, Long lineupId) {
        List<CollectionEntity> owned = collectionMapper.selectList(new LambdaQueryWrapper<CollectionEntity>()
                .eq(CollectionEntity::getUserId, userId));
        if (owned.isEmpty()) {
            return null;
        }
        List<Long> ids = owned.stream().map(CollectionEntity::getId).collect(Collectors.toList());
        CollectionItemEntity item = itemMapper.selectOne(new LambdaQueryWrapper<CollectionItemEntity>()
                .in(CollectionItemEntity::getCollectionId, ids)
                .eq(CollectionItemEntity::getLineupId, lineupId)
                .last("limit 1"));
        if (item == null) {
            return null;
        }
        Map<String, Object> data = new HashMap<>();
        data.put("itemId", item.getId());
        data.put("groupId", item.getCollectionId());
        return data;
    }
}
