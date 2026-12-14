package cn.valolineup.mall.service;

import cn.valolineup.common.api.ApiResponse;
import cn.valolineup.common.error.BizException;
import cn.valolineup.common.error.ErrorCode;
import cn.valolineup.mall.client.UserClient;
import cn.valolineup.mall.entity.GoodsEntity;
import cn.valolineup.mall.entity.OrderEntity;
import cn.valolineup.mall.entity.StockEntity;
import cn.valolineup.mall.mapper.GoodsMapper;
import cn.valolineup.mall.mapper.OrderMapper;
import cn.valolineup.mall.mapper.StockMapper;
import cn.valolineup.mall.vo.GoodsVO;
import cn.valolineup.mall.vo.OrderVO;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import org.apache.seata.spring.annotation.GlobalTransactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MallService {

    private final GoodsMapper goodsMapper;
    private final StockMapper stockMapper;
    private final OrderMapper orderMapper;
    private final UserClient userClient;

    /** 演示开关：允许通过 X-Demo-Fail 头在扣分后注入异常，验证全局回滚 */
    @Value("${app.demo.allow-fault-injection:false}")
    private boolean allowFaultInjection;

    public MallService(GoodsMapper goodsMapper, StockMapper stockMapper, OrderMapper orderMapper, UserClient userClient) {
        this.goodsMapper = goodsMapper;
        this.stockMapper = stockMapper;
        this.orderMapper = orderMapper;
        this.userClient = userClient;
    }

    public List<GoodsVO> goods(String type) {
        List<GoodsEntity> list = goodsMapper.selectList(new LambdaQueryWrapper<GoodsEntity>()
                .eq(type != null && !type.isBlank(), GoodsEntity::getType, type)
                .orderByAsc(GoodsEntity::getId));
        Map<Long, Integer> stockMap = new HashMap<>();
        for (StockEntity s : stockMapper.selectList(null)) {
            stockMap.put(s.getGoodsId(), s.getTotal());
        }
        return list.stream().map(g -> {
            GoodsVO vo = new GoodsVO();
            vo.setId(g.getId());
            vo.setName(g.getName());
            vo.setType(g.getType());
            vo.setPoints(g.getPoints());
            vo.setNote(g.getNote());
            vo.setStock(stockMap.getOrDefault(g.getId(), 0));
            return vo;
        }).collect(Collectors.toList());
    }

    /**
     * lite 档兑换：先远程扣积分，再本地扣库存 + 落单；
     * 本地失败时调用 grant 把积分补回去（full 档改由 Seata AT 接管）。
     */
    public OrderVO redeem(Long userId, Long goodsId, String requestId) {
        return redeem(userId, goodsId, requestId, null);
    }

    @GlobalTransactional(name = "redeem-order", rollbackFor = Exception.class)
    @Transactional
    public OrderVO redeem(Long userId, Long goodsId, String requestId, String failMode) {
        // 幂等：同一请求号已下过单，直接返回原订单，不再扣分
        if (requestId != null && !requestId.isBlank()) {
            OrderEntity existed = orderMapper.selectOne(new LambdaQueryWrapper<OrderEntity>()
                    .eq(OrderEntity::getRequestId, requestId));
            if (existed != null) {
                return toVO(existed);
            }
        }
        GoodsEntity goods = goodsMapper.selectById(goodsId);
        if (goods == null) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH, "商品不存在");
        }
        StockEntity stock = stockMapper.selectOne(new LambdaQueryWrapper<StockEntity>()
                .eq(StockEntity::getGoodsId, goodsId));
        if (stock == null || stock.getTotal() <= 0) {
            throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
        }

        String bizNo = "R" + System.currentTimeMillis() + userId;

        Map<String, Object> deductBody = new HashMap<>();
        deductBody.put("userId", userId);
        deductBody.put("points", goods.getPoints());
        deductBody.put("bizNo", bizNo);
        ApiResponse<Map<String, Object>> deduct;
        try {
            deduct = userClient.deduct(deductBody);
        } catch (feign.FeignException e) {
            // 调用端显式处理：超时/下游不可用时返回可读结果，不落单
            throw new BizException(ErrorCode.SERVICE_UNAVAILABLE, "积分服务暂时不可用，请稍后再试");
        }
        if (deduct.getCode() != 0) {
            throw new BizException(ErrorCode.POINTS_NOT_ENOUGH,
                    deduct.getMessage() == null ? "积分不足" : deduct.getMessage());
        }

        if (failMode != null && !failMode.isBlank() && allowFaultInjection) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "演示注入：扣分后失败，验证全局回滚");
        }


        try {
            int rows = stockMapper.update(null, new LambdaUpdateWrapper<StockEntity>()
                    .eq(StockEntity::getGoodsId, goodsId)
                    .gt(StockEntity::getTotal, 0)
                    .setSql("total = total - 1"));
            if (rows == 0) {
                throw new BizException(ErrorCode.STOCK_NOT_ENOUGH);
            }
            OrderEntity order = new OrderEntity();
            order.setOrderNo(bizNo);
            order.setRequestId(requestId);
            order.setUserId(userId);
            order.setGoodsId(goodsId);
            order.setPointsCost(goods.getPoints());
            order.setStatus(1);
            orderMapper.insert(order);

            OrderVO vo = new OrderVO();
            vo.setOrderNo(bizNo);
            vo.setGoodsName(goods.getName());
            vo.setPointsCost(goods.getPoints());
            vo.setStatus(1);
            vo.setCreatedAt(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            return vo;
        } catch (org.springframework.dao.DuplicateKeyException dup) {
            // 并发重复提交：退回本次扣的积分，回滚本地库存，提示不要连点
            refundPoints(userId, goods.getPoints(), bizNo);
            try {
                org.springframework.transaction.interceptor.TransactionAspectSupport
                        .currentTransactionStatus().setRollbackOnly();
            } catch (Exception ignore) {
                // 无事务上下文时（单元测试）忽略
            }
            throw new BizException(ErrorCode.DUPLICATE_SUBMISSION, "请勿重复提交");
        } catch (RuntimeException e) {
            refundPoints(userId, goods.getPoints(), bizNo);
            throw e;
        }
    }

    public OrderVO order(Long userId, String orderNo) {
        OrderEntity order = orderMapper.selectOne(new LambdaQueryWrapper<OrderEntity>()
                .eq(OrderEntity::getOrderNo, orderNo)
                .eq(OrderEntity::getUserId, userId));
        if (order == null) {
            throw new BizException(ErrorCode.PARAM_INVALID, "订单不存在");
        }
        GoodsEntity goods = goodsMapper.selectById(order.getGoodsId());
        OrderVO vo = new OrderVO();
        vo.setOrderNo(order.getOrderNo());
        vo.setGoodsName(goods == null ? "" : goods.getName());
        vo.setPointsCost(order.getPointsCost());
        vo.setStatus(order.getStatus());
        vo.setCreatedAt(order.getCreateTime() == null ? ""
                : order.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return vo;
    }

    /** 幂等命中时，把已有订单转成同样的返回结构 */
    private OrderVO toVO(OrderEntity order) {
        GoodsEntity goods = goodsMapper.selectById(order.getGoodsId());
        OrderVO vo = new OrderVO();
        vo.setOrderNo(order.getOrderNo());
        vo.setGoodsName(goods == null ? "" : goods.getName());
        vo.setPointsCost(order.getPointsCost());
        vo.setStatus(order.getStatus());
        vo.setCreatedAt(order.getCreateTime() == null ? ""
                : order.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        return vo;
    }

    /** 补偿：把本次扣掉的积分退回（失败只记日志，由对账兜底） */
    private void refundPoints(Long userId, int points, String bizNo) {
        Map<String, Object> grantBody = new HashMap<>();
        grantBody.put("userId", userId);
        grantBody.put("points", points);
        grantBody.put("source", "兑换回滚");
        grantBody.put("refId", bizNo);
        try {
            userClient.grant(grantBody);
        } catch (Exception ignore) {
            // 补偿失败只能记日志，由对账脚本兜底
        }
    }
}

