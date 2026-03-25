package ltd.newbee.mall.entity;

import lombok.Data;

import java.util.Date;
@Data
public class NewBeeMallGoodsSales {

    private Long goodsId;
    private Integer totalSales;
    private Integer monthlySales;
    private Integer weeklySales;
    private Integer dailySales;
    private Date updateTime;

}
