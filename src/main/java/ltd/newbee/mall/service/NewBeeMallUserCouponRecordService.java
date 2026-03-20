package ltd.newbee.mall.service;

import ltd.newbee.mall.entity.NewBeeMallUserCouponRecord;

public interface NewBeeMallUserCouponRecordService {
    NewBeeMallUserCouponRecord getById(Long couponUserId);

    void update(NewBeeMallUserCouponRecord couponUser);
}
