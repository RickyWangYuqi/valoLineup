package cn.valolineup.lineup;

import cn.valolineup.lineup.config.TunableConfig;
import cn.valolineup.lineup.controller.LineupController;
import cn.valolineup.lineup.service.LineupService;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class LineupSearchHeaderTest {
    private final LineupService service = mock(LineupService.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
            new LineupController(service, mock(TunableConfig.class))).build();

    @Test
    void normalSearchStillRecordsKeywords() throws Exception {
        mvc.perform(get("/api/v1/lineups").param("q", "A大"))
                .andExpect(status().isOk()).andExpect(header().doesNotExist("X-Record-Search"));
        verify(service).query(null, null, null, null, "A大", null, 1, 10, true);
    }

    @Test
    void smokeTestCanProbeBeforeSearchingWithoutRecording() throws Exception {
        mvc.perform(get("/api/v1/lineups").header("X-Record-Search", "false"))
                .andExpect(status().isOk()).andExpect(header().string("X-Record-Search", "false"));
        mvc.perform(get("/api/v1/lineups").header("X-Record-Search", "false").param("q", "ad"))
                .andExpect(status().isOk()).andExpect(header().string("X-Record-Search", "false"));
        verify(service).query(null, null, null, null, "ad", null, 1, 10, false);
    }
}
