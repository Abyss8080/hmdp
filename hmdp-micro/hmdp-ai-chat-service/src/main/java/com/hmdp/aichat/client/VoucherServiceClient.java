package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "hmdp-voucher-service", fallbackFactory = VoucherServiceClientFallbackFactory.class)
public interface VoucherServiceClient {

    @GetMapping("/api/voucher/by-shop")
    Result findVoucherByShop(@RequestParam("shopId") Long shopId);

    @GetMapping("/api/voucher-order/user")
    Result findUserOrders(@RequestParam("userId") Long userId);
}
