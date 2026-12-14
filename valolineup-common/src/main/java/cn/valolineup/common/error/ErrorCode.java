package cn.valolineup.common.error;

public enum ErrorCode {

    PARAM_INVALID(10001, "参数不合法"),
    SYSTEM_ERROR(10002, "系统繁忙，请稍后再试"),
    TOO_MANY_REQUESTS(10003, "请求过于频繁"),

    UNAUTHORIZED(20001, "请先登录"),
    TOKEN_EXPIRED(20002, "登录已过期"),
    FORBIDDEN(20003, "没有权限"),

    LINEUP_NOT_FOUND(30001, "点位不存在"),
    LINEUP_OFFLINE(30002, "点位已下架"),

    UPLOAD_TOO_LARGE(40001, "图片超过大小限制"),
    DUPLICATE_SUBMISSION(40002, "请勿重复投稿"),
    REVIEW_STATE_INVALID(40003, "当前状态不允许该操作"),

    POINTS_NOT_ENOUGH(50001, "积分不足"),
    STOCK_NOT_ENOUGH(50002, "库存不足"),
    DUPLICATE_REDEEM(50003, "请勿重复兑换"),

    SERVICE_UNAVAILABLE(50301, "服务暂时不可用，请稍后再试");

    private final int code;
    private final String message;

    ErrorCode(int code, String message) {
        this.code = code;
        this.message = message;
    }

    public int getCode() { return code; }
    public String getMessage() { return message; }
}
