package com.hmdp.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("kafka_local_message")
public class LocalMessage {
    private Long id;          // 订单ID（全局唯一）
    private Long userId;
    private Long voucherId;
    private Integer status;   // 0未发送 1已发送
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}