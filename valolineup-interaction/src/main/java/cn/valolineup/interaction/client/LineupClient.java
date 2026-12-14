package cn.valolineup.interaction.client;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;
import java.util.Map;

@FeignClient(name = "valolineup-lineup")
public interface LineupClient {

    @GetMapping("/internal/lineups/batch")
    ApiResponse<List<LineupBrief>> batch(@RequestParam("ids") String ids);

    /** 收藏数回写：+1 收藏 / -1 取消，点位服务不可用时调用方吞掉异常 */
    @PostMapping("/internal/lineups/{id}/collect")
    ApiResponse<Map<String, Object>> bumpCollect(@PathVariable("id") Long id,
                                                 @RequestParam("delta") int delta);

    class LineupBrief {
        private Long id;
        private String title;
        private String coverKey;
        private String mapName;
        private String mapCode;
        private String agentName;
        private String abilityName;
        private String abilityKey;
        private Integer side;
        private String area;
        private String gameVersion;
        private String verifiedAt;
        private String author;
        private Integer difficulty;
        private Integer collections;
        private boolean stale;

        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getTitle() { return title; }
        public void setTitle(String title) { this.title = title; }
        public String getCoverKey() { return coverKey; }
        public void setCoverKey(String coverKey) { this.coverKey = coverKey; }
        public String getMapName() { return mapName; }
        public void setMapName(String mapName) { this.mapName = mapName; }
        public String getMapCode() { return mapCode; }
        public void setMapCode(String mapCode) { this.mapCode = mapCode; }
        public String getAgentName() { return agentName; }
        public void setAgentName(String agentName) { this.agentName = agentName; }
        public String getAbilityName() { return abilityName; }
        public void setAbilityName(String abilityName) { this.abilityName = abilityName; }
        public String getAbilityKey() { return abilityKey; }
        public void setAbilityKey(String abilityKey) { this.abilityKey = abilityKey; }
        public Integer getSide() { return side; }
        public void setSide(Integer side) { this.side = side; }
        public String getArea() { return area; }
        public void setArea(String area) { this.area = area; }
        public String getGameVersion() { return gameVersion; }
        public void setGameVersion(String gameVersion) { this.gameVersion = gameVersion; }
        public String getVerifiedAt() { return verifiedAt; }
        public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
        public String getAuthor() { return author; }
        public void setAuthor(String author) { this.author = author; }
        public Integer getDifficulty() { return difficulty; }
        public void setDifficulty(Integer difficulty) { this.difficulty = difficulty; }
        public Integer getCollections() { return collections; }
        public void setCollections(Integer collections) { this.collections = collections; }
        public boolean isStale() { return stale; }
        public void setStale(boolean stale) { this.stale = stale; }
    }
}
