package com.hmdp.utils;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

@Component
public class RedisIDWorker {

    private static final Long BEGIN_TIMESTAMP = 1772535000L;
    private static final int COUNT_BITS = 32;
    @Resource
    private StringRedisTemplate stringRedisTemplate;

    /**
     * 全局唯一id
     * 逻辑：
     * 1.生成时间戳，31bit
     * 2.生成序列号，32bit
     * 3。拼接符号位，时间戳和序列号，一共64bit=8bytes
     * @param keyPrefix 业务前缀
     * @return 全局唯一id
     */
    public Long nextId(String keyPrefix){
        long epochSecond = LocalDateTime.now().toEpochSecond(ZoneOffset.UTC);
        long timeStamp = epochSecond - BEGIN_TIMESTAMP;
        // redis自增上限2^64
        String date = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy:MM:dd"));
        long increment = stringRedisTemplate.opsForValue().increment("icr:" + keyPrefix + ":" + date);

        //32 位无符号整数的最大值是 2^32 - 1 = 4294967295
        //单业务单日的序列号几乎不可能达到42亿+，因此increment的高32位能保证为0。
        return timeStamp << COUNT_BITS | increment;
    }

//    public static void main(String[] args) {
//        LocalDateTime time = LocalDateTime.of(2026, 3, 3, 10, 50);
//        long epochSecond = time.toEpochSecond(ZoneOffset.UTC);
//        System.out.println(epochSecond);
//    }
}
