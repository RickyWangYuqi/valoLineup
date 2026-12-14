package cn.valolineup.content.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("t_submission")
public class SubmissionEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("user_id")
    private Long userId;
    private String author;
    @TableField("map_id")
    private Long mapId;
    @TableField("agent_id")
    private Long agentId;
    @TableField("ability_id")
    private Long abilityId;
    private Integer side;
    private String area;
    private String title;
    @TableField("game_version")
    private String gameVersion;
    private Integer status;
    @TableField("reject_reason")
    private String rejectReason;
    @TableField("lineup_id")
    private Long lineupId;
    @TableField("map_name")
    private String mapName;
    @TableField("agent_name")
    private String agentName;
    @TableField("ability_name")
    private String abilityName;
    @TableField("create_time")
    private java.time.LocalDateTime createTime;
    @TableLogic
    private Integer deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public Long getMapId() { return mapId; }
    public void setMapId(Long mapId) { this.mapId = mapId; }
    public Long getAgentId() { return agentId; }
    public void setAgentId(Long agentId) { this.agentId = agentId; }
    public Long getAbilityId() { return abilityId; }
    public void setAbilityId(Long abilityId) { this.abilityId = abilityId; }
    public Integer getSide() { return side; }
    public void setSide(Integer side) { this.side = side; }
    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getGameVersion() { return gameVersion; }
    public void setGameVersion(String gameVersion) { this.gameVersion = gameVersion; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getRejectReason() { return rejectReason; }
    public void setRejectReason(String rejectReason) { this.rejectReason = rejectReason; }
    public String getMapName() { return mapName; }
    public void setMapName(String mapName) { this.mapName = mapName; }
    public String getAgentName() { return agentName; }
    public void setAgentName(String agentName) { this.agentName = agentName; }
    public String getAbilityName() { return abilityName; }
    public void setAbilityName(String abilityName) { this.abilityName = abilityName; }
    public Long getLineupId() { return lineupId; }
    public void setLineupId(Long lineupId) { this.lineupId = lineupId; }
    public java.time.LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(java.time.LocalDateTime createTime) { this.createTime = createTime; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
}
