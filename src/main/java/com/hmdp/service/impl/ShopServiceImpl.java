package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.entity.Shop;
import com.hmdp.mapper.ShopMapper;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopService;
import com.hmdp.service.IShopTypeService;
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

import javax.annotation.Resource;
import java.util.*;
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
public class ShopServiceImpl extends ServiceImpl<ShopMapper, Shop> implements IShopService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private CacheClient cacheClient;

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
        // 实现防止缓存穿透的
//        Shop shop = cacheClient.queryWithPassThrough(
//                RedisConstants.CACHE_SHOP_KEY,id,
//                Shop.class,
//                this::getById,
//                RedisConstants.CACHE_SHOP_TTL,
//                TimeUnit.MINUTES
//        );

        // 在缓存穿透的基础上实现逻辑过期防止缓存击穿的
//        Shop shop = cacheClient.queryWithLogicExpire(
//                RedisConstants.CACHE_SHOP_KEY,
//                id,
//                Shop.class,
//                this::getById,
//                RedisConstants.CACHE_SHOP_TTL,
//                TimeUnit.MINUTES,
//                RedisConstants.LOCK_SHOP_KEY,
//                RedisConstants.LOCK_SHOP_TTL,
//                TimeUnit.SECONDS
//        );

        // 在缓存穿透的基础上实现互斥锁防止缓存击穿的
        Shop shop = cacheClient.queryWithMutex(
                RedisConstants.CACHE_SHOP_KEY,
                id,
                Shop.class,
                this::getById,
                RedisConstants.CACHE_SHOP_TTL,
                TimeUnit.MINUTES,
                RedisConstants.LOCK_SHOP_KEY,
                RedisConstants.LOCK_SHOP_TTL,
                TimeUnit.SECONDS
        );
        if (shop == null) {
            return Result.fail("店铺不存在！");
        }
        return Result.ok(shop);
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
        updateById(shop);
        stringRedisTemplate.delete(RedisConstants.CACHE_SHOP_KEY + shop.getId());
        return Result.ok();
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
