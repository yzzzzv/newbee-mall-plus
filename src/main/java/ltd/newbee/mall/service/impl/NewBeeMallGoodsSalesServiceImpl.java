package ltd.newbee.mall.service.impl;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.controller.vo.NewBeeMallGoodsDetailVO;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.dto.GoodsSalesMessage;
import ltd.newbee.mall.entity.NewBeeMallGoods;
import ltd.newbee.mall.entity.NewBeeMallGoodsSales;
import ltd.newbee.mall.service.NewBeeMallGoodsSalesService;
import ltd.newbee.mall.util.BeanUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class NewBeeMallGoodsSalesServiceImpl implements NewBeeMallGoodsSalesService {
    private static final Logger logger = LoggerFactory.getLogger(NewBeeMallGoodsSalesServiceImpl.class);

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;
    @Autowired
    private NewBeeMallGoodsMapper goodsMapper;
    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Override
    public void updateGoodsSales(Long goodsId , Integer count , Long orderId){
        GoodsSalesMessage message =new GoodsSalesMessage(goodsId , count , orderId);
        rabbitTemplate.convertAndSend(
                Constants.GOODS_SALES_UPDATE_EXCHANGE,
                Constants.GOODS_SALES_UPDATE_ROUTING_KEY,
                message
        );
    }

    @Override
    public void updateGoodsSalesByMQ(GoodsSalesMessage message) {
        Long goodsId = message.getGoodsId();
        Integer count = message.getCount();

        String dataKey = getDateKey();
        redisTemplate.opsForZSet().incrementScore(Constants.SALES_RANK_DAILY_KEY + dataKey , goodsId , count);
        redisTemplate.opsForZSet().incrementScore(Constants.SALES_RANK_WEEKLY_KEY + getWeekKey() , goodsId , count);
        redisTemplate.opsForZSet().incrementScore(Constants.SALES_RANK_MONTHLY_KEY + getMonthKey() , goodsId , count);
        redisTemplate.opsForZSet().incrementScore(Constants.SALES_RANK_TOTAL_KEY , goodsId , count);
        logger.debug("Redis 销量榜更新成功 - goodsId: {}", goodsId);
    }

    @Override
    public List<NewBeeMallGoodsDetailVO> getSalesRank(Integer rankType, Integer limit) {
       String rankKey = getRankKey(rankType);
        Set<ZSetOperations.TypedTuple<Object>> typedScores = redisTemplate.opsForZSet().reverseRangeWithScores(rankKey, 0, limit - 1);

        if (CollectionUtils.isEmpty(typedScores)){
            return new ArrayList<>();
        }

        List<Long> goodIds = typedScores.stream().
                map(tuple  -> Long.parseLong(tuple.getValue().toString())).
                collect(Collectors.toList());

        List<NewBeeMallGoods> goodsList = goodsMapper.selectByPrimaryKeys(goodIds);
        if (CollectionUtils.isEmpty(goodsList)){
            return new ArrayList<>();
        }

        Map<Long, NewBeeMallGoods> goodsMap = goodsList.stream().
                collect(Collectors.toMap(NewBeeMallGoods::getGoodsId, Function.identity()));

        List<NewBeeMallGoodsDetailVO> result =new ArrayList<>();
        int rank = 1;
        for (Long goodsId : goodIds){
            NewBeeMallGoods goods = goodsMap.get(goodsId);
            if (goods != null){
                NewBeeMallGoodsDetailVO vo = new NewBeeMallGoodsDetailVO();
                BeanUtils.copyProperties(goods,vo);
                vo.setRank(rank++);
                result.add(vo);
            }
        }
        return result;
    }

    @Override
    public Map<String, Object> getSalesRankInfo(Integer rankType, Integer limit) {
        Map<String, Object> result = new HashMap<>();
        result.put("rankType", rankType);
        result.put("rankTypeName", getRankTypeName(rankType));
        result.put("updateTime", new Date());

        List<NewBeeMallGoodsDetailVO> rankList = getSalesRank(rankType, limit);
        result.put("goodsList", rankList);
        result.put("totalCount", rankList.size());

        return result;

    }

    @Override
    public Long getGoodsRank(Long goodsId, Integer rankType) {
        if (goodsId==null || rankType==null){
            return -1L;
        }
        String rankKey = getRankKey(rankType);
        Long rank = redisTemplate.opsForZSet().reverseRank(rankKey, goodsId.toString());
        return rank != null? rank + 1 : -1L;
    }

    private String getRankKey(Integer rankType) {
        switch (rankType) {
            case 1: return Constants.SALES_RANK_DAILY_KEY + getDateKey();
            case 2: return Constants.SALES_RANK_WEEKLY_KEY + getWeekKey();
            case 3: return Constants.SALES_RANK_MONTHLY_KEY + getMonthKey();
            case 4: return Constants.SALES_RANK_TOTAL_KEY;
            default: return Constants.SALES_RANK_TOTAL_KEY;
    }
}
    private String getDateKey() {
        return new SimpleDateFormat("yyyyMMdd").format(new Date());
    }

    private String getWeekKey() {
        Calendar calendar = Calendar.getInstance();
        int week = calendar.get(Calendar.WEEK_OF_YEAR);
        return calendar.get(Calendar.YEAR) + "W" + String.format("%02d", week);
    }

    private String getMonthKey() {
        return new SimpleDateFormat("yyyyMM").format(new Date());
    }

    private String getRankTypeName(Integer rankType) {
        switch (rankType) {
            case 1: return "日榜";
            case 2: return "周榜";
            case 3: return "月榜";
            case 4: return "总榜";
            default: return "总榜";
        }
    }
}
