package com.hmdp.user.controller;

import com.hmdp.user.dto.LoginFormDTO;
import com.hmdp.user.dto.Result;
import com.hmdp.user.dto.UserDTO;
import com.hmdp.user.service.IUserService;
import com.hmdp.user.service.JwtTokenService;
import io.jsonwebtoken.Claims;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
public class OAuth2Controller {

    @Resource
    private IUserService userService;

    @Resource
    private JwtTokenService jwtTokenService;

    @PostMapping("/oauth2/token")
    public Result token(@RequestBody LoginFormDTO loginForm) {
        return userService.login(loginForm);
    }

    @PostMapping("/oauth2/check_token")
    public Result checkToken(@RequestHeader("Authorization") String authHeader) {
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            return Result.fail("无效的 token");
        }
        String token = authHeader.substring(7);
        try {
            Claims claims = jwtTokenService.parseValidClaims(token);
            UserDTO userDTO = jwtTokenService.claimsToUserDto(claims);
            return Result.ok(userDTO);
        } catch (Exception e) {
            return Result.fail("token 无效或已过期");
        }
    }
}
