package ltd.newbee.mall.service.impl;

import jakarta.annotation.Resource;
import ltd.newbee.mall.dao.NewBeeMallUserCouponRecordMapper;
import ltd.newbee.mall.entity.NewBeeMallUserCouponRecord;
import ltd.newbee.mall.service.NewBeeMallUserCouponRecordService;
import org.springframework.stereotype.Service;

@Service
public class NewBeeMallUserCouponRecordServiceImpl implements NewBeeMallUserCouponRecordService {

    @Resource
    private NewBeeMallUserCouponRecordMapper newBeeMallUserCouponRecordMapper;

    @Override
    public NewBeeMallUserCouponRecord getById(Long id) {
        return newBeeMallUserCouponRecordMapper.selectByPrimaryKey(id);
    }

    @Override
    public void update(NewBeeMallUserCouponRecord record) {
        newBeeMallUserCouponRecordMapper.updateByPrimaryKeySelective(record);
    }
}
