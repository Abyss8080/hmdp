package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Follow;
import com.hmdp.mapper.FollowMapper;
import com.hmdp.service.IFollowService;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class FollowServiceImpl extends ServiceImpl<FollowMapper, Follow> implements IFollowService {

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private IUserService userService;
    /**
     * 根据isFollow创建或者删除关注记录
     * 为了查询共同关注方便，增加redis缓存
     * @param id
     * @param isFollow
     * @return
     */
    @Override
    public Result follow(Long id, Boolean isFollow) {
        Long userId = UserHolder.getUser().getId();
        if (isFollow) {
            // 关注-->创建
            Follow follow = new Follow();
            follow.setUserId(userId)
                    .setFollowUserId(id);
            boolean isSuccess = save(follow);
            if (isSuccess) {
                stringRedisTemplate.opsForSet().add(RedisConstants.FOLLOW_KEY+userId,id.toString());
            }
        } else {
            // 取关-->删除
            boolean removed = remove(new QueryWrapper<Follow>()
                    .eq("user_id", userId)
                    .eq("follow_user_id", id)
            );
            if (removed) {
                stringRedisTemplate.opsForSet().remove(RedisConstants.FOLLOW_KEY + userId, id.toString());
            }
        }
        return Result.ok();
    }

    /**
     * 判断当前用户是否关注id用户
     *
     * @param id
     * @return
     */
    @Override
    public Result isFollow(Long id) {
        Long userId = UserHolder.getUser().getId();
        Long count = query().eq("user_id", userId).eq("follow_user_id", id).count();
        return Result.ok(count > 0);
    }

    @Override
    public Result queryCommon(Long id) {
        Long userId = UserHolder.getUser().getId();
        List<String> keys = new ArrayList<>();
        keys.add(RedisConstants.FOLLOW_KEY+userId);
        keys.add(RedisConstants.FOLLOW_KEY+id);
        Set<String> intersect = stringRedisTemplate.opsForSet().intersect(keys);
        List<Long> list = Optional.ofNullable(intersect)
                .orElse(Collections.emptySet())
                .stream()
                .map(Long::valueOf)
                .toList();
        if (list.isEmpty()) {
            return Result.ok();
        }
        List<UserDTO> listDTO = Optional.ofNullable(userService.listByIds(list))
                .orElse(Collections.emptyList())
                .stream()
                .map(user -> BeanUtil.copyProperties(user, UserDTO.class))
                .toList();

        return Result.ok(listDTO);
    }
}
