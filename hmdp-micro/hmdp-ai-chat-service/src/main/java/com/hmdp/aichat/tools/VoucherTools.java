package com.hmdp.aichat.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.aichat.client.ShopServiceClient;
import com.hmdp.aichat.client.VoucherServiceClient;
import com.hmdp.aichat.dto.Result;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;

@Component
public class VoucherTools {

    @Resource
    private ShopServiceClient shopServiceClient;

    @Resource
    private VoucherServiceClient voucherServiceClient;

    @Tool(name = "findVoucherByShopName", value = "根据商家名称查询商家的优惠券信息，支持模糊匹配，返回优惠券列表")
    public String findVoucherByShopName(@P("商家名称") String shopName) {
        if (StrUtil.isBlank(shopName)) {
            return "未传入有效的商家名称";
        }
        try {
            Result shopResult = shopServiceClient.searchShop(shopName);
            if (!shopResult.getSuccess() || shopResult.getData() == null) {
                return "没有找到名称包含【" + shopName + "】的商家";
            }
            // The voucher service is Phase 2, for now return placeholder
            return "优惠券服务将在后续版本中提供，敬请期待";
        } catch (Exception e) {
            return "商户服务暂不可用，请稍后再试";
        }
    }

    @Tool(name = "findVoucherOfCurrentUser", value = "查询当前用户拥有的优惠券信息，返回用户已购买的优惠券列表")
    public String findVoucherByUserPhone(@P(value = "用户id，即对话的memoryId，框架传递", required = true) Long userId) {
        try {
            // The voucher service is Phase 2, for now return placeholder
            return "优惠券订单服务将在后续版本中提供，敬请期待";
        } catch (Exception e) {
            return "优惠券服务暂不可用，请稍后再试";
        }
    }
}
