package com.hmdp.utils;

/**
 * Thrown when cache retry exceeds threshold and no rebuilt value is available.
 */
public class ShopCacheException extends RuntimeException {
    public ShopCacheException(String message) {
        super(message);
    }
}
