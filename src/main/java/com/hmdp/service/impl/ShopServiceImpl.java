package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.utils.ShopCacheException;
import lombok.extern.slf4j.Slf4j;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.service.IShopService;
import com.hmdp.utils.CacheClient;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.SystemConstants;
import org.springframework.data.geo.Distance;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.redis.connection.RedisGeoCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.domain.geo.GeoReference;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.annotation.Resource;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ExecutorService;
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
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private CacheClient cacheClient;

    @Resource(name = "ShopCacheDeleteExecutor")
    private ExecutorService cacheDeleteExecutor;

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
     * 再次优化：
     * 商户信息缓存读取
     * 	1. 读redis，成功返回，失败（未命中）转2
     * 	2. 尝试获取【分布式互斥锁redisson实现，看门狗续期】，成功转3，失败转4
     * 	3. 读redis避免重复回源DB，读数据库更新缓存，并设置【过期时间30mins+散列值0~3mins】，释放锁，返回更新后的值，如果数据库中仍然没有找到，【缓存空值+短期过期时间1min】
     * 	4. 循环重试【阈值时间1000ms】，每次短暂休眠【休眠时间100ms】，重试读取redis，超出阈值时间，返回失败信息，否则返回更新后的值
     *
     * @param id 商铺id
     * @return 商铺详情数据
     */
    @Override
    public Result queryById(Long id) {
        log.info("开始查询商铺缓存，shopId:{}", id);
        Shop shop = null;
        try {
            shop = cacheClient.queryWithRedissonMutex(
                    RedisConstants.CACHE_SHOP_KEY,
                    id,
                    Shop.class,
                    this::getById,
                    RedisConstants.CACHE_SHOP_TTL,
                    TimeUnit.MINUTES,
                    RedisConstants.LOCK_SHOP_KEY,
                    0L,
                    RedisConstants.CACHE_SHOP_RETRY_TIMEOUT_MS,
                    RedisConstants.CACHE_SHOP_RETRY_SLEEP_MS,
                    RedisConstants.CACHE_SHOP_NULL_TTL,
                    TimeUnit.MINUTES,
                    RedisConstants.CACHE_SHOP_JITTER_MAX_MINUTES
            );
        }catch (ShopCacheException e) {
            // 预期业务异常：重试超时/线程中断
            log.warn("查询商铺缓存触发业务异常，shopId:{}", id, e);
            return Result.fail(e.getMessage());
        } catch (Exception e) {
            // 非预期异常
            log.error("查询商铺缓存发生系统异常，shopId:{}", id, e);
            return Result.fail("系统异常，请稍后重试");
        }

            if (shop == null) {
                return Result.fail("店铺不存在！");
            }
            return Result.ok(shop);
    }

    /**
     * 更新商铺信息
     * 修改主动更新策略：先修改数据库，再删除缓存
     *
     * 再次优化：延迟双删，并且考虑并发读的重建，第二次删除时校验缓存内容
     *  1. 更新数据库，成功转2
     * 	2. 立即删除redis缓存
     * 	3. 延迟【延迟时间1000ms】，读取redis商户信息，若有缓存，转4，若无缓存，转5
     * 	4. 校验商户信息修改时间是否在【1500ms】内，如果是，并发读更新的是新缓存，不做删除；否则证明并发读更新的是旧缓存数据，再次异步删除redis缓存
     * 	5. 无缓存，不做删除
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
        updateById(shop);
        String cacheKey = RedisConstants.CACHE_SHOP_KEY + shop.getId();
        stringRedisTemplate.delete(cacheKey);

        asyncSecondDelete(shop.getId(), cacheKey);
        return Result.ok();
    }

    /**
     * 异步第二次删除：完全不影响主线程 & 不影响事务
     * 事务提交之后才执行
     */
    private void asyncSecondDelete(Long shopId, String cacheKey) {
        Runnable task = () -> {
            try {
                // 延迟 1000ms
                Thread.sleep(RedisConstants.CACHE_SHOP_DELAY_DELETE_MS);

                // 读缓存
                String cachedJson = stringRedisTemplate.opsForValue().get(cacheKey);

                // 无缓存null/空值缓存"" → 不删
                if (cachedJson == null || cachedJson.isEmpty()) {
                    return;
                }

                // 有缓存 → 校验时间
                Shop cachedShop = JSONUtil.toBean(cachedJson, Shop.class);
                if (!isFreshCache(cachedShop)) {
                    stringRedisTemplate.delete(cacheKey);
                }

            } catch (Exception e) {
                log.warn("异步二次删除失败 shopId:{}", shopId, e);
            }
        };

        // ==============================
        // 关键点：事务提交完 再 提交线程池
        // ==============================
        if (TransactionSynchronizationManager.isActualTransactionActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    // 事务提交后，才丢进线程池执行
                    // 完全异步、不阻塞、不影响事务
                    cacheDeleteExecutor.submit(task);
                }
            });
        } else {
            cacheDeleteExecutor.submit(task);
        }
    }

    /**
     * cacheShop已经经过校验，不是null，也不是“”
     */
    private boolean isFreshCache(Shop cachedShop) {
        // 没有更新时间 → 判定旧数据 → 删除
        if (cachedShop.getUpdateTime() == null) {
            return false;
        }
        long currentTime = System.currentTimeMillis();
        long cachedUpdateTimeMs = cachedShop.getUpdateTime()
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli();

        long diff = Math.abs(cachedUpdateTimeMs - currentTime);
        return diff <= RedisConstants.CACHE_SHOP_FRESH_WINDOW_MS;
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
