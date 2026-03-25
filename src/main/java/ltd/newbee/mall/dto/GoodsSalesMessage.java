package ltd.newbee.mall.dto;

import lombok.Data;

import java.io.Serializable;
@Data
public class GoodsSalesMessage implements Serializable {
    private static final long serialVersionUID = 1L;

    private Long goodsId;
    private Integer count;
    private Long orderId;

    public GoodsSalesMessage() {
    }

    public GoodsSalesMessage(Long goodsId, Integer count, Long orderId) {
        this.goodsId = goodsId;
        this.count = count;
        this.orderId = orderId;
    }
}


