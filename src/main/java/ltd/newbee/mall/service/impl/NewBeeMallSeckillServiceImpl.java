package ltd.newbee.mall.service.impl;

import com.google.common.util.concurrent.RateLimiter;
import ltd.newbee.mall.common.Constants;
import ltd.newbee.mall.dto.SeckillMessage;
import ltd.newbee.mall.exception.NewBeeMallException;
import ltd.newbee.mall.common.SeckillStatusEnum;
import ltd.newbee.mall.common.ServiceResultEnum;
import ltd.newbee.mall.controller.vo.ExposerVO;
import ltd.newbee.mall.controller.vo.NewBeeMallSeckillGoodsVO;
import ltd.newbee.mall.controller.vo.SeckillSuccessVO;
import ltd.newbee.mall.dao.NewBeeMallGoodsMapper;
import ltd.newbee.mall.dao.NewBeeMallSeckillMapper;
import ltd.newbee.mall.dao.NewBeeMallSeckillSuccessMapper;
import ltd.newbee.mall.entity.NewBeeMallSeckill;
import ltd.newbee.mall.entity.NewBeeMallSeckillSuccess;
import ltd.newbee.mall.redis.RedisCache;
import ltd.newbee.mall.service.NewBeeMallSeckillService;
import ltd.newbee.mall.util.MD5Util;
import ltd.newbee.mall.util.PageQueryUtil;
import ltd.newbee.mall.util.PageResult;
import org.apache.commons.collections4.MapUtils;
import org.checkerframework.checker.units.qual.A;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.TimeUnit;

import static ltd.newbee.mall.common.Constants.SERVER_SALT;

@Service
public class NewBeeMallSeckillServiceImpl implements NewBeeMallSeckillService {

    private static final Logger logger = LoggerFactory.getLogger(NewBeeMallSeckillServiceImpl.class);

    // 使用令牌桶 RateLimiter 限流
    private static final RateLimiter RATE_LIMITER = RateLimiter.create(100);

    @Autowired
    private NewBeeMallSeckillMapper newBeeMallSeckillMapper;

    @Autowired
    private NewBeeMallSeckillSuccessMapper newBeeMallSeckillSuccessMapper;

    @Autowired
    private NewBeeMallGoodsMapper newBeeMallGoodsMapper;

    @Autowired
    private RedisCache redisCache;

    @Autowired
    private RabbitTemplate rabbitTemplate;

    @Override
    public PageResult getSeckillPage(PageQueryUtil pageUtil) {
        List<NewBeeMallSeckill> carousels = newBeeMallSeckillMapper.findSeckillList(pageUtil);
        int total = newBeeMallSeckillMapper.getTotalSeckills(pageUtil);
        return new PageResult(carousels, total, pageUtil.getLimit(), pageUtil.getPage());
    }

    @Override
    public boolean saveSeckill(NewBeeMallSeckill newBeeMallSeckill) {
        if (newBeeMallGoodsMapper.selectByPrimaryKey(newBeeMallSeckill.getGoodsId()) == null) {
            NewBeeMallException.fail(ServiceResultEnum.GOODS_NOT_EXIST.getResult());
        }
        return newBeeMallSeckillMapper.insertSelective(newBeeMallSeckill) > 0;
    }

    @Override
    public boolean updateSeckill(NewBeeMallSeckill newBeeMallSeckill) {
        if (newBeeMallGoodsMapper.selectByPrimaryKey(newBeeMallSeckill.getGoodsId()) == null) {
            NewBeeMallException.fail(ServiceResultEnum.GOODS_NOT_EXIST.getResult());
        }
        NewBeeMallSeckill temp = newBeeMallSeckillMapper.selectByPrimaryKey(newBeeMallSeckill.getSeckillId());
        if (temp == null) {
            NewBeeMallException.fail(ServiceResultEnum.DATA_NOT_EXIST.getResult());
        }
        newBeeMallSeckill.setUpdateTime(new Date());
        return newBeeMallSeckillMapper.updateByPrimaryKeySelective(newBeeMallSeckill) > 0;
    }

    @Override
    public NewBeeMallSeckill getSeckillById(Long id) {
        return newBeeMallSeckillMapper.selectByPrimaryKey(id);
    }

    @Override
    public boolean deleteSeckillById(Long id) {
        return newBeeMallSeckillMapper.deleteByPrimaryKey(id) > 0;
    }

    @Override
    public List<NewBeeMallSeckill> getHomeSeckillPage() {
        return newBeeMallSeckillMapper.findHomeSeckillList();
    }

