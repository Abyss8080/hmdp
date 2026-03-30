package com.hmdp.kafka;

import com.hmdp.entity.VoucherOrder;
import com.hmdp.service.IVoucherOrderService;

import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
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
    public void onMessage(String message, Acknowledgment ack) {
        if (message == null || message.isEmpty()) {
            // 空消息直接提交offset
            ack.acknowledge();
            return;
        }
        try {
            VoucherOrder bean = JSONUtil.toBean(message, VoucherOrder.class);
            voucherOrderService.createVoucherOrder(bean);
            // 手动提交
            ack.acknowledge();
            log.info("秒杀订单消费成功 message: {}", message);
        } catch (Exception e) {
            // 注意：不提交offset
            log.error("消费秒杀订单失败 message: {}", message, e);
            throw new RuntimeException("消费失败，等待重试", e);

        }
    }
}

