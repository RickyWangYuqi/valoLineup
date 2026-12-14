package cn.valolineup.interaction.vo;

import cn.valolineup.interaction.client.LineupClient;

public class ItemVO {

    private Long id;
    private Long groupId;
    private Long lineupId;
    private LineupClient.LineupBrief lineup;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getGroupId() { return groupId; }
    public void setGroupId(Long groupId) { this.groupId = groupId; }
    public Long getLineupId() { return lineupId; }
    public void setLineupId(Long lineupId) { this.lineupId = lineupId; }
    public LineupClient.LineupBrief getLineup() { return lineup; }
    public void setLineup(LineupClient.LineupBrief lineup) { this.lineup = lineup; }
}
