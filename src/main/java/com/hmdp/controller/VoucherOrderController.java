package com.hmdp.controller;


import com.hmdp.annotation.FlowControl;
import com.hmdp.dto.Result;
import com.hmdp.service.IVoucherOrderService;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import javax.annotation.Resource;

/**
 * <p>
 *  前端控制器
 * </p>
 *
 * @author 虎哥
 * @since 2021-12-22
 */
@RestController
@RequestMapping("/voucher-order")
public class VoucherOrderController {

    @Resource
    private IVoucherOrderService voucherOrderService;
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
    @FlowControl(
            key = "flowcontrol:seckill:",
            window = 1,
            limit = 100,
            message = "秒杀活动太火爆，请稍后再试",
            type = FlowControl.LimitType.METHOD
    )
    @PostMapping("seckill/{id}")
    public Result seckillVoucher(@PathVariable("id") Long voucherId) {
        return voucherOrderService.seckillVouncher(voucherId);
    }
}
