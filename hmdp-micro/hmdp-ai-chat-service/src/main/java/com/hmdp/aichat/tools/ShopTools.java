package com.hmdp.aichat.tools;

import cn.hutool.json.JSONUtil;
import com.hmdp.aichat.client.ShopServiceClient;
import com.hmdp.aichat.dto.Result;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Component
public class ShopTools {

    @Resource
    private ShopServiceClient shopServiceClient;

    @Tool(name = "findShopByShopName", value = "根据商家名称进行模糊查询，返回匹配的店铺信息列表")
    public String findShopByShopName(@P("商家名称，支持模糊搜索，例如：奶茶、火锅、超市") String shopName) {
        if (shopName == null || shopName.isBlank()) {
            return "未传入有效的商家名称";
        }
        try {
            Result result = shopServiceClient.searchShop(shopName);
            if (result.getSuccess() && result.getData() != null) {
                return JSONUtil.toJsonStr(result.getData());
            }
            return "没有找到名称包含【" + shopName + "】的商家";
        } catch (Exception e) {
            return "商户服务暂不可用，请稍后再试";
        }
    }

    @Tool(name = "findShopListByTypeName", value = "根据商家类型（如美食、KTV、景点、酒店）查询对应类型的所有店铺")
    public String findShopListByTypeName(@P("商家类型，例如：美食、KTV、景点、酒店、休闲娱乐") String typeName) {
        if (typeName == null || typeName.isBlank()) {
            return "未传入有效的商家类型";
        }
        try {
            Result result = shopServiceClient.searchShopByType(typeName);
            if (result.getSuccess() && result.getData() != null) {
                return JSONUtil.toJsonStr(result.getData());
            }
            return "没有找到类型为【" + typeName + "】的商家";
        } catch (Exception e) {
            return "商户类型服务暂不可用，请稍后再试";
        }
    }
}
