package cn.valolineup.auth;

import cn.valolineup.auth.config.AuthSeeder;
import cn.valolineup.auth.entity.UserEntity;
import cn.valolineup.auth.mapper.UserMapper;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AuthSeederTest {
    private final UserMapper mapper = mock(UserMapper.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final AuthSeeder seeder = new AuthSeeder(mapper, encoder);

    private UserEntity pending(long id, String role) {
        UserEntity user = new UserEntity();
        user.setId(id);
        user.setRole(role);
        user.setPasswordHash("PLACEHOLDER_BCRYPT");
        return user;
    }

    private void initialize(String player, String operator) {
        ReflectionTestUtils.setField(seeder, "playerPassword", player);
        ReflectionTestUtils.setField(seeder, "adminPassword", operator);
        seeder.run(null);
    }

    @Test void skipsMissingWeakOrSharedPasswords() {
        when(mapper.selectList(any())).thenReturn(List.of(pending(2, "admin")));
        String random = UUID.randomUUID().toString();
        initialize("", random);
        initialize(random, random);
        initialize(random, random.substring(0, 7));
        initialize(random, "密".repeat(25));
        verify(mapper, never()).updateById(any(UserEntity.class));
    }

    @Test void initializesOnlyMatchingSeedRolesWithIndependentHashes() {
        UserEntity player = pending(1, "creator");
        UserEntity operator = pending(2, "admin");
        UserEntity other = pending(3, "admin");
        when(mapper.selectList(any())).thenReturn(List.of(player, operator, other));
        String first = UUID.randomUUID().toString();
        String second = UUID.randomUUID().toString();
        initialize(first, second);
        verify(mapper).updateById(player);
        verify(mapper).updateById(operator);
        verify(mapper, never()).updateById(other);
        assertTrue(encoder.matches(first, player.getPasswordHash()));
        assertTrue(encoder.matches(second, operator.getPasswordHash()));
        assertFalse(encoder.matches(first, operator.getPasswordHash()));
    }
}
