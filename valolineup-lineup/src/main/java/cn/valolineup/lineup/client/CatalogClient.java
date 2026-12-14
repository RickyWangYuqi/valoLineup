package cn.valolineup.lineup.client;

import cn.valolineup.common.api.ApiResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;

import java.util.List;

@FeignClient(name = "valolineup-catalog")
public interface CatalogClient {

    @GetMapping("/internal/catalog/maps")
    ApiResponse<List<MapDto>> maps();

    @GetMapping("/internal/catalog/agents")
    ApiResponse<List<AgentDto>> agents();

    @GetMapping("/internal/catalog/abilities")
    ApiResponse<List<AbilityDto>> abilities();

    class MapDto {
        private Long id;
        private String code;
        private String nameCn;
        private Integer lineupCount;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getNameCn() { return nameCn; }
        public void setNameCn(String nameCn) { this.nameCn = nameCn; }
        public Integer getLineupCount() { return lineupCount; }
        public void setLineupCount(Integer lineupCount) { this.lineupCount = lineupCount; }
    }

    class AgentDto {
        private Long id;
        private String code;
        private String nameCn;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public String getCode() { return code; }
        public void setCode(String code) { this.code = code; }
        public String getNameCn() { return nameCn; }
        public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    }

    class AbilityDto {
        private Long id;
        private Long agentId;
        private String keyBind;
        private String nameCn;
        public Long getId() { return id; }
        public void setId(Long id) { this.id = id; }
        public Long getAgentId() { return agentId; }
        public void setAgentId(Long agentId) { this.agentId = agentId; }
        public String getKeyBind() { return keyBind; }
        public void setKeyBind(String keyBind) { this.keyBind = keyBind; }
        public String getNameCn() { return nameCn; }
        public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    }
}
