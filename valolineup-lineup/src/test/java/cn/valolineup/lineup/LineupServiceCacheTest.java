package cn.valolineup.lineup;

import cn.valolineup.lineup.client.CatalogClient;
import cn.valolineup.lineup.config.TunableConfig;
import cn.valolineup.lineup.service.CatalogLookupService;
import cn.valolineup.lineup.mapper.LineupImageMapper;
import cn.valolineup.lineup.mapper.LineupMapper;
import cn.valolineup.lineup.service.LineupService;
import cn.valolineup.lineup.vo.LineupDetailVO;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LineupServiceCacheTest {

    @Mock
    private LineupMapper lineupMapper;
    @Mock
    private LineupImageMapper imageMapper;
    @Mock
    private CatalogClient catalogClient;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> ops;
    @Mock
    private TunableConfig tunable;
    @Mock
    private CatalogLookupService catalogLookup;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void cachedDetailReturnedWithoutHittingDatabase() throws Exception {
        LineupDetailVO cached = new LineupDetailVO();
        cached.setId(9L);
        cached.setTitle("缓存里的点位");
        cached.setTip("from cache");

        when(redis.opsForValue()).thenReturn(ops);
        when(ops.get("lineup:detail:9")).thenReturn(objectMapper.writeValueAsString(cached));

        LineupService service = new LineupService(lineupMapper, imageMapper, catalogClient, redis, objectMapper, tunable, catalogLookup);
        LineupDetailVO out = service.detail(9L);

        assertNotNull(out);
        assertEquals("缓存里的点位", out.getTitle());
        verifyNoInteractions(lineupMapper, catalogClient);
    }
}
