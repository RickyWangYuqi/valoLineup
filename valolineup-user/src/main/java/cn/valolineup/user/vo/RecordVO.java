package cn.valolineup.user.vo;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class RecordVO {

    private Long id;
    private String source;
    private Integer change;
    private Integer balance;
    private String time;

    public static RecordVO of(Long id, String source, Integer change, Integer balance, LocalDateTime time) {
        RecordVO vo = new RecordVO();
        vo.id = id;
        vo.source = source;
        vo.change = change;
        vo.balance = balance;
        vo.time = time == null ? "" : time.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
        return vo;
    }

    public Long getId() { return id; }
    public String getSource() { return source; }
    public Integer getChange() { return change; }
    public Integer getBalance() { return balance; }
    public String getTime() { return time; }
}
