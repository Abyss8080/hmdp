package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.SystemConstants;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PreDestroy;
import javax.annotation.Resource;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
@Slf4j
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {
    private final ScheduledExecutorService delayDeleteExecutor = Executors.newScheduledThreadPool(RedisConstants.SHOP_DELAY_DELETE_EXECUTOR_SIZE);
    private static final String SHOP_QUERY_BUSY_MSG = "缓存重建中，请稍后重试";

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedissonClient redissonClient;

    /**
     * 根据id查询商铺信息
     * 业务逻辑：
     * 1.根据id查redis，如果命中，检验是否是null，是null，返回空，否则返回信息；如果未命中，转2
     * 2.0尝试获取互斥锁（防止缓存击穿），拿到，转2.1；没拿到，休眠一段时间再次查询。
     * 2.1根据id查数据库，如果未命中，(防止缓存穿透)，写null进redis，返回404；如果命中，转3
     * 3.将从数据库中得到的信息写入redis，释放互斥锁，再返回信息。
     * <p>
     * 业务逻辑：
     * 1.根据id查redis，如果命中，转2；如果未命中，返回空；
     * 2.判断缓存是否过期【expire字段】（防止缓存击穿），如果未过期，返回信息，如果过期，转3
     * 3.尝试获取互斥锁，如果获取成功转4，如果获取失败，返回过期信息。
     * 4.创建独立线程，根据id查数据库，如果未命中，(防止缓存穿透)，写null进redis，返回404；如果命中，转5
     * 5.将从数据库中得到的信息写入redis，设置逻辑过期时间，释放互斥锁，再返回信息。
     *
     * @param id 商铺id
     * @return 商铺详情数据
     */
    @Override
    public Result queryById(Long id) {
        String key = RedisConstants.CACHE_SHOP_KEY + id;
        String cacheJson = stringRedisTemplate.opsForValue().get(key);
        if (StrUtil.isNotBlank(cacheJson)) {
            return Result.ok(JSONUtil.toBean(cacheJson, Shop.class));
        }
        if (cacheJson != null) {
            return Result.fail("店铺不存在！");
        }

        RLock lock = redissonClient.getLock(RedisConstants.LOCK_SHOP_KEY + id);
        boolean locked = false;
        try {
            locked = lock.tryLock();
            if (locked) {
                // 双检，避免重复回源
                cacheJson = stringRedisTemplate.opsForValue().get(key);
                if (StrUtil.isNotBlank(cacheJson)) {
                    return Result.ok(JSONUtil.toBean(cacheJson, Shop.class));
                }
                if (cacheJson != null) {
                    return Result.fail("店铺不存在！");
                }

                Shop dbShop = getById(id);
                if (dbShop == null) {
                    long nullTtlWithJitterSeconds = baseTtlWithJitter(RedisConstants.CACHE_NULL_TTL_SECONDS, RedisConstants.CACHE_NULL_TTL_JITTER_SECONDS);
                    stringRedisTemplate.opsForValue().set(key, "", nullTtlWithJitterSeconds, TimeUnit.SECONDS);
                    return Result.fail("店铺不存在！");
                }

                long shopTtlWithJitterMinutes = baseTtlWithJitter(RedisConstants.CACHE_SHOP_TTL, RedisConstants.CACHE_SHOP_TTL_JITTER);
                stringRedisTemplate.opsForValue().set(key, JSONUtil.toJsonStr(dbShop), shopTtlWithJitterMinutes, TimeUnit.MINUTES);
                return Result.ok(dbShop);
            }

            long deadline = System.currentTimeMillis() + RedisConstants.SHOP_CACHE_RETRY_TIMEOUT_MILLIS;
            while (System.currentTimeMillis() < deadline) {
                Thread.sleep(RedisConstants.SHOP_CACHE_RETRY_SLEEP_MILLIS);
                cacheJson = stringRedisTemplate.opsForValue().get(key);
                if (StrUtil.isNotBlank(cacheJson)) {
                    return Result.ok(JSONUtil.toBean(cacheJson, Shop.class));
                }
                if (cacheJson != null) {
                    return Result.fail("店铺不存在！");
                }
            }
            return Result.fail(SHOP_QUERY_BUSY_MSG);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return Result.fail(SHOP_QUERY_BUSY_MSG);
        } finally {
            if (locked && lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    /**
     * 更新商铺信息
     * 修改主动更新策略：先修改数据库，再删除缓存
     *
     * @param shop 商铺数据
     * @return Result
     */
    @Transactional
    @Override
    public Result update(Shop shop) {
        if (shop.getId() == null) {
            return Result.fail("店铺id为空！");
        }

        boolean updated = updateById(shop);
        if (!updated) {
            return Result.fail("店铺不存在或更新失败！");
        }

        Long shopId = shop.getId();
        String cacheKey = RedisConstants.CACHE_SHOP_KEY + shopId;
        LocalDateTime now = LocalDateTime.now();

        Runnable postCommitTask = () -> {
            deleteCacheWithRetry(cacheKey);
            scheduleDelayedDelete(cacheKey, now);
        };

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    postCommitTask.run();
                }
            });
        } else {
            postCommitTask.run();
        }
        return Result.ok();
    }

    private void scheduleDelayedDelete(String cacheKey, LocalDateTime updateTime) {
        delayDeleteExecutor.schedule(() -> delayedDelete(cacheKey, updateTime), RedisConstants.SHOP_DELAY_DELETE_MILLIS, TimeUnit.MILLISECONDS);
    }

    private void delayedDelete(String cacheKey, LocalDateTime updateTime) {
        try {
            String cacheJson = stringRedisTemplate.opsForValue().get(cacheKey);
            if (cacheJson == null) {
                return;
            }
            if (StrUtil.isBlank(cacheJson)) {
                deleteCacheWithRetry(cacheKey);
                return;
            }
            Shop cachedShop = JSONUtil.toBean(cacheJson, Shop.class);
            LocalDateTime cachedUpdateTime = cachedShop.getUpdateTime();
            if (cachedUpdateTime == null) {
                deleteCacheWithRetry(cacheKey);
                return;
            }
            long diffMillis = Math.abs(Duration.between(cachedUpdateTime, updateTime).toMillis());
            // 在窗口内视为并发读写入了新缓存，不做二删；超出窗口再删
            if (diffMillis > RedisConstants.SHOP_UPDATE_TIME_WINDOW_MILLIS) {
                deleteCacheWithRetry(cacheKey);
            }
        } catch (Exception e) {
            log.error("延迟二删校验异常，cacheKey={}", cacheKey, e);
            deleteCacheWithRetry(cacheKey);
        }
    }

    private void deleteCacheWithRetry(String cacheKey) {
        int maxRetry = RedisConstants.SHOP_CACHE_DELETE_MAX_RETRY;
        for (int i = 1; i <= maxRetry; i++) {
            try {
                Boolean success = stringRedisTemplate.delete(cacheKey);
                if (success != null) {
                    // true=删除成功，false=key不存在，均视作缓存已不存在
                    return;
                }
            } catch (Exception e) {
                log.warn("删除缓存失败，key={}, retry={}/{}", cacheKey, i, maxRetry, e);
            }
            try {
                long sleepMillis = Math.multiplyExact(RedisConstants.SHOP_CACHE_DELETE_RETRY_BASE_SLEEP_MILLIS, (long) i);
                Thread.sleep(sleepMillis);
            } catch (ArithmeticException e) {
                log.error("删除缓存重试退避时间计算溢出，key={}", cacheKey, e);
                return;
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
        log.error("删除缓存最终失败，key={}", cacheKey);
    }

    private long baseTtlWithJitter(Long baseTtl, Long maxJitter) {
        if (baseTtl == null || maxJitter == null || baseTtl < 0 || maxJitter < 0) {
            throw new IllegalArgumentException("TTL and jitter must be non-negative");
        }
        long jitter = ThreadLocalRandom.current().nextLong(maxJitter + 1);
        return Math.addExact(baseTtl, jitter);
    }

    @PreDestroy
    public void shutdownDelayDeleteExecutor() {
        delayDeleteExecutor.shutdown();
        try {
            if (!delayDeleteExecutor.awaitTermination(RedisConstants.SHOP_DELAY_DELETE_SHUTDOWN_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                delayDeleteExecutor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            delayDeleteExecutor.shutdownNow();
        }
    }

    @Override
    public Result queryShopByType(Integer typeId, Integer current, Double x, Double y) {
        if(x==null||y==null){
            // 根据类型分页查询
            Page<Shop> page = query()
                    .eq("type_id", typeId)
                    .page(new Page<>(current, SystemConstants.DEFAULT_PAGE_SIZE));
            // 返回数据
            return Result.ok(page.getRecords());
        }
        // 按距离查询
        int from = (current-1)*SystemConstants.DEFAULT_PAGE_SIZE;
        int end = current*SystemConstants.DEFAULT_PAGE_SIZE;
        String key  = RedisConstants.SHOP_GEO_KEY + typeId;
        GeoResults<RedisGeoCommands.GeoLocation<String>> geoResults = stringRedisTemplate.opsForGeo().search(
                key,
                GeoReference.fromCoordinate(x, y),
                new Distance(5000),
                RedisGeoCommands.GeoSearchCommandArgs.newGeoSearchArgs().includeDistance().limit(end)
        );
        // ↑【0，end】
        if(geoResults==null){
            return Result.ok(Collections.emptyList());
        }
        List<GeoResult<RedisGeoCommands.GeoLocation<String>>> content = geoResults.getContent();
        if(content.size()<=from){
            return Result.ok(Collections.emptyList());
        }

        // [from,end]
        List<Long> ids = new ArrayList<>();
        Map<String,Distance> distanceMap = new HashMap<>();
        content.stream().skip(from).forEach(res->{
            String shopIdStr = res.getContent().getName();
            ids.add(Long.valueOf(shopIdStr));
            Distance distance = res.getDistance();
            distanceMap.put(shopIdStr,distance);
        });
        String idsStr = StrUtil.join(",", ids);
        List<Shop> shops = query().in("id", ids).last("ORDER BY FIELD(id," + idsStr + ")").list();
        for (Shop shop : shops) {
            shop.setDistance(distanceMap.get(shop.getId().toString()).getValue());
        }
        return Result.ok(shops);
    }

    @Override
    public List<Shop> findShopByShopName(String shopName) {
        // 如果 shopName 为空，返回空列表 或 查询全部（按需改）
        if (shopName == null || shopName.isBlank()) {
            return List.of();
            // 或者 return list(); 查询全部
        }
        return query().like("name", shopName).list();
    }
}
