package com.hmdp.kafka;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.hmdp.entity.LocalMessage;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.LocalMessageMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

/**
 * 重新发送保存在本地消息表中status=0未发送的消息到MQ
 */
@Component
@Slf4j
public class KafkaRetryTask {
    @Resource
    private LocalMessageMapper localMessageMapper;

    @Resource
    private KafkaTemplate<String, String> kafkaTemplate;

    @Value("${hmdp.kafka.seckill-topic}")
    private String seckillTopic;

    /**
     * 每 12 小时重试一次本地失败消息
     * 含义：每天 0:00、12:00 执行
     */
    @Scheduled(cron = "0 0 */12 * * ?")
    public void retrySendFailedMessage() {
        log.info("【Kafka失败消息重试任务】开始执行");

        int batchSize = 200; // 每批发200条，安全不OOM

        while(true) {
            // 查询【未补发成功】的消息
            List<LocalMessage> list = localMessageMapper.selectList(
                    Wrappers.lambdaQuery(LocalMessage.class)
                            .eq(LocalMessage::getStatus, 0)
                            .last("LIMIT "+batchSize)
            );

            if(list==null || list.isEmpty()) {
                break;
            }

            log.info("本次批量重试消息数量：{}", list.size());
            for (LocalMessage msg : list) {
                try {
                    // 重新发送 Kafka
                    VoucherOrder order = new VoucherOrder();
                    order.setId(msg.getId());
                    order.setUserId(msg.getUserId());
                    order.setVoucherId(msg.getVoucherId());
                    String message = JSONUtil.toJsonStr(order);

                    kafkaTemplate.send(
                            seckillTopic,
                            msg.getUserId().toString(),
                            message
                    ).get();
                    // 补发成功 → 更新状态为1
                    localMessageMapper.update(null,
                            Wrappers.lambdaUpdate(LocalMessage.class)
                                    .eq(LocalMessage::getId, msg.getId())
                                    .set(LocalMessage::getStatus, 1)
                    );
                    log.info("orderId:{} 补发成功", msg.getId());
                } catch (Exception e) {
                    // 仍失败 → 不更新，下次继续重试
                    log.error("orderId:{} 补发失败", msg.getId(), e);
                }
            }
        }
        log.info("【Kafka失败消息重试任务】未发送消息全部处理完毕");
    }
}
