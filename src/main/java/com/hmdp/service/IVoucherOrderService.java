package com.hmdp.service;

import com.baomidou.mybatisplus.extension.service.IService;
import com.hmdp.dto.Result;
import com.hmdp.entity.VoucherOrder;

/**
 * <p>
 *  服务类
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
public interface IVoucherOrderService extends IService<VoucherOrder> {
    /**
     * 优惠券秒杀下单
     * 逻辑：
     * 1.根据优惠券ID查询优惠券信息
     * 2.校验优惠券是否开始秒杀，否，返回异常；是，转3
     * 3.校验优惠券库存，否，返回异常，是，转4
     * 4.扣减库存，创建订单
     * @param voucherId
     * @return
     */
    Result seckillVouncher(Long voucherId);

//    Result createVoucherOrder(Long voucherId);

    void createVoucherOrder(VoucherOrder voucherOrder);
}
