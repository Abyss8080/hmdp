package com.hmdp.utils;
import cn.hutool.core.lang.UUID;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;


import java.util.Collections;
import java.util.concurrent.TimeUnit;


public class SimpleRedisLock implements Ilock{
    private StringRedisTemplate stringRedisTemplate;
    private String lockKey;
    private static final String KEY_PREFIX = "lock:";
    private static final String ID_PREFIX = UUID.randomUUID().toString(true)+ "-";
    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT;
    static{
        UNLOCK_SCRIPT = new DefaultRedisScript<>();
        UNLOCK_SCRIPT.setLocation(new ClassPathResource("unlock.lua"));
        UNLOCK_SCRIPT.setResultType(Long.class);
    }

    public SimpleRedisLock(StringRedisTemplate stringRedisTemplate, String lockKey) {
        this.stringRedisTemplate = stringRedisTemplate;
        this.lockKey = lockKey;
    }

    /**
     * 尝试获取锁
     * 非阻塞式：获取成功返回true，获取失败返回false不做其他尝试
     * 超时释放锁：timeoutSec
     * 业务逻辑：
     * redis:set lockKey thread1 Nx Ex timeoutsec
     * 锁要保证1人多服务器1锁，thread的id是基于本服务的计数器，集群下id可能碰撞，因此锁的标识需要uuid+id
     * @param timeoutSec 锁超时时间
     * @return 获取成功还是失败
     */
    @Override
    public boolean tryLock(long timeoutSec) {
        // 用uuid+当前线程的id作标识
        long id = Thread.currentThread().getId();
        // boolean false代表nil，true代表ok
        Boolean success = stringRedisTemplate.opsForValue().setIfAbsent(KEY_PREFIX + lockKey, ID_PREFIX+id , timeoutSec, TimeUnit.SECONDS);
        // 避免自动拆箱的空指针风险
        return Boolean.TRUE.equals(success);
    }

    /**
     * 基于lua脚本执行锁释放
     */
    @Override
    public void unlock() {
        stringRedisTemplate.execute(
                UNLOCK_SCRIPT,
                Collections.singletonList(KEY_PREFIX+lockKey),
                ID_PREFIX+Thread.currentThread().getId())
        ;
    }

//    /**
//     * 程序进行解锁
//     */
//    @Override
//    public void unlock() {
//        String currentId = ID_PREFIX+Thread.currentThread().getId();
//        String cacheId = stringRedisTemplate.opsForValue().get(KEY_PREFIX + lockKey);
//        if(currentId.equals(cacheId)){
//            stringRedisTemplate.delete(KEY_PREFIX + lockKey);
//        }
//    }


}
