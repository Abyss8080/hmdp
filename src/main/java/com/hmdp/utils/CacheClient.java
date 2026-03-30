package com.hmdp.utils;

import cn.hutool.core.util.BooleanUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

@Component
@Slf4j
public class CacheClient {
    // 线程池
    private static final ExecutorService CACHE_REBUILD_EXECUTOR = Executors.newFixedThreadPool(10);

    private final StringRedisTemplate stringRedisTemplate;
    public CacheClient(StringRedisTemplate stringRedisTemplate) {
        this.stringRedisTemplate = stringRedisTemplate;
    }

    /**
     * 将任意java对象序列化为json并以string类型存储在指定key下，并且可以设置TTL时间
     */
    public void set(String key, Object value, Long expireTime, TimeUnit timeUnit){
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(value),expireTime, timeUnit);
    }

    /**
     * 将任意java对象序列化为json并以string类型存储在指定key下，并且可以设置逻辑过期时间，用于缓存击穿问题
     */
    public void setWithLogicExpired(String key, Object value,Long time, TimeUnit timeUnit){
        RedisData redisData = new RedisData();
        redisData.setData(value);
        redisData.setExpireTime(LocalDateTime.now().plusSeconds(timeUnit.toSeconds(time)));
        stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(redisData));
    }

    /**
     * 根据指定的key+id查询缓存，并反序列化为指定类型，利用缓存空值的方式解决缓存穿透问题
     */
    public <R,ID> R queryWithPassThrough(String keyPrefix, ID id, Class<R> type, Function<ID,R> dbFailBack ,Long time, TimeUnit timeUnit) {
        String rJson = stringRedisTemplate.opsForValue().get(keyPrefix + id);
        if (StrUtil.isNotBlank(rJson)) {
            // isNotBlank在非空字符串为true，其余(空字符串/null)为false
            return JSONUtil.toBean(rJson, type);
        } else if (rJson != null && rJson.isEmpty()) {
            return null;
        }

        R dbR = dbFailBack.apply(id);
        if (dbR == null) {
            stringRedisTemplate.opsForValue().set(keyPrefix + id, "", RedisConstants.CACHE_NULL_TTL, TimeUnit.MINUTES);
            return null;
        }
        this.set(keyPrefix + id, dbR, time, timeUnit);
        return dbR;
    }

    /**
     * 根据指定的key+id查询缓存，并反序列化为指定类型，利用逻辑过期的方式解决缓存击穿问题
     */
    public <R,ID> R queryWithLogicExpire(String keyPrefix, ID id, Class<R> type,Function<ID,R> dbFailBack, Long time, TimeUnit timeUnit,String lockKeyPrefix,Long lockTime, TimeUnit lockTimeUnit) {
        String rJson = stringRedisTemplate.opsForValue().get(keyPrefix + id);
        if (StrUtil.isNotBlank(rJson)) {
            // isNotBlank在非空字符串为true，其余(空字符串/null)为false
            return JSONUtil.toBean(rJson, type);
        } else if (rJson != null && rJson.isEmpty()) {
            return null;
        }
        // 缓存命中
        RedisData redisData = JSONUtil.toBean(rJson, RedisData.class);
        R r = JSONUtil.toBean((JSONObject) redisData.getData(),type);
        LocalDateTime expireTime = redisData.getExpireTime();
        if (expireTime.isAfter(LocalDateTime.now())) {
            // 逻辑未过期
            return r;
        }
        // 逻辑过期
        boolean flag = tryLock(lockKeyPrefix+id,lockTime,lockTimeUnit);
        if (flag) {
            // 获取锁成功,新建独立线程重建缓存
            CACHE_REBUILD_EXECUTOR.submit(() -> {
                try {
                    //重建缓存=查数据库+写入
                    R dbR = dbFailBack.apply(id);
                    this.setWithLogicExpired(keyPrefix+id,dbR,time,timeUnit);
                } catch (Exception e) {
                    throw new RuntimeException(e);
                } finally {
                    //释放互斥锁
                    unlock(lockKeyPrefix + id);
                }
            });
        }
        // 返回过期数据
        return r;
    }

    /**
     * 防止缓存击穿的根据id查询——互斥锁
     */
    public <R,ID> R queryWithMutex(String keyPrefix, ID id, Class<R> type,Function<ID,R> dbFailBack,Long time, TimeUnit timeUnit,String lockKeyPrefix,Long lockTime, TimeUnit lockTimeUnit) {
        String rJson = stringRedisTemplate.opsForValue().get(keyPrefix + id);
        if (StrUtil.isNotBlank(rJson)) {
            // isNotBlank在非空字符串为true，其余(空字符串/null)为false
            return JSONUtil.toBean(rJson, type);
        } else if (rJson != null && rJson.isEmpty()) {
            return null;
        }
        R r = null;
        try {
            boolean flag = tryLock(lockKeyPrefix + id,lockTime,lockTimeUnit);
            if (!flag) {
                // 休眠，休眠结束再次查询
                Thread.sleep(50);
                return queryWithMutex(keyPrefix,id,type,dbFailBack,time,timeUnit,lockKeyPrefix,lockTime,lockTimeUnit);
            }
            // 获取锁成功
            r = dbFailBack.apply(id);
            Thread.sleep(200);
            if (r == null) {
                stringRedisTemplate.opsForValue().set(keyPrefix + id, "", RedisConstants.CACHE_NULL_TTL, TimeUnit.MINUTES);
                return null;
            }
            stringRedisTemplate.opsForValue().set(keyPrefix + id, JSONUtil.toJsonStr(r), time, timeUnit);
        } catch (InterruptedException e) {
            throw new RuntimeException(e);
        } finally {
            // 释放互斥锁
            unlock(lockKeyPrefix + id);
        }
        return r;
    }

    /**
     * 互斥锁的实现
     */
    private boolean tryLock(String key,Long lockTTL,TimeUnit timeUnit) {
        Boolean flag = stringRedisTemplate.opsForValue().setIfAbsent(key, "1", lockTTL, timeUnit);
        return BooleanUtil.isTrue(flag);
    }

    private void unlock(String key) {
        stringRedisTemplate.delete(key);
    }
}
