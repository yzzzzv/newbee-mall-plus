package ltd.newbee.mall.controller.mall;

import ltd.newbee.mall.controller.vo.NewBeeMallGoodsDetailVO;
import ltd.newbee.mall.service.NewBeeMallGoodsSalesService;
import ltd.newbee.mall.util.Result;
import ltd.newbee.mall.util.ResultGenerator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class GoodsSalesController {
    @Autowired
    private NewBeeMallGoodsSalesService newBeeMallGoodsSalesService;

    @GetMapping("/goods/sales/rank")
    public Result<List<NewBeeMallGoodsDetailVO>> getSalesRank(
            @RequestParam(defaultValue = "4") Integer rankType,
            @RequestParam(defaultValue = "10")Integer limit
    ){
        if (limit>100){
            limit=100;
        }
        List<NewBeeMallGoodsDetailVO> rankList = newBeeMallGoodsSalesService.getSalesRank(rankType,limit);
        return ResultGenerator.genSuccessResult(rankList);
    }

    @GetMapping("/goods/sales/rank/info")
    public Result<Map<String,Object>>getSalesRankInfo(
            @RequestParam(defaultValue = "4") Integer rankType,
            @RequestParam(defaultValue = "10")Integer limit
    ){
       Map<String , Object>result = newBeeMallGoodsSalesService.getSalesRankInfo(rankType , limit);
        return ResultGenerator.genSuccessResult(result);
    }

    @GetMapping("/goods/sales/rank/{goodsId}")
    public Result<Map<String , Long>>getGoodsRank(@PathVariable Long goodsId){
        Map<String , Long> result = new HashMap<>();
        result.put("dailyRank", newBeeMallGoodsSalesService.getGoodsRank(goodsId, 1));
        result.put("weeklyRank", newBeeMallGoodsSalesService.getGoodsRank(goodsId, 2));
        result.put("monthlyRank", newBeeMallGoodsSalesService.getGoodsRank(goodsId, 3));
        result.put("totalRank", newBeeMallGoodsSalesService.getGoodsRank(goodsId, 4));
        return ResultGenerator.genSuccessResult(result);
    }
}
