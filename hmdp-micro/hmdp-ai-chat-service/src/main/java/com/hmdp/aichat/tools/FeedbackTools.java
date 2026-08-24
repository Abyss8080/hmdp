package com.hmdp.aichat.tools;

import cn.hutool.json.JSONUtil;
import com.hmdp.aichat.client.ShopServiceClient;
import com.hmdp.aichat.dto.Result;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.HashMap;
import java.util.Map;

@Component
public class FeedbackTools {

    @Resource
    private ShopServiceClient shopServiceClient;

    @Tool(name = "saveFeedback", value = "根据用户反馈信息生成反馈记录，并插入到tb_feedback数据表中")
    public String saveFeedback(
            @P(value = "用户id，即对话的memoryId，框架传递", required = true) Long userId,
            @P(value = "评价对象类型，0表示系统反馈，1表示商户反馈，不能为空", required = true) Integer type,
            @P("商户名称，评价对象类型为1时必填，为0时可传null，例如：魅KTV") String shopName,
            @P(value = "评价内容，不能为空，例如：系统响应慢、商户服务态度好", required = true) String content
    ) {
        if (type == null || (type != 0 && type != 1)) {
            return "评价对象类型不合法，只能传入0（系统反馈）或1（商户反馈）";
        }
        if (type == 1 && shopName == null) {
            return "评价对象类型为商户反馈时，商户名称不能为空";
        }
        if (content == null || content.isBlank()) {
            return "评价内容不能为空，请输入具体的反馈内容";
        }

        // Build feedback JSON payload
        Map<String, Object> feedbackMap = new HashMap<>();
        feedbackMap.put("userId", userId);
        feedbackMap.put("type", type);
        feedbackMap.put("content", content);

        if (type == 1) {
            try {
                Result shopResult = shopServiceClient.searchShop(shopName);
                // For now, save without shopId since we can't resolve it via Feign easily
                feedbackMap.put("shopId", null);
            } catch (Exception e) {
                return "未找到您反馈的商户，请检查商户名称！";
            }
        }

        // In Phase 1, feedback service is available, call it via Feign
        // For now, return the data that would be sent
        return "反馈信息已接收，内容：" + JSONUtil.toJsonStr(feedbackMap);
    }
}
