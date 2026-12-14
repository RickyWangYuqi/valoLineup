package cn.valolineup.lineup.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("t_lineup")
public class LineupEntity {

    @TableId(type = IdType.AUTO)
    private Long id;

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

    private Integer difficulty;

    private Integer collections;

    private Integer views;

    private String author;

    @TableField("verified_at")
    private String verifiedAt;

    @TableLogic
    private Integer deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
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
    public Integer getDifficulty() { return difficulty; }
    public void setDifficulty(Integer difficulty) { this.difficulty = difficulty; }
    public Integer getCollections() { return collections; }
    public void setCollections(Integer collections) { this.collections = collections; }
    public Integer getViews() { return views; }
    public void setViews(Integer views) { this.views = views; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(String verifiedAt) { this.verifiedAt = verifiedAt; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
}
