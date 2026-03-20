package ltd.newbee.mall.mq.consumer;


import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.controller.vo.NewBeeMallShoppingCartItemVO;
import ltd.newbee.mall.dao.MallUserMapper;
import ltd.newbee.mall.dao.NewBeeMallCouponMapper;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderItemMapper;
import ltd.newbee.mall.dao.NewBeeMallOrderMapper;
import ltd.newbee.mall.dto.OrderMessage;
import ltd.newbee.mall.entity.*;
import ltd.newbee.mall.redis.RedisCache;
import ltd.newbee.mall.service.NewBeeMallUserCouponRecordService;
import ltd.newbee.mall.task.OrderUnPaidTask;
import ltd.newbee.mall.task.TaskService;
import ltd.newbee.mall.util.BeanUtil;
import ltd.newbee.mall.util.NumberUtil;
import org.apache.commons.collections4.MapUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 订单创建消息队列消费者
 */
@Component
@RequiredArgsConstructor
public class OrderCreateQueueConsumer {

    private static final Logger logger = LoggerFactory.getLogger(OrderCreateQueueConsumer.class);

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private NewBeeMallOrderMapper newBeeMallOrderMapper;

    @Autowired
    private NewBeeMallOrderItemMapper newBeeMallOrderItemMapper;

    @Autowired
    private NewBeeMallGoodsMapper newBeeMallGoodsMapper;

    @Autowired
    private MallUserMapper mallUserMapper;

    @Autowired
    private NewBeeMallCouponMapper newBeeMallCouponMapper;

    @Autowired
    private NewBeeMallUserCouponRecordService newBeeMallUserCouponRecordService;

    @Autowired
    private TaskService taskService;

