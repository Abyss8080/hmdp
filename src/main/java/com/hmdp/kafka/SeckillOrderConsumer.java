package com.hmdp.kafka;

import com.hmdp.entity.VoucherOrder;
import com.hmdp.service.IVoucherOrderService;

import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Slf4j
@Component
public class SeckillOrderConsumer {

    @Resource
    private IVoucherOrderService voucherOrderService;

    /**
     * value 使用 StringDeserializer（application.yaml 已配置），内容格式：
     * orderId|voucherId|userId
     */
    @KafkaListener(
            topics = "${hmdp.kafka.seckill-topic}",
            groupId = "${spring.kafka.consumer.group-id}"
    )
    public void onMessage(String message) {
        if (message == null || message.isEmpty()) {
            return;
        }
        try {
            VoucherOrder bean = JSONUtil.toBean(message, VoucherOrder.class);
            voucherOrderService.createVoucherOrder(bean);
        } catch (Exception e) {
            // 注意：这里不吞掉异常的情况下可能导致重复消费/重试策略触发
            log.error("消费秒杀订单失败 message: {}", message, e);
        }
    }
}

