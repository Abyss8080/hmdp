package com.hmdp.service.impl;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.entity.ShopType;
import com.hmdp.mapper.ShopTypeMapper;
import com.hmdp.service.IShopTypeService;
import com.hmdp.utils.RedisConstants;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class ShopTypeServiceImpl extends ServiceImpl<ShopTypeMapper, ShopType> implements IShopTypeService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;
    /**
     * 查询商铺类型列表
     * 业务逻辑：
     * 1.查redis，如果命中，转list返回；如果未命中，转2
     * 2.查数据库，如果未命中，返回404；如果命中，转3
     * 3.数据库查询得到的信息写入redis，转list返回
     */
    @Override
    public List<ShopType> queryForTypeList() {
        String typeListJson = stringRedisTemplate.opsForValue().get(RedisConstants.CACHE_SHOPTYPE_KEY);
        if(StrUtil.isNotBlank(typeListJson)){
            return JSONUtil.toList(typeListJson,ShopType.class);
        }
        List<ShopType> typeList = query().orderByAsc("sort").list();
        if(typeList==null || typeList.size()==0){
            return null;
        }
        String listJsonStr = JSONUtil.toJsonStr(typeList);
        stringRedisTemplate.opsForValue().set(RedisConstants.CACHE_SHOPTYPE_KEY,listJsonStr,RedisConstants.CACHE_SHOPTYPE_TTL, TimeUnit.MINUTES);
        return typeList;
    }


}
