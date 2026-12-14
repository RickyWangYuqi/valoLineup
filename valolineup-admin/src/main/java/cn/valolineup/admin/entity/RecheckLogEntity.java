package cn.valolineup.admin.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

@TableName("t_version_recheck")
public class RecheckLogEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String version;
    @TableField("map_ids")
    private String mapIds;
    @TableField("agent_ids")
    private String agentIds;
    @TableField("valid_count")
    private Integer validCount;
    @TableField("invalid_count")
    private Integer invalidCount;
    private String operator;
    @TableField("create_time")
    private LocalDateTime createTime;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getMapIds() { return mapIds; }
    public void setMapIds(String mapIds) { this.mapIds = mapIds; }
    public String getAgentIds() { return agentIds; }
    public void setAgentIds(String agentIds) { this.agentIds = agentIds; }
    public Integer getValidCount() { return validCount; }
    public void setValidCount(Integer validCount) { this.validCount = validCount; }
    public Integer getInvalidCount() { return invalidCount; }
    public void setInvalidCount(Integer invalidCount) { this.invalidCount = invalidCount; }
    public String getOperator() { return operator; }
    public void setOperator(String operator) { this.operator = operator; }
    public LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(LocalDateTime createTime) { this.createTime = createTime; }
}
