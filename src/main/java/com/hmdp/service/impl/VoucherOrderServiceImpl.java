package com.hmdp.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.json.JSON;
import cn.hutool.json.JSONUtil;
import lombok.extern.slf4j.Slf4j;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.dto.Result;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.mapper.VoucherOrderMapper;
import com.hmdp.service.ISeckillVoucherService;
import com.hmdp.service.IVoucherOrderService;
import com.hmdp.utils.RedisConstants;
import com.hmdp.utils.RedisIDWorker;
import com.hmdp.utils.UserHolder;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.concurrent.ListenableFuture;

import javax.annotation.PostConstruct;
import javax.annotation.Resource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.Collections;

/**
 * <p>
 * 服务实现类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@Slf4j 
@Service
public class VoucherOrderServiceImpl extends ServiceImpl<VoucherOrderMapper, VoucherOrder> implements IVoucherOrderService {
    @Resource
    private ISeckillVoucherService seckillVoucherService;

    @Resource
    private RedisIDWorker redisIDWorker;

    @Resource
    private StringRedisTemplate stringRedisTemplate;

    @Resource
    private RedissonClient redissonClient;

    private IVoucherOrderService proxy;

    @Value("${hmdp.kafka.seckill-topic}")
    private String seckillTopic;

    @Resource
    private KafkaTemplate<String, String> kafkaTemplate;

    private static final DefaultRedisScript<Long> SECKILL_SCRIPT;
    static{
        SECKILL_SCRIPT = new DefaultRedisScript<>();
        SECKILL_SCRIPT.setLocation(new ClassPathResource("seckill_kafka.lua"));
        SECKILL_SCRIPT.setResultType(Long.class);
    }

    @PostConstruct // 在该类初始化后就马上执行
    private void init(){
        // 已切换到 Kafka 消费订单：不再启动本地线程池/Redis Stream 消费组
    }

    private void handleVoucherOrder(VoucherOrder voucherOrder) {
        Long userId = voucherOrder.getUserId();
        RLock lock = redissonClient.getLock("seckill:order:" + userId);
        boolean isLock = lock.tryLock();
        if(!isLock){
            // 获取锁失败，重试或者返回错误：选择返回错误
            log.error("请勿重复下单！");
            return;
        }
        try {
            proxy.createVoucherOrder(voucherOrder);
        }finally {
            lock.unlock();
        }
    }

    /**
     * 优惠券秒杀下单
     * 逻辑：
     * 1.根据优惠券ID查询优惠券信息
     * 2.校验优惠券是否在秒杀时间范围内，否，返回异常；是，转3
     * 3.校验优惠券库存，否，返回异常，是，转4
     * 4.查询订单
     * 5.校验该用户是否购买过秒杀券（一人一单），否，返回异常；是，转5
     * 6.扣减库存
     * 7.创建订单
     *
     * 优化思考：
     * 由于1、4、6、7都是数据库操作，数据库并发不好，还有锁的要求，耗时长。
     * 把1467操作和235操作分开交给2个线程，主线程做235，分线程做1467.
     * 同时把判断秒杀资格放入redis操作，减少数据库性能的限制。
     *
     * 优化后思路：
     * 1.主线程从redis中获取优惠券信息和订单信息，校验优惠券库存以及是否在秒杀时间范围内（校验不通过返回1），校验1人1单（校验不通过返回2）
     * 1.1预扣减redis中库存，预保存redis的订单信息，返回0
     * 2.保存1中得到的优惠券id、用户id、订单id（全局唯一id生成的，没调库就知道）到阻塞队列，给用户返回订单id
     * ——————————————⬆主线程做
     * 3.分线程异步读取阻塞队列中的信息，完成库存扣减和创建订单的步骤
     *
     * 问题：优惠券信息和订单信息怎么设计保存到redis？
     * 优惠券信息：只保存voucherId和库存：key=prefix+voucherId value：stock
     * 订单信息：一人一单，因此只保存一条不重复的值，set集合：key=prefix+voucherId value：userId
     *
     * 注意：1、2保证原子性——lua脚本
     *
     * @param voucherId 优惠券id
     * @return 订单id
     */
    @Override
    public Result seckillVouncher(Long voucherId) {
        // 执行lua脚本，获得是否有下单资格(1:库存不足，2:已经下过单，0:有资格)
        Long userId = UserHolder.getUser().getId();

        Long response = stringRedisTemplate.execute(
                SECKILL_SCRIPT,
                Collections.emptyList(),
                voucherId.toString(),userId.toString());
        int res = response.intValue();
        if(res == 1){
            return Result.fail("优惠券库存不足！");
        }
        if(res == 2){
            return Result.fail("不可重复下单！");
        }
        // res==0：下单资格通过，发送 Kafka 消息，交给消费者异步创建订单
        Long orderId = redisIDWorker.nextId(RedisConstants.SECKILL_VOUCHER);
        VoucherOrder voucherOrder = new VoucherOrder();
        voucherOrder.setId(orderId);    // 订单ID
        voucherOrder.setUserId(userId); // 用户ID
        voucherOrder.setVoucherId(voucherId); // 优惠券ID
        String message = JSONUtil.toJsonStr(voucherOrder);
        ListenableFuture<SendResult<String, String>> future = kafkaTemplate.send(
            seckillTopic, 
            userId.toString(), 
            message
        );
        future.addCallback(result -> {
            log.info("kafka 消息发送成功 topic={}, data={}", seckillTopic, voucherOrder.toString());
        }, ex -> {
            log.error("kafka 消息发送失败 topic={}, data={}, error={}", seckillTopic, voucherOrder.toString(), ex);
        });

        log.info("kafka 消息发送完成");
        return Result.ok(orderId);
    }

    @Transactional
    public void createVoucherOrder(VoucherOrder voucherOrder) {
        Long orderId = voucherOrder.getId();
        Long voucherId = voucherOrder.getVoucherId();
        Long userId = voucherOrder.getUserId();

        // 幂等：如果订单主键已存在，直接返回
        long orderExist = query().eq("id", orderId).count();
        if (orderExist > 0) {
            return;
        }

        // 一人一单
        Long count = query().eq("voucher_id", voucherId).eq("user_id", userId).count();
        if (count > 0) {
            // 该用户已经下过至少1单
            return;
        }

        // 扣减库存
        boolean success = seckillVoucherService.update()
                .setSql("stock = stock - 1")
                .eq("voucher_id", voucherId)
                .gt("stock", 0)
                .update();
        if (!success) {
            // 更新未成功：避免在失败时仍创建订单
            log.error("秒杀优惠券失败！");
            return;
        }

        save(voucherOrder);
    }
}
