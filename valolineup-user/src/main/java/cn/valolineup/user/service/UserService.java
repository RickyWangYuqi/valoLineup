package cn.valolineup.user.service;

import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.user.entity.PointsAccountEntity;
import cn.valolineup.user.entity.UserEntity;
import cn.valolineup.user.mapper.PointsAccountMapper;
import cn.valolineup.user.mapper.UserMapper;
import cn.valolineup.user.vo.UserVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserMapper userMapper;
    private final PointsAccountMapper accountMapper;

    public UserService(UserMapper userMapper, PointsAccountMapper accountMapper) {
        this.userMapper = userMapper;
        this.accountMapper = accountMapper;
    }

    public UserVO me(Long userId) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        UserVO vo = new UserVO();
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setRole(user.getRole());
        PointsAccountEntity account = accountMapper.selectOne(new LambdaQueryWrapper<PointsAccountEntity>()
                .eq(PointsAccountEntity::getUserId, userId));
        vo.setPoints(account == null ? 0 : account.getBalance());
        return vo;
    }

    @Transactional
    public UserVO update(Long userId, String nickname) {
        UserEntity user = userMapper.selectById(userId);
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        if (nickname != null && !nickname.isBlank()) {
            user.setNickname(nickname.trim());
            userMapper.updateById(user);
        }
        return me(userId);
    }
}
