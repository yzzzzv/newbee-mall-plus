package ltd.newbee.mall.dto;


import java.io.Serializable;
import java.util.Date;
import java.util.List;
import lombok.Data;

/**
 * 订单创建消息 DTO
 */
@Data
public class OrderMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 购物车项 ID 列表
     */
    private List<Long> cartItemIds;

    /**
     * 优惠券 ID（可选）
     */
    private Long couponUserId;

    /**
     * 消息唯一标识（用于去重）
     */
    private String messageId;

    /**
     * 创建时间
     */
    private Date createTime;

    public OrderMessage() {
    }

    public OrderMessage(Long userId, List<Long> cartItemIds, Long couponUserId) {
        this.userId = userId;
        this.cartItemIds = cartItemIds;
        this.couponUserId = couponUserId;
        this.createTime = new Date();
        this.messageId = "order_" + userId + "_" + System.currentTimeMillis();
    }
}

