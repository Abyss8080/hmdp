package com.hmdp.user.utils;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;

public class PasswordEncoder {
    public static String encode(String password) {
        return DigestUtil.md5Hex(password);
    }
    public static boolean matches(String rawPassword, String encodedPassword) {
        if (StrUtil.isBlank(rawPassword) || StrUtil.isBlank(encodedPassword)) {
            return false;
        }
        return DigestUtil.md5Hex(rawPassword).equals(encodedPassword);
    }
}
