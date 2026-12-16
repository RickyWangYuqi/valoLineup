package cn.valolineup.auth.config;

import cn.valolineup.auth.entity.UserEntity;
import cn.valolineup.auth.mapper.UserMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.ApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/** 仅初始化新库内仍为占位符的两条示例用户记录。 */
@Component
public class AuthSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthSeeder.class);

    private final UserMapper userMapper;
    private final PasswordEncoder encoder;

    @Value("${VALO_SEED_PLAYER_PASSWORD:}")
    private String playerPassword;
    @Value("${VALO_SEED_ADMIN_PASSWORD:}")
    private String adminPassword;

    public AuthSeeder(UserMapper userMapper, PasswordEncoder encoder) {
        this.userMapper = userMapper;
        this.encoder = encoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        List<UserEntity> pending = userMapper.selectList(new LambdaQueryWrapper<UserEntity>()
                .eq(UserEntity::getPasswordHash, "PLACEHOLDER_BCRYPT"));
        if (pending.isEmpty()) {
            return;
        }
        if (!valid(playerPassword) || !valid(adminPassword) || playerPassword.equals(adminPassword)) {
            log.warn("示例用户未初始化，请为玩家和运营分别配置不同的初始密码，详见 README");
            return;
        }
        for (UserEntity u : pending) {
            String password;
            if (Long.valueOf(1).equals(u.getId()) && "creator".equals(u.getRole())) password = playerPassword;
            else if (Long.valueOf(2).equals(u.getId()) && "admin".equals(u.getRole())) password = adminPassword;
            else continue;
            u.setPasswordHash(encoder.encode(password));
            userMapper.updateById(u);
        }
    }

    private boolean valid(String value) {
        return value != null && !value.isBlank() && value.length() >= 8
                && value.getBytes(java.nio.charset.StandardCharsets.UTF_8).length <= 72;
    }
}
