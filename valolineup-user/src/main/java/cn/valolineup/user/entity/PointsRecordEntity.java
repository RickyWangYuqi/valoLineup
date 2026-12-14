package cn.valolineup.user.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("t_points_record")
public class PointsRecordEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    @TableField("account_id")
    private Long accountId;
    @TableField("change_amount")
    private Integer changeAmount;
    private String source;
    @TableField("ref_id")
    private String refId;
    @TableField("balance_after")
    private Integer balanceAfter;
    @TableField("create_time")
    private java.time.LocalDateTime createTime;
    @TableLogic
    private Integer deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getAccountId() { return accountId; }
    public void setAccountId(Long accountId) { this.accountId = accountId; }
    public Integer getChangeAmount() { return changeAmount; }
    public void setChangeAmount(Integer changeAmount) { this.changeAmount = changeAmount; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getRefId() { return refId; }
    public void setRefId(String refId) { this.refId = refId; }
    public Integer getBalanceAfter() { return balanceAfter; }
    public void setBalanceAfter(Integer balanceAfter) { this.balanceAfter = balanceAfter; }
    public java.time.LocalDateTime getCreateTime() { return createTime; }
    public void setCreateTime(java.time.LocalDateTime createTime) { this.createTime = createTime; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
}

