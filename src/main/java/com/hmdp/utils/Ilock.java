package com.hmdp.utils;

public interface Ilock {
    /**
     * 尝试获取锁
     * 非阻塞式：获取成功返回true，获取失败返回false不做其他尝试
     * 超时释放锁：timeSec
     */
    boolean tryLock(long timeoutSec);

    /**
     * 释放锁
     */
    void unlock();
}
