package cn.valolineup.catalog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;

@TableName("t_map")
public class MapEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    @TableField("name_cn")
    private String nameCn;
    private String sites;
    @TableField("cover_url")
    private String coverUrl;
    private String note;
    @TableField("lineup_count")
    private Integer lineupCount;
    private Integer sort;
    @TableLogic
    private Integer deleted;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }
    public String getNameCn() { return nameCn; }
    public void setNameCn(String nameCn) { this.nameCn = nameCn; }
    public String getSites() { return sites; }
    public void setSites(String sites) { this.sites = sites; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
    public String getCoverUrl() { return coverUrl; }
    public void setCoverUrl(String coverUrl) { this.coverUrl = coverUrl; }
    public Integer getLineupCount() { return lineupCount; }
    public void setLineupCount(Integer lineupCount) { this.lineupCount = lineupCount; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
    public Integer getDeleted() { return deleted; }
    public void setDeleted(Integer deleted) { this.deleted = deleted; }
}
