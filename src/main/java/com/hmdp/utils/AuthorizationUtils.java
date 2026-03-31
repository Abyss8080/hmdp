package com.hmdp.utils;

import cn.hutool.core.util.StrUtil;

public final class AuthorizationUtils {
    private AuthorizationUtils() {
    }

    /**
     * 从 Authorization 头解析出 JWT 串，支持 "Bearer xxx" 与裸 token。
     */
    public static String extractToken(String authorizationHeader) {
        if (StrUtil.isBlank(authorizationHeader)) {
            return null;
        }
        String a = authorizationHeader.trim();
        if (a.length() > 7 && a.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return a.substring(7).trim();
        }
        return a;
    }
}
