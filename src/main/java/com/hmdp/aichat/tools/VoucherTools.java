package com.hmdp.aichat.tools;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONUtil;
import com.hmdp.dto.UserDTO;
import com.hmdp.entity.Shop;
import com.hmdp.entity.User;
import com.hmdp.entity.Voucher;
import com.hmdp.entity.VoucherOrder;
import com.hmdp.service.IShopService;
import com.hmdp.service.IUserService;
import com.hmdp.service.IVoucherOrderService;
import com.hmdp.service.IVoucherService;
import com.hmdp.utils.UserHolder;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;
import java.util.stream.Collectors;

@Component
public class VoucherTools {
    @Resource
    private IVoucherService voucherService;

    @Resource
    private IShopService shopService;

    @Resource
    private IVoucherOrderService voucherOrderService;

    /**
     * 工具方法：根据商家名称查询商家的优惠券信息
     * 业务逻辑：
     * 1. 校验商家名称参数
     * 2. 根据商家名称查询商铺ID
     * 3. 根据商铺ID查询优惠券列表
     * @param shopName 商家名称（支持模糊匹配）
     * @return 该商家的优惠券列表（无数据返回空列表）
     */
    @Tool(name="findVoucherByShopName",value="根据商家名称查询商家的优惠券信息，支持模糊匹配，返回优惠券列表")
    public String findVoucherByShopName(@P("商家名称") String shopName) {
        // 1. 参数校验
        if (StrUtil.isBlank(shopName)) {
            return "未传入有效的商家名称";
        }
        // 2. 根据商家名称模糊查询商铺列表
        List<Shop> shopList = shopService.findShopByShopName(shopName);
        if (shopList.isEmpty()) {
            return "没有找到名称包含【" + shopName + "】的商家";
        }

        // 3. 提取商铺ID，批量查询优惠券
        List<Long> shopIds = shopList.stream()
                .map(Shop::getId)
                .collect(Collectors.toList());

        // 4. 调用优惠券服务查询
        List<Voucher> voucherList = voucherService.query()
                .in("shop_id", shopIds)
                .list();
        return JSONUtil.toJsonStr(voucherList);
    }

    /**
     * 工具方法：查询当前用户拥有的优惠券信息
     * @return 用户拥有的优惠券列表（无数据返回空列表）
     */
    @Tool(name="findVoucherOfCurrentUser",value="查询当前用户拥有的优惠券信息，返回用户已购买的优惠券列表")
    public String findVoucherByUserPhone(@P(value="用户id，即对话的memoryId，框架传递",required = true) Long userId) {
        List<VoucherOrder> userOrders = voucherOrderService.query()
                .eq("user_id", userId)
                .list();
        if(userOrders == null || userOrders.isEmpty()){
            return "您尚未购买优惠券。";
        }
        return JSONUtil.toJsonStr(userOrders);
    }
}
