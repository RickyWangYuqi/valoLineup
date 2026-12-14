package cn.valolineup.user.vo;

public class UserVO {

    private Long id;
    private String username;
    private String nickname;
    private String role;
    private Integer points;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Integer getPoints() { return points; }
    public void setPoints(Integer points) { this.points = points; }
}
