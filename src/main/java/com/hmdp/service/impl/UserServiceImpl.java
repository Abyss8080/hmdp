package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.RandomUtil;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.LoginFormDTO;
import com.hmdp.dto.Result;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.User;
import com.hmdp.mapper.UserMapper;
import com.hmdp.service.IUserService;
import com.hmdp.service.JwtTokenService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RegexUtils;
import com.hmdp.utils.SystemConstants;
import com.hmdp.utils.TokenHolder;
import com.hmdp.utils.UserHolder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.data.redis.connection.BitFieldSubCommands;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpSession;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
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
public class UserServiceImpl extends ServiceImpl<UserMapper, User> implements IUserService {
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private JwtTokenService jwtTokenService;

    /**
     * 发送手机验证码
     * 业务逻辑：
     * 1.校验手机号，不符合返回错误信息
     * 2.生成验证码
     * 3.保存验证码到redis:key="phone:{phone}",value="{code}"
     * 4.发送验证码
     */
    @Override
    public Result sendCode(String phone, HttpSession session) {
        if(RegexUtils.isPhoneInvalid(phone)){
            return Result.fail("手机号格式错误！");
        }
        String code = RandomUtil.randomNumbers(6);
        // session.setAttribute("code", code);
        stringRedisTemplate.opsForValue().set(RedisConstants.LOGIN_CODE_KEY+phone,code,RedisConstants.LOGIN_CODE_TTL, TimeUnit.MINUTES);
        // 发送验证码
        log.debug("发送短信验证码成功，验证码: " + code);
        return Result.ok();
    }

    /**
     * 登录功能
     * 业务逻辑：
     * 1.校验手机号
     * 2.校验验证码，从redis中获取
     * 3.根据手机号查用户
     * 4.用户不存在，创建新用户保存；存在，4中不处理
     * 5.保存用户信息到redis：key:"token"{tokrn}",value="{user的hash}
     * 5.1 生成token
     * 5.2 将user对象转换为hash的格式
     * @param loginForm 登录参数，包含手机号、验证码；或者手机号、密码
     */
    @Override
    public Result login(LoginFormDTO loginForm, HttpSession session) {
        if(RegexUtils.isPhoneInvalid(loginForm.getPhone())){
            return Result.fail("手机号格式错误！");
        }
        String cachecode = stringRedisTemplate.opsForValue().get(RedisConstants.LOGIN_CODE_KEY+loginForm.getPhone());
        String code = loginForm.getCode();
        if(cachecode == null || !cachecode.equals(code)){
            return Result.fail("验证码错误！");
        }
        User user = query().eq("phone", loginForm.getPhone()).one();
        if(user == null){
            // 创建新用户
            user = createUserWithPhone(loginForm.getPhone());
        }
        stringRedisTemplate.delete(RedisConstants.LOGIN_CODE_KEY + loginForm.getPhone());
        UserDTO userDTO = BeanUtil.copyProperties(user, UserDTO.class);
        String token = jwtTokenService.createToken(userDTO);
        return Result.ok(token);
    }

    @Override
    public Result refreshToken() {
        String raw = TokenHolder.getToken();
        if (raw == null || raw.isEmpty()) {
            return Result.fail("未登录");
        }
        try {
            Claims claims = jwtTokenService.parseValidClaims(raw);
            jwtTokenService.blacklistJti(claims.getId(), claims.getExpiration());
            UserDTO user = jwtTokenService.claimsToUserDto(claims);
            return Result.ok(jwtTokenService.createToken(user));
        } catch (JwtException e) {
            return Result.fail("登录已失效，请重新登录");
        }
    }

    /**
     * 使用bitmap进行用户签到
     * @return
     */
    @Override
    public Result sign() {
        UserDTO user = UserHolder.getUser();
        LocalDateTime now = LocalDateTime.now();
        String keySuffix = now.format(DateTimeFormatter.ofPattern(":yyyyMM"));
        String key = RedisConstants.USER_SIGN_KEY+user.getId()+keySuffix;

        // userId,今天是本月的第几天作索引
        int dayOfMonth = now.getDayOfMonth()-1;
        stringRedisTemplate.opsForValue().setBit(key,dayOfMonth,true);

        return Result.ok();
    }

    /**
     * 统计到今天为止的连续签到次数
     * @return
     */
    @Override
    public Result signCount() {
        Long userId = UserHolder.getUser().getId();
        LocalDateTime now = LocalDateTime.now();
        String keySuffix = now.format(DateTimeFormatter.ofPattern(":yyyyMM"));
        String key = RedisConstants.USER_SIGN_KEY+userId+keySuffix;
        int dayOfMonth = now.getDayOfMonth();

        // 与1作与运算，得到最后一个0的位置，也就是最后一个未签到的日期，结束循环，得到循环次数
        // bitfield key get u[dayOfMounth] 0
        List<Long> res = stringRedisTemplate.opsForValue().bitField(
                key,
                BitFieldSubCommands.create()
                        .get(BitFieldSubCommands.BitFieldType.unsigned(dayOfMonth))
                        .valueAt(0)
        );
        if(res==null|| res.isEmpty()){
            return Result.ok(0);
        }
        Long num = res.get(0);
        if(num==null||num==0){
            return Result.ok(0);
        }
        // 循环遍历
        int count= 0;
        while(true){
            if((num&1)==0){
                break;
            }else{
                count++;
            }
            num>>>=1;
        }
        return Result.ok(count);
    }

    private User createUserWithPhone(String phone){
        User user = new User();
        user.setPhone(phone)
                .setNickName(SystemConstants.USER_NICK_NAME_PREFIX + phone);
        save(user);
        return user;
    }
}
