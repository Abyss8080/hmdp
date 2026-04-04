package com.hmdp.utils;

public class RedisConstants {
    public static final String LOGIN_CODE_KEY = "login:code:";
    public static final Long LOGIN_CODE_TTL = 2L;

    /** JWT 黑名单，key 后接 jti */
    public static final String JWT_BLACKLIST_KEY = "jwt:blacklist:";

    public static final Long CACHE_NULL_TTL = 2L;
    public static final Long CACHE_NULL_TTL_SECONDS = 60L;
    public static final Long CACHE_NULL_TTL_JITTER_SECONDS = 30L;

    public static final Long CACHE_SHOP_TTL = 30L;
    public static final Long CACHE_SHOP_TTL_JITTER = 3L;
    public static final String CACHE_SHOP_KEY = "cache:shop:";

    public static final String CACHE_SHOPTYPE_KEY = "cache:shoptype";
    public static final Long CACHE_SHOPTYPE_TTL = 120L;

    public static final String LOCK_SHOP_KEY = "lock:shop:";
    public static final Long LOCK_SHOP_TTL = 10L;
    public static final Long SHOP_CACHE_RETRY_TIMEOUT_MILLIS = 1000L;
    public static final Long SHOP_CACHE_RETRY_SLEEP_MILLIS = 100L;
    public static final Long SHOP_DELAY_DELETE_MILLIS = 1000L;
    public static final Long SHOP_UPDATE_TIME_WINDOW_MILLIS = 1500L;
    public static final Integer SHOP_DELAY_DELETE_EXECUTOR_SIZE = 2;
    public static final Integer SHOP_CACHE_DELETE_MAX_RETRY = 3;
    public static final Long SHOP_CACHE_DELETE_RETRY_BASE_SLEEP_MILLIS = 50L;
    public static final Long SHOP_DELAY_DELETE_SHUTDOWN_TIMEOUT_SECONDS = 5L;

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
