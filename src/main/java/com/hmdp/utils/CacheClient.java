package com.hmdp.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

@Component
@Slf4j
public class CacheClient {
    // 线程池
    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);

    private final StringRedisTemplate stringRedisTemplate;
    private final RedissonClient redissonClient;

    public CacheClient(StringRedisTemplate stringRedisTemplate, RedissonClient redissonClient) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.redissonClient = redissonClient;
    }

    /**
     * 将任意java对象序列化为json并以string类型存储在指定key下，并且可以设置TTL时间
     */
    public void set(String key, Object value, Long expireTime, TimeUnit timeUnit){
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value),expireTime, timeUnit);
    }

    /**
     * Redisson watchdog mutex + bounded retry strategy for shop cache rebuild.
     */
    public <R, ID> R queryWithRedissonMutex(
            String keyPrefix,
            ID id,
            Class<R> type,
            Function<ID, R> dbFailBack,
            Long time,
            TimeUnit timeUnit,
            String lockKeyPrefix,
            long lockWaitTimeoutMs,
            long retryTimeoutMs,
            long retrySleepMs,
            long nullTtl,
            TimeUnit nullTtlUnit,
            long maxJitterMinutes
    ) {
        String key = keyPrefix + id;
        String rJson = stringRedisTemplate.opsForValue().get(key);
        if (StrUtil.isNotBlank(rJson)) {
            // 非空字符串
            return JSONUtil.toBean(rJson, type);
        }
        if (rJson != null && rJson.isEmpty()) {
            // “”空字符串，空值缓存防止缓存穿透
            return null;
        }

        // rJson为null的情况，缓存不存在-->重建缓存
        RLock lock = redissonClient.getLock(lockKeyPrefix + id);
        boolean locked = false;
        try {
            locked = lock.tryLock(lockWaitTimeoutMs, TimeUnit.MILLISECONDS);
            if (locked) {
                try {
                    // 双检缓存是否仍然空
                    String cacheAfterLock = stringRedisTemplate.opsForValue().get(key);
                    if (StrUtil.isNotBlank(cacheAfterLock)) {
                        return JSONUtil.toBean(cacheAfterLock, type);
                    }
                    if (cacheAfterLock != null && cacheAfterLock.isEmpty()) {
                        return null;
                    }

                    // 获得锁，且当前缓存仍未null
                    R dbR = dbFailBack.apply(id);
                    if (dbR == null) {
                        // 查询对象在数据库也不存在，缓存穿透-->缓存空对象""
                        stringRedisTemplate.opsForValue().set(key, "", nullTtl, nullTtlUnit);
                        return null;
                    }
                    // 得到数据库的查询对象，重建缓存
                    long baseSeconds = timeUnit.toSeconds(time);
                    long jitterSeconds = ThreadLocalRandom.current().nextLong(maxJitterMinutes * 60 + 1);
                    stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(dbR), baseSeconds + jitterSeconds, TimeUnit.SECONDS);
                    return dbR;
                } finally {
                    if (lock.isHeldByCurrentThread()) {
                        lock.unlock();
                    }
                }
            }

            // 没有得到锁
            long deadline = System.currentTimeMillis() + retryTimeoutMs;
            while (System.currentTimeMillis() < deadline) {
                try {
                    Thread.sleep(retrySleepMs);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new ShopCacheException("商铺查询中断，请稍后重试");
                }
                String retryJson = null;
                try {
                    retryJson = stringRedisTemplate.opsForValue().get(key);
                } catch (Exception e) {
                    log.warn("重试读取Redis异常，shopId:{}", id, e);
                    continue; // Redis异常时跳过本次重试，而非中断
                }
                if (StrUtil.isNotBlank(retryJson)) {
                    return JSONUtil.toBean(retryJson, type);
                }
                if (retryJson != null && retryJson.isEmpty()) {
                    return null;
                }
            }
            // 阈值时间内，没有得到新的商铺信息缓存，返回失败错误
            throw new ShopCacheException("商铺加载中，请稍后！");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ShopCacheException("商铺查询中断，请稍后！");
        } finally {
            // 释放锁（仅当前线程持有锁时释放）
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
                log.info("释放分布式锁，merchantId:{}", id);
            }
        }
    }
}
