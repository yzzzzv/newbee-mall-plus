package ltd.newbee.mall.entity;

import lombok.Data;

import java.util.Date;
@Data
public class NewBeeMallSeckill {
    private Long seckillId;

    private Long goodsId;

    private Integer seckillPrice;

    private Integer seckillNum;

    private Boolean seckillStatus;

    private Date seckillBegin;

    private Date seckillEnd;

    private Integer seckillRank;

    private Date createTime;

    private Date updateTime;

    private Boolean isDeleted;

    //新增
    private Integer seckillSurplus ;//秒杀剩余库存


}
