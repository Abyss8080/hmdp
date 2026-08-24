package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(name = "hmdp-shop-service", fallbackFactory = ShopServiceClientFallbackFactory.class)
public interface ShopServiceClient {

    @GetMapping("/api/shop/search")
    Result searchShop(@RequestParam("name") String name);

    @GetMapping("/api/shop-type/search")
    Result searchShopByType(@RequestParam("typeName") String typeName);
}
