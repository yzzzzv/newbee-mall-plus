package ltd.newbee.mall.service;

import ltd.newbee.mall.controller.vo.NewBeeMallGoodsDetailVO;
import ltd.newbee.mall.dto.GoodsSalesMessage;

import java.util.List;
import java.util.Map;

public interface NewBeeMallGoodsSalesService {
    void updateGoodsSales(Long goodsId, Integer count, Long orderId);

    void updateGoodsSalesByMQ(GoodsSalesMessage message);

    List<NewBeeMallGoodsDetailVO> getSalesRank(Integer rankType, Integer limit);

    Map<String, Object> getSalesRankInfo(Integer rankType, Integer limit);

    Long getGoodsRank(Long goodsId, Integer rankType);
}
