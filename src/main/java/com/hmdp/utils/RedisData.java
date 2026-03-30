package com.hmdp.utils;

import lombok.Data;

import java.time.LocalDateTime;

//实现缓存击穿的逻辑过期解决方案
@Data
public class RedisData {
    private LocalDateTime expireTime;
    private Object data;
}
