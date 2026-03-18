package ltd.newbee.mall.dao;

import ltd.newbee.mall.entity.NewBeeMallSeckillSuccess;
import org.apache.ibatis.annotations.Param;

public interface NewBeeMallSeckillSuccessMapper {
    int deleteByPrimaryKey(Integer secId);

    int insert(NewBeeMallSeckillSuccess record);

    int insertSelective(NewBeeMallSeckillSuccess record);

    NewBeeMallSeckillSuccess selectByPrimaryKey(Long secId);

    int updateByPrimaryKeySelective(NewBeeMallSeckillSuccess record);

    int updateByPrimaryKey(NewBeeMallSeckillSuccess record);

    /**
     * 根据用户 ID 和秒杀 ID 查询秒杀成功记录
     * @param userId 用户 ID
     * @param seckillId 秒杀 ID
     * @return 秒杀成功记录
     */
    NewBeeMallSeckillSuccess getSeckillSuccessByUserIdAndSeckillId(@Param("userId") Long userId,
                                                                      @Param("seckillId") Long seckillId);

}
