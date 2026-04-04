package com.hmdp.utils;

public class RedisConstants {
    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L;

    /** JWT 黑名单，key 后接 jti */
    public static final String JWT_BLACKLIST_KEY = "jwt:blacklist:";

    public static final Long CACHE_NULL_TTL = 2L;

    // 缓存商铺的ttl，30mins
    public static final Long CACHE_SHOP_TTL = 30L;
    // 缓存商铺的key前缀
    public static final String CACHE_SHOP_KEY = "cache:shop:";
    // 缓存商铺空值的ttl，1min
    public static final Long CACHE_SHOP_NULL_TTL = 1L;
    // 商铺ttl的分散阈值【30+ （0~3）】mins
    public static final Long CACHE_SHOP_JITTER_MAX_MINUTES = 3L;
    // 循环重试查询商铺缓存信息的阈值时间，1000ms
    public static final Long CACHE_SHOP_RETRY_TIMEOUT_MS = 1000L;
    // 循环重试时，每次的休眠时间，100ms
    public static final Long CACHE_SHOP_RETRY_SLEEP_MS = 100L;
    // 延迟双删时，第二次删除缓存的延迟时间，1000ms
    public static final Long CACHE_SHOP_DELAY_DELETE_MS = 1000L;
    // 延迟双删检测到缓存存在，检测是否是最新缓存的窗口时间，1500ms
    public static final Long CACHE_SHOP_FRESH_WINDOW_MS = 1500L;

    public static final String CACHE_SHOPTYPE_KEY = "cache:shoptype";
    public static final Long CACHE_SHOPTYPE_TTL = 120L;

    public static final String LOCK_SHOP_KEY = "lock:shop:";
    public static final Long LOCK_SHOP_TTL = 10L;

    public static final String SECKILL_STOCK_KEY = "seckill:stock:";
    public static final String SECKILL_ORDER_KEY = "seckill:order:";
    public static final String BLOG_LIKED_KEY = "blog:liked:";
    public static final Long BLOG_LIKES_END = 4L;
    public static final Long BLOG_LIKES_START = 0L;
    public static final String FEED_KEY = "feed:";
    public static final String SHOP_GEO_KEY = "shop:geo:";
    public static final String USER_SIGN_KEY = "sign:";
    public static final String SECKILL_VOUCHER = "seckill:voucher";
    public static final String FOLLOW_KEY = "follow:";

}
