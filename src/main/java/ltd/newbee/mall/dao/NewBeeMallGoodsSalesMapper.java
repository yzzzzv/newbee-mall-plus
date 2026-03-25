package ltd.newbee.mall.dao;

import ltd.newbee.mall.entity.NewBeeMallGoodsSales;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface NewBeeMallGoodsSalesMapper {
    int batchUpdateSales(@Param("salesList") List<NewBeeMallGoodsSales> salesList);

    int updateSales(@Param("goodsId") Long goodsId, @Param("count") Integer count);

    NewBeeMallGoodsSales selectByGoodsId(@Param("goodsId") Long goodsId);
}
