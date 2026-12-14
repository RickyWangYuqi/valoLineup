package cn.valolineup.user.service;

import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.common.api.PageResult;
import cn.valolineup.user.entity.PointsAccountEntity;
import cn.valolineup.user.entity.PointsRecordEntity;
import cn.valolineup.user.mapper.PointsAccountMapper;
import cn.valolineup.user.mapper.PointsRecordMapper;
import cn.valolineup.user.vo.AccountVO;
import cn.valolineup.user.vo.RecordVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class PointsService {

    private static final int SIGNIN_POINTS = 10;

    private final PointsAccountMapper accountMapper;
    private final PointsRecordMapper recordMapper;
    private final StringRedisTemplate redis;

    public PointsService(PointsAccountMapper accountMapper, PointsRecordMapper recordMapper, StringRedisTemplate redis) {
        this.accountMapper = accountMapper;
        this.recordMapper = recordMapper;
        this.redis = redis;
    }

    /** 老账号或后台账号可能没有积分记录，首次访问时自动补一个空账户 */
    private PointsAccountEntity requireAccount(Long userId) {
        PointsAccountEntity account = accountMapper.selectOne(new LambdaQueryWrapper<PointsAccountEntity>()
                .eq(PointsAccountEntity::getUserId, userId));
        if (account == null) {
            PointsAccountEntity fresh = new PointsAccountEntity();
            fresh.setUserId(userId);
            fresh.setBalance(0);
            fresh.setTotalEarned(0);
            try {
                accountMapper.insert(fresh);
                account = fresh;
            } catch (org.springframework.dao.DuplicateKeyException e) {
                account = accountMapper.selectOne(new LambdaQueryWrapper<PointsAccountEntity>()
                        .eq(PointsAccountEntity::getUserId, userId));
            }
            if (account == null) {
                throw new BizException(ErrorCode.SYSTEM_ERROR, "积分账户初始化失败");
            }
        }
        return account;
    }

    public AccountVO account(Long userId) {
        PointsAccountEntity account = requireAccount(userId);
        boolean checked = Boolean.TRUE.equals(redis.hasKey(signinKey(userId)));
        return new AccountVO(account.getBalance(), account.getTotalEarned(), checked);
    }

    @Transactional
    public AccountVO checkin(Long userId) {
        PointsAccountEntity account = requireAccount(userId);
        String key = signinKey(userId);
        Boolean fresh = redis.opsForValue().setIfAbsent(key, "1", Duration.ofHours(26));
        if (!Boolean.TRUE.equals(fresh)) {
            throw new BizException(ErrorCode.DUPLICATE_SUBMISSION, "今日已签到");
        }
        int rows = accountMapper.update(null, new LambdaUpdateWrapper<PointsAccountEntity>()
                .eq(PointsAccountEntity::getUserId, userId)
                .setSql("balance = balance + " + SIGNIN_POINTS)
                .setSql("total_earned = total_earned + " + SIGNIN_POINTS));
        if (rows == 0) {
            throw new BizException(ErrorCode.SYSTEM_ERROR);
        }
        PointsAccountEntity after = requireAccount(userId);
        recordMapper.insert(build(account.getId(), SIGNIN_POINTS, "签到", null, after.getBalance()));
        return new AccountVO(after.getBalance(), after.getTotalEarned(), true);
    }

    public PageResult<RecordVO> records(Long userId, int page, int size, String source) {
        PointsAccountEntity account = requireAccount(userId);
        int safeSize = Math.min(Math.max(size, 1), 50);
        int safePage = Math.max(page, 1);
        LambdaQueryWrapper<PointsRecordEntity> wrapper = new LambdaQueryWrapper<PointsRecordEntity>()
                .eq(PointsRecordEntity::getAccountId, account.getId())
                .like(source != null && !source.isBlank(), PointsRecordEntity::getSource, source)
                .orderByDesc(PointsRecordEntity::getId);
        Page<PointsRecordEntity> result = recordMapper.selectPage(new Page<>(safePage, safeSize), wrapper);
        List<RecordVO> rows = result.getRecords().stream()
                .map(r -> RecordVO.of(r.getId(), r.getSource(), r.getChangeAmount(), r.getBalanceAfter(),
                        r.getCreateTime()))
                .collect(Collectors.toList());
        return new PageResult<>(rows, result.getTotal(), safePage, safeSize);
    }

    @Transactional
    public Integer deduct(Long userId, int points, String bizNo) {
        if (points <= 0) {
            throw new BizException(ErrorCode.PARAM_INVALID, "扣减积分必须大于 0");
        }
        PointsAccountEntity account = requireAccount(userId);
        int rows = accountMapper.update(null, new LambdaUpdateWrapper<PointsAccountEntity>()
                .eq(PointsAccountEntity::getUserId, userId)
                .ge(PointsAccountEntity::getBalance, points)
                .setSql("balance = balance - " + points));
        if (rows == 0) {
            throw new BizException(ErrorCode.POINTS_NOT_ENOUGH);
        }
        PointsAccountEntity after = requireAccount(userId);
        recordMapper.insert(build(account.getId(), -points, "兑换", bizNo, after.getBalance()));
        return after.getBalance();
    }

    @Transactional
    public void grant(Long userId, int points, String source, String refId) {
        if (points <= 0) {
            return;
        }
        PointsAccountEntity account = requireAccount(userId);
        accountMapper.update(null, new LambdaUpdateWrapper<PointsAccountEntity>()
                .eq(PointsAccountEntity::getUserId, userId)
                .setSql("balance = balance + " + points)
                .setSql("total_earned = total_earned + " + points));
        PointsAccountEntity after = requireAccount(userId);
        recordMapper.insert(build(account.getId(), points, source, refId, after.getBalance()));
    }

    private PointsRecordEntity build(Long accountId, int change, String source, String refId, int balanceAfter) {
        PointsRecordEntity r = new PointsRecordEntity();
        r.setAccountId(accountId);
        r.setChangeAmount(change);
        r.setSource(source);
        r.setRefId(refId);
        r.setBalanceAfter(balanceAfter);
        return r;
    }

    private String signinKey(Long userId) {
        return "signin:" + userId + ":" + LocalDate.now();
    }
}

