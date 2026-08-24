package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class ShopServiceClientFallbackFactory implements FallbackFactory<ShopServiceClient> {
    @Override
    public ShopServiceClient create(Throwable cause) {
        return new ShopServiceClient() {
            @Override
            public Result searchShop(String name) {
                return Result.fail("商户服务暂不可用，请稍后再试");
            }

            @Override
            public Result searchShopByType(String typeName) {
                return Result.fail("商户类型服务暂不可用，请稍后再试");
            }
        };
    }
}
