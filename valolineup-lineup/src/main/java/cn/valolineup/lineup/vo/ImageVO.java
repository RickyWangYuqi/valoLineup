package cn.valolineup.lineup.vo;

public class ImageVO {

    private String imgType;
    private String objectKey;
    private Integer sort;

    public ImageVO() {
    }

    public ImageVO(String imgType, String objectKey, Integer sort) {
        this.imgType = imgType;
        this.objectKey = objectKey;
        this.sort = sort;
    }

    public String getImgType() { return imgType; }
    public void setImgType(String imgType) { this.imgType = imgType; }
    public String getObjectKey() { return objectKey; }
    public void setObjectKey(String objectKey) { this.objectKey = objectKey; }
    public Integer getSort() { return sort; }
    public void setSort(Integer sort) { this.sort = sort; }
}