    @Override
    public ExposerVO exposerUrl(Long seckillId) {
        //获取缓存信息
        NewBeeMallSeckillGoodsVO newBeeMallSeckillGoodsVO = redisCache.getCacheObject(Constants.SECKILL_GOODS_DETAIL + seckillId);
        Date startTime = newBeeMallSeckillGoodsVO.getSeckillBegin();
        Date endTime = newBeeMallSeckillGoodsVO.getSeckillEnd();
        //获取系统当前时间
        Date nowTime = new Date();
        //判断是否在秒杀时间之内
        if (nowTime.before(startTime)){
            return ExposerVO.notStart(seckillId,nowTime.getTime(),startTime.getTime(),endTime.getTime());
        }
        if (nowTime.after(endTime)){
            return ExposerVO.ended(seckillId);
        }
        //检查库存
        Integer stock = redisCache.getCacheObject(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
        if (stock == null || stock < 0){
            return ExposerVO.soldOut(seckillId);
        }
        //生成动态令牌
        String randomKey = UUID.randomUUID().toString().replace("-", "");
        String token = generateToken(seckillId, randomKey);
        //将令牌存入 Redis，时效 5 分钟
        String tokenKey = bulidTokenKey(seckillId, randomKey);
        redisCache.setCacheObject(tokenKey, token, 300, TimeUnit.SECONDS);

        //返回成功信息和令牌信息（返回纯 randomKey，不要返回 tokenKey）
        return ExposerVO.success(seckillId, token, randomKey);
    }

    /**
     * 生成动态令牌
     * @param seckillId 秒杀 ID
     * @param randomKey 随机 key
     * @return MD5 加密后的令牌
     */
    private String generateToken(Long seckillId, String randomKey) {
        String raw = seckillId + "_" + randomKey + "_" + SERVER_SALT;
        return MD5Util.MD5Encode(raw,Constants.UTF_ENCODING);
    }
    /**
     * 构建令牌的 Redis 存储键
     * @param seckillId 秒杀 ID
     * @param randomKey 随机 key
     * @return Redis 键名
     */
    private String bulidTokenKey(Long seckillId, String randomKey) {
        return Constants.SECKILL_TOKEN_PREFIX + seckillId + ":" + randomKey;
    }

    @Override
    public SeckillSuccessVO executeSeckill(Long seckillId, Long userId) {

        //判断是否能在500毫秒之内得到令牌，如果不能则立即返回false，不会阻塞程序
        if(!RATE_LIMITER.tryAcquire(500,TimeUnit.MILLISECONDS)){
            throw new NewBeeMallException("秒杀失败！");
        }
        //获取商品信息，校验是否存在
        NewBeeMallSeckill newBeeMallSeckill = redisCache.getCacheObject(Constants.SECKILL_KEY + seckillId);
        if (newBeeMallSeckill == null){
            newBeeMallSeckill = newBeeMallSeckillMapper.selectByPrimaryKey(seckillId);
            if (newBeeMallSeckill == null){
                throw new NewBeeMallException("秒杀商品不存在！");
            }
            redisCache.setCacheObject(Constants.SECKILL_KEY + seckillId , newBeeMallSeckill , 24 , TimeUnit.HOURS );
        }
        //校验时间
        Date now = new Date();
        long nowTime = now.getTime();
        long beginTime = newBeeMallSeckill.getSeckillBegin().getTime();
        long endTime = newBeeMallSeckill.getSeckillEnd().getTime();
        if (nowTime < beginTime) {
            throw new NewBeeMallException("秒杀未开启");
        } else if (nowTime > endTime) {
            throw new NewBeeMallException("秒杀已结束");
        }
        //校验是否重复购买
        if (redisCache.containsCacheSet(Constants.SECKILL_SUCCESS_USER_ID+seckillId,userId)){
            throw new NewBeeMallException("您已购买过此秒杀商品，请勿重复购买！");
        }
        //更新秒杀商品虚拟库存
        Long stock = redisCache.luaDecrement(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
        if (stock < 0){
            throw new NewBeeMallException("秒杀商品已售空");
        }
        //创建秒杀消息并且发送到 MQ
        SeckillMessage message =new SeckillMessage(seckillId , userId);

        //将秒杀信息存入到Redis，用于后续查询结果（设置过期时间）
        String resultKey = Constants.SECKILL_RESULT_KEY + seckillId + ":" + userId;
        Map<String,Object> queueingResult = new HashMap<>(4);
        queueingResult.put("status","QUEUEING");
        queueingResult.put("message","正在排队中...");
        queueingResult.put("timestamp",System.currentTimeMillis());
        redisCache.setCacheObject(resultKey,queueingResult,300,TimeUnit.SECONDS);

        try {
            rabbitTemplate.convertAndSend(
                    Constants.SECKILL_EXCHANGE,
                    Constants.SECKILL_ROUTING_KEY,
                    message
            );
            logger.info("秒杀消息发送成功 - seckillId: {}, userId: {}, messageId: {}",
                    seckillId, userId, message.getMessageId());
        } catch (Exception e) {
            logger.error("秒杀消息发送失败 - seckillId: {}, userId: {}", seckillId, userId, e);
            // 如果发送失败，恢复库存
            redisCache.increment(Constants.SECKILL_GOODS_STOCK_KEY + seckillId);
            redisCache.deleteObject(resultKey);
            throw new NewBeeMallException("秒杀队列发送失败，请稍后重试");
        }
        // 【返回】立即返回排队成功，前端轮询结果
        SeckillSuccessVO seckillSuccessVO = new SeckillSuccessVO();
        seckillSuccessVO.setSeckillSuccessId(-1L); // 临时 ID，表示还未生成
        seckillSuccessVO.setMd5("QUEUEING"); // 排队中标识
        return seckillSuccessVO;
    }

}
