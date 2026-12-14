package cn.valolineup.lineup.vo;

import java.util.List;

public class LineupDetailVO extends LineupListVO {

    private List<ImageVO> images;
    private String tip;

    public List<ImageVO> getImages() { return images; }
    public void setImages(List<ImageVO> images) { this.images = images; }
    public String getTip() { return tip; }
    public void setTip(String tip) { this.tip = tip; }
}
