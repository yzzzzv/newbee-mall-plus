package ltd.newbee.mall.mq.consumer;

import com.rabbitmq.client.Channel;
import lombok.RequiredArgsConstructor;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.dto.GoodsSalesMessage;
import ltd.newbee.mall.redis.RedisCache;
import ltd.newbee.mall.service.NewBeeMallGoodsSalesService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.Exchange;
import org.springframework.amqp.rabbit.annotation.Queue;
import org.springframework.amqp.rabbit.annotation.QueueBinding;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.concurrent.TimeUnit;

@Component
@RequiredArgsConstructor
public class GoodsSalesMessageConsumer {
    
    private static final Logger logger = LoggerFactory.getLogger(GoodsSalesMessageConsumer.class);
    
    private final NewBeeMallGoodsSalesService goodsSalesService;
    private final RedisCache redisCache;
    
    @RabbitListener(bindings = @QueueBinding(
        value = @Queue(value = Constants.GOODS_SALES_UPDATE_QUEUE, durable = "true"),
        exchange = @Exchange(value = Constants.GOODS_SALES_UPDATE_EXCHANGE, type = "direct"),
        key = Constants.GOODS_SALES_UPDATE_ROUTING_KEY
    ))
    public void consumeGoodsSalesMessage(GoodsSalesMessage message, Channel channel,
                                         @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws IOException {
        logger.info("收到商品销量更新消息 - goodsId: {}, count: {}, orderId: {}",
            message.getGoodsId(), message.getCount(), message.getOrderId());
        
        try {
            String processedKey = "goods:sales:processed:" + message.getOrderId() + ":" + message.getGoodsId();
            if (redisCache.getCacheObject(processedKey) != null) {
                logger.warn("销量更新消息已处理，跳过 - orderId: {}, goodsId: {}", 
                    message.getOrderId(), message.getGoodsId());
                channel.basicAck(deliveryTag, false);
                return;
            }
            
            goodsSalesService.updateGoodsSalesByMQ(message);
            
            redisCache.setCacheObject(processedKey, "PROCESSED", 3600 , TimeUnit.SECONDS);
            
            channel.basicAck(deliveryTag, false);
            logger.info("商品销量更新成功 - goodsId: {}", message.getGoodsId());
            
        } catch (Exception e) {
            logger.error("处理商品销量更新消息异常 - goodsId: {}", 
                message.getGoodsId(), e);
            channel.basicNack(deliveryTag, false, false);
        }
    }
}