    /**
     * 监听订单创建队列
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = Constants.ORDER_CREATE_QUEUE, durable = "true"),
            exchange = @Exchange(value = Constants.ORDER_CREATE_EXCHANGE, type = "direct"),
            key = Constants.ORDER_CREATE_ROUTING_KEY
    ))
    @Transactional(rollbackFor = Exception.class)
    public void consumeOrderMessage(OrderMessage message, Channel channel,
                                    @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        logger.info("收到订单创建消息 - userId: {}, messageId: {}",
                message.getUserId(), message.getMessageId());

        Long userId = message.getUserId();
        String orderTaskId = extractTaskId(message.getMessageId());
        String resultKey = Constants.ORDER_CREATE_RESULT_KEY + orderTaskId;
        
        List<NewBeeMallShoppingCartItemVO> myShoppingCartItems = null;

        try {
            // 幂等性检查：防止重复消费
            String processedKey = Constants.ORDER_PROCESSED_KEY + message.getMessageId();
            if (redisCache.getCacheObject(processedKey) != null) {
                logger.warn("消息已处理，跳过 - messageId: {}", message.getMessageId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 从 Redis 获取购物车数据
            String cartDataKey = Constants.ORDER_CART_DATA_KEY + orderTaskId;
            myShoppingCartItems = redisCache.getCacheObject(cartDataKey);

            if (CollectionUtils.isEmpty(myShoppingCartItems)) {
                logger.error("购物车数据不存在或已过期 - taskId: {}", orderTaskId);
                updateOrderResult(resultKey, "FAIL", "购物车数据已过期，请重新下单", null);
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 获取用户信息
            MallUser user = mallUserMapper.selectByPrimaryKey(userId);
            if (user == null) {
                logger.error("用户不存在 - userId: {}", userId);
                updateOrderResult(resultKey, "FAIL", "用户信息异常", null);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            // 再次校验商品库存和状态
            List<Long> goodsIds = myShoppingCartItems.stream()
                    .map(NewBeeMallShoppingCartItemVO::getGoodsId)
                    .collect(Collectors.toList());
            List<NewBeeMallGoods> newBeeMallGoods = newBeeMallGoodsMapper.selectByPrimaryKeys(goodsIds);

            if (CollectionUtils.isEmpty(newBeeMallGoods)) {
                logger.error("商品不存在 - userId: {}", userId);
                updateOrderResult(resultKey, "FAIL", "商品不存在或已下架", null);
                channel.basicAck(deliveryTag, false);
                return;
            }

            Map<Long, NewBeeMallGoods> goodsMap = newBeeMallGoods.stream()
                    .collect(Collectors.toMap(NewBeeMallGoods::getGoodsId, Function.identity(), (entity1, entity2) -> entity1));

            for (NewBeeMallShoppingCartItemVO item : myShoppingCartItems) {
                if (!goodsMap.containsKey(item.getGoodsId())) {
                    updateOrderResult(resultKey, "FAIL", "商品不存在或已下架", null);
                    channel.basicAck(deliveryTag, false);
                    return;
                }
                if (item.getGoodsCount() > goodsMap.get(item.getGoodsId()).getStockNum()) {
                    updateOrderResult(resultKey, "FAIL", "商品库存不足", null);
                    channel.basicAck(deliveryTag, false);
                    return;
                }
            }

            // 扣减库存
            List<StockNumDTO> stockNumDTOS = BeanUtil.copyList(myShoppingCartItems, StockNumDTO.class);
            int updateStockNumResult = newBeeMallGoodsMapper.updateStockNum(stockNumDTOS);
            if (updateStockNumResult < 1) {
                logger.error("扣减库存失败 - userId: {}", userId);
                updateOrderResult(resultKey, "FAIL", "库存扣减失败，请重试", null);
                channel.basicNack(deliveryTag, false, true); // 重新入队
                return;
            }

            // 生成订单
            String orderNo = NumberUtil.genOrderNo();
            NewBeeMallOrder newBeeMallOrder = new NewBeeMallOrder();
            newBeeMallOrder.setOrderNo(orderNo);
            newBeeMallOrder.setUserId(userId);
            newBeeMallOrder.setUserAddress(user.getAddress());
            newBeeMallOrder.setOrderStatus((byte) 0); // 待支付
            newBeeMallOrder.setPayStatus((byte) 0); // 未支付
            newBeeMallOrder.setPayType((byte) 0); // 无

            // 计算订单总价
            int priceTotal = 0;
            for (NewBeeMallShoppingCartItemVO item : myShoppingCartItems) {
                priceTotal += item.getGoodsCount() * item.getSellingPrice();
            }

            // 处理优惠券
            if (message.getCouponUserId() != null) {
                try {
                    NewBeeMallUserCouponRecord couponRecord = newBeeMallUserCouponRecordService
                            .getById(message.getCouponUserId());
                    if (couponRecord != null && Objects.equals(couponRecord.getUserId(), userId)) {
                        NewBeeMallCoupon coupon = newBeeMallCouponMapper.selectByPrimaryKey(couponRecord.getCouponId());
                        if (coupon != null) {
                            priceTotal -= coupon.getDiscount();
                            newBeeMallOrder.setCouponId(couponRecord.getCouponId());
                        }
                    }
                } catch (Exception e) {
                    logger.warn("优惠券使用失败 - userId: {}", userId, e);
                }
            }

            if (priceTotal < 1) {
                logger.error("订单价格异常 - userId: {}, totalPrice: {}", userId, priceTotal);
                updateOrderResult(resultKey, "FAIL", "订单价格异常", null);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            newBeeMallOrder.setTotalPrice(priceTotal);
            newBeeMallOrder.setExtraInfo("newbeemall-plus 异步订单");

            // 保存订单
            if (newBeeMallOrderMapper.insertSelective(newBeeMallOrder) <= 0) {
                logger.error("保存订单失败 - userId: {}", userId);
                updateOrderResult(resultKey, "FAIL", "订单保存失败", null);
                channel.basicNack(deliveryTag, false, true);
                return;
            }

            // 更新优惠券状态
            if (message.getCouponUserId() != null) {
                NewBeeMallUserCouponRecord couponUser = new NewBeeMallUserCouponRecord();
                couponUser.setCouponUserId(message.getCouponUserId());
                couponUser.setOrderId(newBeeMallOrder.getOrderId());
                couponUser.setUseStatus((byte) 1);
                couponUser.setUsedTime(new Date());
                couponUser.setUpdateTime(new Date());
                newBeeMallUserCouponRecordService.update(couponUser);
            }

            // 生成订单项
            List<NewBeeMallOrderItem> orderItems = new ArrayList<>();
            for (NewBeeMallShoppingCartItemVO item : myShoppingCartItems) {
                NewBeeMallOrderItem orderItem = new NewBeeMallOrderItem();
                BeanUtil.copyProperties(item, orderItem);
                orderItem.setOrderId(newBeeMallOrder.getOrderId());
                orderItems.add(orderItem);
            }

            if (newBeeMallOrderItemMapper.insertBatch(orderItems) <= 0) {
                logger.error("保存订单项失败 - userId: {}", userId);
                updateOrderResult(resultKey, "FAIL", "订单项保存失败", null);
                channel.basicNack(deliveryTag, false, true);
                return;
            }

            // 添加订单支付超时任务
            taskService.addTask(new OrderUnPaidTask(newBeeMallOrder.getOrderId(), 300000));

            // 更新 Redis 结果为成功
            updateOrderResult(resultKey, "SUCCESS", "订单创建成功", orderNo);

            // 标记消息已处理（幂等性）
            redisCache.setCacheObject(processedKey, "PROCESSED", 3600, TimeUnit.SECONDS);

            // 清理临时购物车数据
            redisCache.deleteObject(cartDataKey);

            logger.info("订单创建成功 - userId: {}, orderNo: {}", userId, orderNo);

            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            logger.error("处理订单创建消息异常 - userId: {}", userId, e.getMessage(), e);

            // 回滚库存（这里简化处理，实际应该记录日志并人工介入）
            try {
                List<StockNumDTO> rollbackDTOS = new ArrayList<>();
                for (NewBeeMallShoppingCartItemVO item : myShoppingCartItems) {
                    StockNumDTO dto = new StockNumDTO();
                    dto.setGoodsId(item.getGoodsId());
                    dto.setGoodsCount(-item.getGoodsCount()); // 负数表示恢复库存
                    rollbackDTOS.add(dto);
                }
                newBeeMallGoodsMapper.updateStockNum(rollbackDTOS);
            } catch (Exception ex) {
                logger.error("回滚库存失败 - userId: {}", userId, ex);
            }

            updateOrderResult(resultKey, "FAIL", "系统异常，订单创建失败", null);

            try {
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ioException) {
                logger.error("ACK 失败 - userId: {}", userId, ioException);
            }
        }
    }

    /**
     * 从 messageId 中提取 taskId
     */
    private String extractTaskId(String messageId) {
        if (messageId != null && messageId.startsWith("order_")) {
            String[] parts = messageId.split("_");
            if (parts.length >= 3) {
                return "order_task_" + parts[1] + "_" + parts[2];
            }
        }
        return messageId;
    }

    /**
     * 更新订单创建结果到 Redis
     */
    private void updateOrderResult(String resultKey, String status, String message, String orderNo) {
        Map<String, Object> result = new HashMap<>(5);
        result.put("status", status);
        result.put("message", message);
        result.put("orderNo", orderNo);
        result.put("timestamp", System.currentTimeMillis());

        // 设置 5 分钟过期，给用户足够时间轮询
        redisCache.setCacheObject(resultKey, result, 300, TimeUnit.SECONDS);
    }
}
