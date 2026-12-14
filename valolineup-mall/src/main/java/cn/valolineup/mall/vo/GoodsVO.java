package cn.valolineup.mall.vo;

public class GoodsVO {

    private Long id;
    private String name;
    private String type;
    private Integer points;
    private Integer stock;
    private String note;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public Integer getPoints() { return points; }
    public void setPoints(Integer points) { this.points = points; }
    public Integer getStock() { return stock; }
    public void setStock(Integer stock) { this.stock = stock; }
    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }
}
