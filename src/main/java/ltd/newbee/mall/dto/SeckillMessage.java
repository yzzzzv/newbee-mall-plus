package ltd.newbee.mall.dto;
import java.io.Serializable;
import java.util.Date;
import lombok.Data;
/**
 * 秒杀消息 DTO
 */
@Data
public class SeckillMessage implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * 秒杀 ID
     */
    private Long seckillId;

    /**
     * 用户 ID
     */
    private Long userId;

    /**
     * 秒杀时间
     */
    private Date seckillTime;

    /**
     * 消息唯一标识（用于去重）
     */
    private String messageId;

    public SeckillMessage() {
    }

    public SeckillMessage(Long seckillId, Long userId) {
        this.seckillId = seckillId;
        this.userId = userId;
        this.seckillTime = new Date();
        this.messageId = "seckill_" + seckillId + "_" + userId + "_" + System.currentTimeMillis();
    }
}

