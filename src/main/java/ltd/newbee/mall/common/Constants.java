/**
 * 严肃声明：
 * 开源版本请务必保留此注释头信息，若删除我方将保留所有法律责任追究！
 * 本系统已申请软件著作权，受国家版权局知识产权以及国家计算机软件著作权保护！
 * 可正常分享和学习源码，不得用于违法犯罪活动，违者必究！
 * Copyright (c) 2019-2020 十三 all rights reserved.
 * 版权所有，侵权必究！
 */
package ltd.newbee.mall.common;

/**
 * @author 13
 * @qq交流群 791509631
 * @email 2449207463@qq.com
 * @link https://github.com/newbee-ltd
 * @apiNote 常量配置
 */
public class Constants {

    /**
     * 首页轮播图数量(可根据自身需求修改)
     */
    public final static int INDEX_CAROUSEL_NUMBER = 5;

    /**
     * 首页一级分类的最大数量
     */
    public final static int INDEX_CATEGORY_NUMBER = 10;

    /**
     * 搜索页一级分类的最大数量
     */
    public final static int SEARCH_CATEGORY_NUMBER = 8;

    /**
     * 首页热卖商品数量
     */
    public final static int INDEX_GOODS_HOT_NUMBER = 4;
    /**
     * 首页新品数量
     */
    public final static int INDEX_GOODS_NEW_NUMBER = 5;
    /**
     * 首页推荐商品数量
     */
    public final static int INDEX_GOODS_RECOMMOND_NUMBER = 10;

    /**
     * 购物车中商品的最大数量(可根据自身需求修改)
     */
    public final static int SHOPPING_CART_ITEM_TOTAL_NUMBER = 13;

    /**
     * 购物车中单个商品的最大购买数量(可根据自身需求修改)
     */
    public final static int SHOPPING_CART_ITEM_LIMIT_NUMBER = 5;

    /**
     * 验证码key
     */
    public final static String MALL_VERIFY_CODE_KEY = "mallVerifyCode";

    /**
     * session中user的key
     */
    public final static String MALL_USER_SESSION_KEY = "newBeeMallUser";

    /**
     * 搜索分页的默认条数(每页10条)
     */
    public final static int GOODS_SEARCH_PAGE_LIMIT = 10;

    /**
     * 我的订单列表分页的默认条数(每页3条)
     */
    public final static int MY_ORDERS_PAGE_LIMIT = 3;
    /**
     * 我的优惠卷列表分页的默认条数(每页10条)
     */
    public final static int MY_COUPONS_LIMIT = 10;

    /**
     * 商品上架状态
     */
    public final static int SELL_STATUS_UP = 0;
    /**
     * 商品下架状态
     */
    public final static int SELL_STATUS_DOWN = 1;

    /**
     * 字符编码
     */
    public static final String UTF_ENCODING = "UTF-8";
    
    /**
     * Redis 相关常量
     */
    public static final String REDIS_KEY_PREFIX = "newbee_mall_plus:";
    
    /**
     * 秒杀相关盐值
     */
    public static final String SERVER_SALT = "newbee_mall_plus_server_salt";

    /**
     * 秒杀相关 Redis Key
     */
    public static final String SECKILL_KEY = "seckill:";
    public static final String SECKILL_GOODS_STOCK_KEY = "seckill:stock:";
    public static final String SECKILL_RESULT_KEY = "seckill:result:";
    public static final String SECKILL_PROCESSED_KEY = "seckill:processed:";
    public static final String SECKILL_ORDER_SALT = "newbee_mall_plus_seckill";
    public static final String SECKILL_GOODS_DETAIL = "seckill:goods:";
    public static final String SECKILL_GOODS_LIST = "seckill:goods:list";
    public static final String SECKILL_SUCCESS_USER_ID = "seckill:success:userId:";
    public static final String SECKILL_TOKEN_PREFIX = "seckill:token:";
    
    /**
     * 秒杀队列相关常量
     */
    public static final String SECKILL_QUEUE = "seckill.queue";
    public static final String SECKILL_EXCHANGE = "seckill.exchange";
    public static final String SECKILL_ROUTING_KEY = "seckill.routing.key";
    
    /**
     * 订单创建相关常量
     */
    public static final String ORDER_CREATE_EXCHANGE = "order.create.exchange";
    public static final String ORDER_CREATE_QUEUE = "order.create.queue";
    public static final String ORDER_CREATE_ROUTING_KEY = "order.create.key";
    public static final String ORDER_CART_DATA_KEY = "order:cart:data:";
    public static final String ORDER_CREATE_RESULT_KEY = "order:create:result:";
    public static final String ORDER_PROCESSED_KEY = "order:processed:";
    
    // 商品销量排行榜相关常量
    public static final String SALES_RANK_DAILY_KEY = "newbee:mall:sales:daily:";
    public static final String SALES_RANK_WEEKLY_KEY = "newbee:mall:sales:weekly:";
    public static final String SALES_RANK_MONTHLY_KEY = "newbee:mall:sales:monthly:";
    public static final String SALES_RANK_TOTAL_KEY = "newbee:mall:sales:total";
    
    // RabbitMQ 商品销量更新相关
    public static final String GOODS_SALES_UPDATE_EXCHANGE = "goods.sales.update.exchange";
    public static final String GOODS_SALES_UPDATE_QUEUE = "goods.sales.update.queue";
    public static final String GOODS_SALES_UPDATE_ROUTING_KEY = "goods.sales.update.key";

}
