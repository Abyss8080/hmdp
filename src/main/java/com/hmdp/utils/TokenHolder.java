package com.hmdp.utils;

public final class TokenHolder {
    private static final ThreadLocal<String> TOKEN_HOLDER = new ThreadLocal<>();

    private TokenHolder() {
    }

    public static void saveToken(String token) {
        TOKEN_HOLDER.set(token);
    }

    public static String getToken() {
        return TOKEN_HOLDER.get();
    }

    public static void removeToken() {
        TOKEN_HOLDER.remove();
    }
}
