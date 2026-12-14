package cn.valolineup.mall;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.mall.client.UserClient;
import cn.valolineup.mall.entity.GoodsEntity;
import cn.valolineup.mall.entity.OrderEntity;
import cn.valolineup.mall.entity.StockEntity;
import cn.valolineup.mall.mapper.GoodsMapper;
import cn.valolineup.mall.mapper.OrderMapper;
import cn.valolineup.mall.mapper.StockMapper;
import cn.valolineup.mall.service.MallService;
import cn.valolineup.mall.vo.OrderVO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MallServiceTest {

    @Mock
    private GoodsMapper goodsMapper;
    @Mock
    private StockMapper stockMapper;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private UserClient userClient;

    private MallService service;

    @BeforeEach
    void setUp() {
        service = new MallService(goodsMapper, stockMapper, orderMapper, userClient);
    }

    private GoodsEntity goods() {
        GoodsEntity g = new GoodsEntity();
        g.setId(1L);
        g.setName("作者徽章 · 铜");
        g.setPoints(120);
        return g;
    }

    private StockEntity stock(int total) {
        StockEntity s = new StockEntity();
        s.setGoodsId(1L);
        s.setTotal(total);
        return s;
    }

    @Test
    void sameRequestIdReturnsExistingOrderWithoutDeduct() {
        OrderEntity existed = new OrderEntity();
        existed.setOrderNo("R-EXIST");
        existed.setRequestId("req-1");
        existed.setUserId(1L);
        existed.setGoodsId(1L);
        existed.setPointsCost(120);
        existed.setStatus(1);
        when(orderMapper.selectOne(any())).thenReturn(existed);
        when(goodsMapper.selectById(1L)).thenReturn(goods());

        OrderVO vo = service.redeem(1L, 1L, "req-1");

        assertEquals("R-EXIST", vo.getOrderNo());
        verifyNoInteractions(userClient);
        verify(orderMapper, never()).insert(any(OrderEntity.class));
    }

    @Test
    void redeemSuccessDeductsAndCreatesOrder() {
        when(goodsMapper.selectById(1L)).thenReturn(goods());
        when(stockMapper.selectOne(any())).thenReturn(stock(5));
        when(userClient.deduct(any())).thenReturn(ApiResponse.ok(new HashMap<String, Object>()));
        when(stockMapper.update(any(), any())).thenReturn(1);
        when(orderMapper.insert(any(OrderEntity.class))).thenReturn(1);

        OrderVO vo = service.redeem(1L, 1L, "req-2");

        assertNotNull(vo.getOrderNo());
        assertTrue(vo.getOrderNo().startsWith("R"));
        assertEquals(120, vo.getPointsCost());
        verify(orderMapper).insert(any(OrderEntity.class));
    }

    @Test
    void deductFailureStopsBeforeStockChange() {
        when(goodsMapper.selectById(1L)).thenReturn(goods());
        when(stockMapper.selectOne(any())).thenReturn(stock(5));
        when(userClient.deduct(any())).thenReturn(ApiResponse.<Map<String, Object>>fail(50001, "积分不足"));

        BizException e = assertThrows(BizException.class, () -> service.redeem(1L, 1L, "req-3"));

        assertEquals(50001, e.getCode());
        verify(stockMapper, never()).update(any(), any());
        verify(orderMapper, never()).insert(any(OrderEntity.class));
    }

    @Test
    void soldOutGoodsRejected() {
        when(goodsMapper.selectById(1L)).thenReturn(goods());
        when(stockMapper.selectOne(any())).thenReturn(stock(0));

        BizException e = assertThrows(BizException.class, () -> service.redeem(1L, 1L, "req-4"));

        assertEquals(50002, e.getCode());
        verifyNoInteractions(userClient);
    }

    @Test
    void duplicateInsertRefundsPoints() {
        when(goodsMapper.selectById(1L)).thenReturn(goods());
        when(stockMapper.selectOne(any())).thenReturn(stock(5));
        when(userClient.deduct(any())).thenReturn(ApiResponse.ok(new HashMap<String, Object>()));
        when(stockMapper.update(any(), any())).thenReturn(1);
        when(orderMapper.insert(any(OrderEntity.class))).thenThrow(new DuplicateKeyException("uk_request_id"));

        BizException e = assertThrows(BizException.class, () -> service.redeem(1L, 1L, "req-5"));

        assertEquals(40002, e.getCode());
        verify(userClient).grant(any());
    }
}
