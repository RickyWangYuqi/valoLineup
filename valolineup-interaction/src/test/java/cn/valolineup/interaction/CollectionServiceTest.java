package cn.valolineup.interaction;

import cn.valolineup.common.error.BizException;
import cn.valolineup.interaction.client.LineupClient;
import cn.valolineup.interaction.entity.CollectionEntity;
import cn.valolineup.interaction.entity.CollectionItemEntity;
import cn.valolineup.interaction.mapper.CollectionItemMapper;
import cn.valolineup.interaction.mapper.CollectionMapper;
import cn.valolineup.interaction.service.CollectionService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CollectionServiceTest {

    @Mock
    private CollectionMapper collectionMapper;
    @Mock
    private CollectionItemMapper itemMapper;
    @Mock
    private LineupClient lineupClient;

    private CollectionService service;

    @BeforeEach
    void setUp() {
        service = new CollectionService(collectionMapper, itemMapper, lineupClient);
    }

    private CollectionEntity group(Long id, Long userId) {
        CollectionEntity g = new CollectionEntity();
        g.setId(id);
        g.setUserId(userId);
        g.setName("进攻烟");
        return g;
    }

    @Test
    void collectionBriefRetainsCoverFromLineupBatch() throws Exception {
        ObjectMapper json = new ObjectMapper();
        String key = "lineups/cover.webp";
        var payload = json.createObjectNode().put("id", 91L).put("coverKey", key);
        var brief = json.treeToValue(payload, LineupClient.LineupBrief.class);
        assertEquals(key, json.valueToTree(brief).path("coverKey").asText());
    }

    @Test
    void addItemReturnsNewId() {
        when(collectionMapper.selectById(1L)).thenReturn(group(1L, 7L));
        when(itemMapper.selectCount(any())).thenReturn(0L);
        doAnswer(inv -> {
            ((CollectionItemEntity) inv.getArgument(0)).setId(88L);
            return 1;
        }).when(itemMapper).insert(any(CollectionItemEntity.class));

        Long id = service.addItem(7L, 1L, 91L);

        assertEquals(88L, id);
    }

    @Test
    void addDuplicateItemRejected() {
        when(collectionMapper.selectById(1L)).thenReturn(group(1L, 7L));
        when(itemMapper.selectCount(any())).thenReturn(1L);

        BizException e = assertThrows(BizException.class, () -> service.addItem(7L, 1L, 91L));
        assertEquals(40002, e.getCode());
        verify(itemMapper, never()).insert(any(CollectionItemEntity.class));
    }

    @Test
    void addItemToOthersGroupRejected() {
        when(collectionMapper.selectById(1L)).thenReturn(group(1L, 9L));

        BizException e = assertThrows(BizException.class, () -> service.addItem(7L, 1L, 91L));
        assertEquals(20003, e.getCode());
    }

    @Test
    void concurrentDuplicateInsertRejected() {
        when(collectionMapper.selectById(1L)).thenReturn(group(1L, 7L));
        when(itemMapper.selectCount(any())).thenReturn(0L);
        when(itemMapper.insert(any(CollectionItemEntity.class))).thenThrow(new DuplicateKeyException("uk_collection_lineup"));

        BizException e = assertThrows(BizException.class, () -> service.addItem(7L, 1L, 91L));
        assertEquals(40002, e.getCode());
    }

    @Test
    void removeItemUsesHardDelete() {
        CollectionItemEntity item = new CollectionItemEntity();
        item.setId(5L);
        item.setCollectionId(1L);
        item.setLineupId(91L);
        when(itemMapper.selectById(5L)).thenReturn(item);
        when(collectionMapper.selectById(1L)).thenReturn(group(1L, 7L));

        service.removeItem(7L, 5L);

        verify(itemMapper).hardDelete(5L);
    }

    @Test
    void removeMissingItemIsNoop() {
        when(itemMapper.selectById(5L)).thenReturn(null);

        service.removeItem(7L, 5L);

        verify(itemMapper, never()).hardDelete(any());
    }

    @Test
    void containsReturnsTrueWhenCollected() {
        when(collectionMapper.selectList(any())).thenReturn(List.of(group(1L, 7L)));
        when(itemMapper.selectCount(any())).thenReturn(1L);

        assertTrue(service.contains(7L, 91L));
    }

    @Test
    void containsReturnsFalseWithoutGroups() {
        when(collectionMapper.selectList(any())).thenReturn(List.of());

        assertFalse(service.contains(7L, 91L));
    }
}
