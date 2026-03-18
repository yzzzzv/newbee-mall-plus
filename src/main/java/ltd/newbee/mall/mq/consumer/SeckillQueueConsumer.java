package ltd.newbee.mall.mq.consumer;

import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.dao.NewBeeMallSeckillMapper;
import ltd.newbee.mall.dao.NewBeeMallSeckillSuccessMapper;
import ltd.newbee.mall.dto.SeckillMessage;
import ltd.newbee.mall.entity.NewBeeMallSeckill;
import ltd.newbee.mall.entity.NewBeeMallSeckillSuccess;
import ltd.newbee.mall.redis.RedisCache;
import ltd.newbee.mall.util.MD5Util;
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

import java.io.IOException;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * 秒杀消息队列消费者
 */
@Component
@RequiredArgsConstructor
public class SeckillQueueConsumer {

    private static final Logger logger = LoggerFactory.getLogger(SeckillQueueConsumer.class);

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private NewBeeMallSeckillMapper newBeeMallSeckillMapper;

    @Autowired
    private NewBeeMallSeckillSuccessMapper newBeeMallSeckillSuccessMapper;

    /**
     * 监听秒杀队列
     */
    @RabbitListener(bindings = @QueueBinding(
            value = @Queue(value = Constants.SECKILL_QUEUE, durable = "true"),
            exchange = @Exchange(value = Constants.SECKILL_EXCHANGE, type = "direct"),
            key = Constants.SECKILL_ROUTING_KEY
    ))
    public void consumeSeckillMessage(SeckillMessage message, Channel channel, 
                                      @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) {
        logger.info("收到秒杀消息 - seckillId: {}, userId: {}, messageId: {}", 
            message.getSeckillId(), message.getUserId(), message.getMessageId());

        Long seckillId = message.getSeckillId();
        Long userId = message.getUserId();
        String resultKey = Constants.SECKILL_RESULT_KEY + seckillId + ":" + userId;

        try {
            // 幂等性检查：防止重复消费
            String processedKey = Constants.SECKILL_PROCESSED_KEY + message.getMessageId();
            if (redisCache.getCacheObject(processedKey) != null) {
                logger.warn("消息已处理，跳过 - messageId: {}", message.getMessageId());
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 获取秒杀商品信息
            NewBeeMallSeckill seckill = redisCache.getCacheObject(Constants.SECKILL_KEY + seckillId);
            if (seckill == null) {
                seckill = newBeeMallSeckillMapper.selectByPrimaryKey(seckillId);
                if (seckill == null) {
                    logger.error("秒杀商品不存在 - seckillId: {}", seckillId);
                    updateSeckillResult(resultKey, "FAIL", "秒杀商品不存在", null);
                    channel.basicAck(deliveryTag, false);
                    return;
                }
            }

            // 再次验证时间（防止消息积压导致超时）
            long nowTime = System.currentTimeMillis();
            long endTime = seckill.getSeckillEnd().getTime();
            if (nowTime > endTime) {
                logger.warn("秒杀已结束 - seckillId: {}, endTime: {}", seckillId, seckill.getSeckillEnd());
                updateSeckillResult(resultKey, "FAIL", "秒杀已结束", null);
                // 恢复库存
                redisCache.luaIncrement(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 执行存储过程
            Map<String, Object> map = new HashMap<>(8);
            map.put("seckillId", seckillId);
            map.put("userId", userId);
            map.put("killTime", new Date());
            map.put("result", null);

            try {
                newBeeMallSeckillMapper.killByProcedure(map);
            } catch (Exception e) {
                logger.error("存储过程执行失败 - seckillId: {}, userId: {}", seckillId, userId, e.getMessage());
                updateSeckillResult(resultKey, "FAIL", "秒杀失败：" + e.getMessage(), null);
                redisCache.luaIncrement(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
                channel.basicNack(deliveryTag, false, false); // 不重新入队
                return;
            }

            Integer result = MapUtils.getInteger(map, "result", -2);
            if (result != 1) {
                logger.warn("秒杀未成功 - seckillId: {}, userId: {}, result: {}", seckillId, userId, result);
                updateSeckillResult(resultKey, "FAIL", "很遗憾！未抢购到秒杀商品", null);
                redisCache.luaIncrement(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
                channel.basicAck(deliveryTag, false);
                return;
            }

            // 秒杀成功，查询成功记录
            NewBeeMallSeckillSuccess success = newBeeMallSeckillSuccessMapper
                .getSeckillSuccessByUserIdAndSeckillId(userId, seckillId);

            if (success == null) {
                logger.error("未找到秒杀成功记录 - seckillId: {}, userId: {}", seckillId, userId);
                updateSeckillResult(resultKey, "FAIL", "秒杀成功但记录获取失败", null);
                channel.basicNack(deliveryTag, false, false);
                return;
            }

            // 更新 Redis 结果
            String md5 = MD5Util.MD5Encode(success.getSecId() + Constants.SECKILL_ORDER_SALT, Constants.UTF_ENCODING);
            updateSeckillResult(resultKey, "SUCCESS", "秒杀成功", success.getSecId(), md5);

            // 标记消息已处理（幂等性）
            redisCache.setCacheObject(processedKey, "PROCESSED", 3600, TimeUnit.SECONDS);

            logger.info("秒杀成功 - seckillId: {}, userId: {}, successId: {}", 
                seckillId, userId, success.getSecId());

            channel.basicAck(deliveryTag, false);

        } catch (Exception e) {
            logger.error("处理秒杀消息异常 - seckillId: {}, userId: {}", 
                seckillId, userId, e.getMessage(), e);

            // 异常时恢复库存
            redisCache.luaIncrement(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
            updateSeckillResult(resultKey, "FAIL", "系统异常", null);

            try {
                // 根据业务需求决定是否重新入队
                // 这里选择不重新入队，避免死循环
                channel.basicNack(deliveryTag, false, false);
            } catch (IOException ioException) {
                logger.error("ACK 失败 - seckillId: {}, userId: {}", seckillId, userId, ioException);
            }
        }
    }

    /**
     * 更新秒杀结果到 Redis
     */
    private void updateSeckillResult(String resultKey, String status, String message, Long successId) {
        Map<String, Object> result = new HashMap<>(4);
        result.put("status", status);
        result.put("message", message);
        result.put("successId", successId);
        result.put("timestamp", System.currentTimeMillis());

        // 设置 5 分钟过期，给用户足够时间轮询
        redisCache.setCacheObject(resultKey, result, 300, TimeUnit.SECONDS);
    }

    /**
     * 更新秒杀结果到 Redis（带 MD5）
     */
    private void updateSeckillResult(String resultKey, String status, String message, Long successId, String md5) {
        Map<String, Object> result = new HashMap<>(5);
        result.put("status", status);
        result.put("message", message);
        result.put("successId", successId);
        result.put("md5", md5);
        result.put("timestamp", System.currentTimeMillis());

        // 设置 5 分钟过期，给用户足够时间轮询
        redisCache.setCacheObject(resultKey, result, 300, TimeUnit.SECONDS);
    }
}
