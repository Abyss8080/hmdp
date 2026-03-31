package com.hmdp.config;

import cn.hutool.core.util.StrUtil;
import com.hmdp.dto.UserDTO;
import com.hmdp.service.JwtTokenService;
import com.hmdp.utils.AuthorizationUtils;
import com.hmdp.utils.TokenHolder;
import com.hmdp.utils.UserHolder;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class RefreshTokenInterceptor implements HandlerInterceptor {

    @Resource
    private JwtTokenService jwtTokenService;

    /**
     * 解析 JWT，写入 ThreadLocal；非法、过期、已拉黑则不解用户，交给 LoginInterceptor 决定是否 401。
     */
    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        String raw = AuthorizationUtils.extractToken(request.getHeader("authorization"));
        if (StrUtil.isBlank(raw)) {
            return true;
        }
        try {
            Claims claims = jwtTokenService.parseValidClaims(raw);
            UserDTO userDTO = jwtTokenService.claimsToUserDto(claims);
            UserHolder.saveUser(userDTO);
            TokenHolder.saveToken(raw);
        } catch (JwtException ignored) {
        }
        return true;
    }
}
