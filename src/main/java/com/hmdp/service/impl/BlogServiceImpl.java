package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.dto.ScrollResult;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Blog;
import com.hmdp.entity.Follow;
import com.hmdp.entity.User;
import com.hmdp.mapper.BlogMapper;
import com.hmdp.service.IBlogService;
import com.hmdp.service.IFollowService;
import com.hmdp.service.IUserService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.SystemConstants;
import com.hmdp.utils.UserHolder;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ZSetOperations;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;

/**
 * <p>
 *  服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Service
public class BlogServiceImpl extends ServiceImpl<BlogMapper, Blog> implements IBlogService {

    @Resource
    private IUserService userService;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private IFollowService followService;

    @Override
    public Result queryHotBlog(Integer current) {
        // 根据用户查询
        Page<Blog> page = query()
                .orderByDesc("liked")
                .page(new Page<>(current, SystemConstants.MAX_PAGE_SIZE));
        // 获取当前页数据
        List<Blog> records = page.getRecords();
        // 查询用户
        records.forEach(blog -> {
            queryBlogUser(blog);
            isBlogLiked(blog);
        });
        return Result.ok(records);
    }

    private void queryBlogUser(Blog blog) {
        Long userId = blog.getUserId();
        User user = userService.getById(userId);
        blog.setName(user.getNickName());
        blog.setIcon(user.getIcon());
    }

    @Override
    public Result queryBlogById(Long id) {
        Blog byId = getById(id);
        if(byId == null){
            return Result.fail("博客不存在！");
        }
        queryBlogUser(byId);
        // 设置isLiked属性
        isBlogLiked(byId);
        return Result.ok(byId);
    }

    private void isBlogLiked(Blog blog) {
        UserDTO user = UserHolder.getUser();
        if(user == null){
            // 用户未登录，无需查询是否点赞
            return;
        }
        Long userId = user.getId();
        Long id = blog.getId();
        Double score = stringRedisTemplate.opsForZSet().score(RedisConstants.BLOG_LIKED_KEY + id, userId.toString());
        blog.setIsLike(score!=null);
    }

    /**
     * 1.获取当前用户
     * 2.判断当前用户是否点赞，是，转3，否，转4
     * 3.数据库点赞数-1，将redis的set集合剔除用户
     * 4.数据库点赞数+1，保存用户到redis的set集合
     * @param id
     * @return
     */
    @Override
    public Result likeBlog(Long id) {
        Long userId = UserHolder.getUser().getId();
        Double score = stringRedisTemplate.opsForZSet().score(RedisConstants.BLOG_LIKED_KEY + id, userId.toString());
        if(score == null){
            // 未点赞
            boolean isSuccess = update().setSql("liked = liked + 1").eq("id", id).update();
            if(isSuccess){
                // 更新redis
                stringRedisTemplate.opsForZSet().add(RedisConstants.BLOG_LIKED_KEY + id,userId.toString(),System.currentTimeMillis());
            }
        }else{
            // 已点赞
            boolean isSuccess = update().setSql("liked = liked - 1").eq("id", id).update();
            if(isSuccess){
                // 更新redis
                stringRedisTemplate.opsForZSet().remove(RedisConstants.BLOG_LIKED_KEY + id,userId.toString());
            }
        }
        return Result.ok();
    }

    @Override
    public Result queryLikes(Long id) {
        // 查询top5的点赞用户 zrange key 0 4 [Withscores]
        Set<String> listLikes = stringRedisTemplate.opsForZSet().range(RedisConstants.BLOG_LIKED_KEY + id, RedisConstants.BLOG_LIKES_START, RedisConstants.BLOG_LIKES_END);
        List<Long> ids = Optional.ofNullable(listLikes)
                .orElse(Collections.emptySet())
                .stream()
                .map(Long::valueOf)
                .toList();
        // 顺序不对，需要order by field
        String idsStr = StrUtil.join(",", ids);
        List<UserDTO> userDTOS = userService.query()
                .in("id",ids)
                .last("ORDER BY FIELD (id,"+idsStr+")")
                .list()
                .stream()
                .map(user -> BeanUtil.copyProperties(user, UserDTO.class))
                .toList();
        return Result.ok(userDTOS);
    }

    /**
     * 保存blog，添加feed流
     * @param blog
     * @return
     */
    @Override
    public Result saveBlog(Blog blog) {
        // 获取登录用户
        UserDTO user = UserHolder.getUser();
        blog.setUserId(user.getId());
        // 保存探店博文
        boolean saved = save(blog);
        if(!saved){
            return Result.fail("新增笔记失败！");
        }
        // blog的id发送给粉丝：查询粉丝，推送笔记id给所有
        List<Follow> followers = followService.query().eq("follow_user_id", user.getId()).list();
        for (Follow follower : followers) {
            Long userId = follower.getUserId();
            String key = RedisConstants.FEED_KEY+userId;
            stringRedisTemplate.opsForZSet().add(key,blog.getId().toString(),System.currentTimeMillis());
        }

        // 返回id
        return Result.ok(blog.getId());
    }

    /**
     * 查询收件箱的信息，作滚动分页
     * @param max
     * @param offset
     * @return
     */
    @Override
    public Result queryFeedBlogs(Long max, Integer offset) {
        UserDTO user = UserHolder.getUser();
        String key = RedisConstants.FEED_KEY+user.getId();
        // 滚动分页查询： zrevrangebyscore key max min limit offset count；
        Set<ZSetOperations.TypedTuple<String>> typedTuples = stringRedisTemplate.opsForZSet()
                .reverseRangeByScoreWithScores(key, 0, max, offset, 3);
        if(typedTuples==null||typedTuples.isEmpty()){
            return Result.ok();
        }
        List<Long> ids = new ArrayList<>(typedTuples.size());
        long minTime = max;
        int os = offset;
        for (ZSetOperations.TypedTuple<String> typedTuple : typedTuples) {
            long time = typedTuple.getScore().longValue();
            if(time == minTime){
                os++;
            }else{
                minTime = time;
                os = 1;
            }
            ids.add(Long.valueOf(typedTuple.getValue()));
        }
        // 根据id查blogs
        if(ids.isEmpty()){
            return Result.ok();
        }
        String idStr = StrUtil.join(",", ids);
        List<Blog> blogs = query().in("id",ids).last("ORDER BY FIELD (id,"+idStr+")").list();
        for (Blog blog : blogs) {
            queryBlogUser(blog);
            // 设置isLiked属性
            isBlogLiked(blog);
        }
        ScrollResult sr = new ScrollResult();
        sr.setOffset(os);
        sr.setMinTime(minTime);
        sr.setList(blogs);
        return Result.ok(sr);
    }
}
