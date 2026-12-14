package cn.valolineup.user;

import cn.valolineup.common.error.BizException;
import cn.valolineup.user.entity.PointsAccountEntity;
import cn.valolineup.user.mapper.PointsAccountMapper;
import cn.valolineup.user.entity.PointsRecordEntity;
import cn.valolineup.user.mapper.PointsRecordMapper;
import cn.valolineup.user.service.PointsService;
import cn.valolineup.user.vo.AccountVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PointsServiceTest {

    @Mock
    private PointsAccountMapper accountMapper;
    @Mock
    private PointsRecordMapper recordMapper;
    @Mock
    private StringRedisTemplate redis;
    @Mock
    private ValueOperations<String, String> ops;

    private PointsService service;

    @BeforeEach
    void setUp() {
        service = new PointsService(accountMapper, recordMapper, redis);
    }

    private PointsAccountEntity account(int balance) {
        PointsAccountEntity a = new PointsAccountEntity();
        a.setId(3L);
        a.setUserId(1L);
        a.setBalance(balance);
        a.setTotalEarned(balance);
        return a;
    }

    @Test
    void accountAutoCreatesWhenMissing() {
        when(accountMapper.selectOne(any())).thenReturn(null);
        doAnswer(inv -> {
            ((PointsAccountEntity) inv.getArgument(0)).setId(5L);
            return 1;
        }).when(accountMapper).insert(any(PointsAccountEntity.class));
        lenient().when(redis.opsForValue()).thenReturn(ops);
        lenient().when(redis.hasKey(anyString())).thenReturn(false);

        AccountVO vo = service.account(1L);

        assertEquals(0, vo.getBalance());
        verify(accountMapper).insert(any(PointsAccountEntity.class));
    }

    @Test
    void accountReturnsBalanceAndCheckinFlag() {
        when(accountMapper.selectOne(any())).thenReturn(account(120));
        when(redis.hasKey(anyString())).thenReturn(true);

        AccountVO vo = service.account(1L);

        assertEquals(120, vo.getBalance());
        assertTrue(vo.isCheckedToday());
    }

    @Test
    void checkinAddsTenPoints() {
        when(accountMapper.selectOne(any())).thenReturn(account(120), account(130));
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any())).thenReturn(true);
        when(accountMapper.update(any(), any())).thenReturn(1);

        AccountVO vo = service.checkin(1L);

        assertEquals(130, vo.getBalance());
        verify(recordMapper).insert(any(PointsRecordEntity.class));
    }

    @Test
    void checkinTwiceRejected() {
        when(accountMapper.selectOne(any())).thenReturn(account(120));
        when(redis.opsForValue()).thenReturn(ops);
        when(ops.setIfAbsent(anyString(), anyString(), any())).thenReturn(false);

        BizException e = assertThrows(BizException.class, () -> service.checkin(1L));
        assertEquals(40002, e.getCode());
    }

    @Test
    void deductFailsWhenBalanceNotEnough() {
        when(accountMapper.selectOne(any())).thenReturn(account(50));
        when(accountMapper.update(any(), any())).thenReturn(0);

        BizException e = assertThrows(BizException.class, () -> service.deduct(1L, 120, "R1"));
        assertEquals(50001, e.getCode());
    }

    @Test
    void deductRejectsNonPositivePoints() {
        BizException e = assertThrows(BizException.class, () -> service.deduct(1L, 0, "R1"));
        assertEquals(10001, e.getCode());
    }

    @Test
    void deductSucceedsAndWritesRecord() {
        when(accountMapper.selectOne(any())).thenReturn(account(330), account(210));
        when(accountMapper.update(any(), any())).thenReturn(1);

        Integer balance = service.deduct(1L, 120, "R1");

        assertEquals(210, balance);
        verify(recordMapper).insert(any(PointsRecordEntity.class));
    }
}
