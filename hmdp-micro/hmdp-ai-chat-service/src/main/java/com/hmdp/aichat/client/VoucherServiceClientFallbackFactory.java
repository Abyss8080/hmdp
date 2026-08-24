package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class VoucherServiceClientFallbackFactory implements FallbackFactory<VoucherServiceClient> {
    @Override
    public VoucherServiceClient create(Throwable cause) {
        return new VoucherServiceClient() {
            @Override
            public Result findVoucherByShop(Long shopId) {
                return Result.fail("优惠券服务暂不可用，请稍后再试");
            }

            @Override
            public Result findUserOrders(Long userId) {
                return Result.fail("优惠券订单服务暂不可用，请稍后再试");
            }
        };
    }
}
