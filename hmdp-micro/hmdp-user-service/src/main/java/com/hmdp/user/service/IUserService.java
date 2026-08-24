package com.hmdp.user.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.user.dto.LoginFormDTO;
import com.hmdp.user.dto.Result;
import com.hmdp.user.entity.User;

public interface IUserService extends IService<User> {
    Result sendCode(String phone);
    Result login(LoginFormDTO loginForm);
    Result refreshToken();
    Result sign();
    Result signCount();
}
