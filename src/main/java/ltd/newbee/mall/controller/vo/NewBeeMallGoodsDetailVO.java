/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2020 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.controller.vo;

import lombok.Data;

import java.io.Serializable;
@Data
/**
 * 商品详情页VO
 */
public class NewBeeMallGoodsDetailVO implements Serializable {

    private static final long serialVersionUID = 2594416959967125918L;

    private Long goodsId;

    private String goodsName;

    private String goodsIntro;

    private String goodsCoverImg;

    private String[] goodsCarouselList;

    private Integer sellingPrice;

    private Integer originalPrice;

    private String goodsDetailContent;

    // ==================== 新增的宠物专属字段 ====================
    private String petType;       // 宠物类型 (e.g., dog, cat)

    private String petBreed;      // 宠物品种 (e.g., 泰迪, 英短)

    private Integer petAgeMonth;  // 宠物年龄(月)

    private Integer petGender;    // 宠物性别 (0-未知 1-公 2-母)

    private String petDescription; // 宠物描述


    /**
     * 排名
     */
    private Integer rank;

    /**
     * 销量
     */
    private Integer salesCount;

}
