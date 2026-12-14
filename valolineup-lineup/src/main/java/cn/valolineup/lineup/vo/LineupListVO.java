package cn.valolineup.lineup.vo;

public class LineupListVO {

    private Long id;
    private Long mapId;
    private String mapName;
    private String mapCode;
    private String mapImage;
    private Long agentId;
    private String agentName;
    private Long abilityId;
    private String abilityName;
    private String abilityKey;
    private Integer side;
    private String area;
    private String title;
    private String gameVersion;
    private String verifiedAt;
    private String author;
    private Integer difficulty;
    private Integer collections;
    private Integer views;
    private boolean stale;
    private String coverKey;
    private Integer status;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMapId() { return mapId; }
    public void setMapId(Long mapId) { this.mapId = mapId; }
    public String getMapName() { return mapName; }
    public void setMapName(String mapName) { this.mapName = mapName; }
    public String getMapCode() { return mapCode; }
    public void setMapCode(String mapCode) { this.mapCode = mapCode; }
    public String getMapImage() { return mapImage; }
    public void setMapImage(String mapImage) { this.mapImage = mapImage; }
    public Long getAgentId() { return agentId; }
    public void setAgentId(Long agentId) { this.agentId = agentId; }
    public String getAgentName() { return agentName; }
    public void setAgentName(String agentName) { this.agentName = agentName; }
    public Long getAbilityId() { return abilityId; }
    public void setAbilityId(Long abilityId) { this.abilityId = abilityId; }
    public String getAbilityName() { return abilityName; }
    public void setAbilityName(String abilityName) { this.abilityName = abilityName; }
    public String getAbilityKey() { return abilityKey; }
    public void setAbilityKey(String abilityKey) { this.abilityKey = abilityKey; }
    public Integer getSide() { return side; }
    public void setSide(Integer side) { this.side = side; }
    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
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
    public Integer getViews() { return views; }
    public void setViews(Integer views) { this.views = views; }
    public Integer getStatus() { return status; }
    public void setStatus(Integer status) { this.status = status; }
    public String getCoverKey() { return coverKey; }
    public void setCoverKey(String coverKey) { this.coverKey = coverKey; }
    public boolean isStale() { return stale; }
    public void setStale(boolean stale) { this.stale = stale; }
}
