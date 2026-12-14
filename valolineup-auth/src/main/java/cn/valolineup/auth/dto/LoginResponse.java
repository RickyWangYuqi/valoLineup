package cn.valolineup.auth.dto;

public class LoginResponse {

    private String token;
    private String refreshToken;
    private Long userId;
    private String nickname;
    private String role;

    public LoginResponse() {
    }

    public LoginResponse(String token, String refreshToken, Long userId, String nickname, String role) {
        this.token = token;
        this.refreshToken = refreshToken;
        this.userId = userId;
        this.nickname = nickname;
        this.role = role;
    }

    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getRefreshToken() { return refreshToken; }
    public void setRefreshToken(String refreshToken) { this.refreshToken = refreshToken; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getNickname() { return nickname; }
    public void setNickname(String nickname) { this.nickname = nickname; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
}
