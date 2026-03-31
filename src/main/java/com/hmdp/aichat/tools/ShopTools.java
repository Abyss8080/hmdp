package com.hmdp.aichat.tools;

import cn.hutool.json.JSONUtil;
import com.hmdp.entity.Shop;
import com.hmdp.service.IShopService;
import com.hmdp.service.IShopTypeService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

@Component
public class ShopTools {

    @Resource
    private IShopService shopService;

    @Resource
    private IShopTypeService shopTypeService;

    // ====================== 工具1：根据商家名称模糊查询 ======================
    @Tool(
            name = "findShopByShopName",
            value = "根据商家名称进行模糊查询，返回匹配的店铺信息列表"
    )
    public String findShopByShopName(
            @P("商家名称，支持模糊搜索，例如：奶茶、火锅、超市") String shopName
    ) {
        if (shopName == null || shopName.isBlank()) {
            return "未传入有效的商家名称";
        }

        List<Shop> shopList = shopService.findShopByShopName(shopName);

        if (shopList == null || shopList.isEmpty()) {
            return "没有找到名称包含【" + shopName + "】的商家";
        }

        // 返回标准JSON，AI能完美解析
        return JSONUtil.toJsonStr(shopList);
    }

    // ====================== 工具2：根据商家类型查询店铺列表 ======================
    @Tool(
            name = "findShopListByTypeName",
            value = "根据商家类型（如美食、KTV、景点、酒店）查询对应类型的所有店铺"
    )
    public String findShopListByTypeName(
            @P("商家类型，例如：美食、KTV、景点、酒店、休闲娱乐") String typeName
    ) {
        if (typeName == null || typeName.isBlank()) {
            return "未传入有效的商家类型";
        }

        List<Shop> shopList = shopTypeService.findShopListByTypeName(typeName);

        if (shopList == null || shopList.isEmpty()) {
            return "没有找到类型为【" + typeName + "】的商家";
        }

        // 返回标准JSON
        return JSONUtil.toJsonStr(shopList);
    }
}