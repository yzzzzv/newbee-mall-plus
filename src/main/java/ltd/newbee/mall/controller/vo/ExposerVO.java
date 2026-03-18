package ltd.newbee.mall.controller.vo;


import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import ltd.newbee.mall.common.SeckillStatusEnum;

import java.io.Serializable;

/**
 * 秒杀服务接口地址暴露类
 */
@Data
@AllArgsConstructor
@NoArgsConstructor
public class ExposerVO implements Serializable {

    private static final long serialVersionUID = -7615136662052646516L;
    
    // 秒杀状态 enum
    private SeckillStatusEnum seckillStatusEnum;

    // 动态令牌（替代原来的 md5）
    private String token;
    
    // 随机 key，用于生成令牌
    private String randomKey;

    // id
    private long seckillId;

    // 系统当前时间（毫秒）
    private long now;

    // 开启时间
    private long start;

    // 结束时间
    private long end;

    /**
     * 秒杀开启，返回令牌和随机 key
     */
    public ExposerVO(SeckillStatusEnum seckillStatusEnum, String token, String randomKey, long seckillId) {
        this.seckillStatusEnum = seckillStatusEnum;
        this.token = token;
        this.randomKey = randomKey;
        this.seckillId = seckillId;
    }

    /**
     * 秒杀未开始或已结束，返回时间信息
     */
    public ExposerVO(SeckillStatusEnum seckillStatusEnum, long seckillId, long now, long start, long end) {
        this.seckillStatusEnum = seckillStatusEnum;
        this.seckillId = seckillId;
        this.now = now;
        this.start = start;
        this.end = end;
    }

    /**
     * 秒杀商品售罄，只返回状态和 ID
     */
    public ExposerVO(SeckillStatusEnum seckillStatusEnum, long seckillId) {
        this.seckillStatusEnum = seckillStatusEnum;
        this.seckillId = seckillId;
    }

    /**
     * 静态工厂方法：秒杀成功，可访问
     */
    public static ExposerVO success(Long seckillId, String token, String randomKey) {
        return new ExposerVO(SeckillStatusEnum.START, token, randomKey, seckillId);
    }

    /**
     * 静态工厂方法：秒杀未开始
     */
    public static ExposerVO notStart(Long seckillId, Long now, Long start, Long end) {
        return new ExposerVO(SeckillStatusEnum.NOT_START, seckillId, now, start, end);
    }

    /**
     * 静态工厂方法：秒杀已结束
     */
    public static ExposerVO ended(Long seckillId) {
        return new ExposerVO(SeckillStatusEnum.NOT_START, seckillId);
    }

    /**
     * 静态工厂方法：库存不足
     */
    public static ExposerVO soldOut(Long seckillId) {
        return new ExposerVO(SeckillStatusEnum.STARTED_SHORTAGE_STOCK, seckillId);
    }
}
