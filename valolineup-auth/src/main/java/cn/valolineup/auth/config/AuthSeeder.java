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

/**
 * 种子账号的密码在 SQL 里是占位符，启动时补成真正的 BCrypt 哈希。
 * 这样仓库里不出现明文/固定哈希，换机器也能复现。
 */
@Component
public class AuthSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AuthSeeder.class);

    private final UserMapper userMapper;
    private final PasswordEncoder encoder;

    @Value("${app.auth.default-password}")
    private String defaultPassword;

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
        String hash = encoder.encode(defaultPassword);
        for (UserEntity u : pending) {
            u.setPasswordHash(hash);
            userMapper.updateById(u);
            log.info("seed account ready: {} ({})", u.getUsername(), u.getRole());
        }
    }
}
