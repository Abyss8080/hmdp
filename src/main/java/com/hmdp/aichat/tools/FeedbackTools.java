package com.hmdp.aichat.tools;

import cn.hutool.json.JSONUtil;
import com.hmdp.entity.Feedback;
import com.hmdp.entity.Shop;
import com.hmdp.service.IFeedbackService;
import com.hmdp.service.IShopService;
import dev.langchain4j.agent.tool.P;
import dev.langchain4j.agent.tool.Tool;
import org.springframework.stereotype.Component;

import javax.annotation.Resource;
import java.util.List;

@Component
public class FeedbackTools {

    @Resource
    private IFeedbackService feedbackService;

    @Resource
    private IShopService shopService;

    // ====================== 工具：生成反馈信息并插入MySQL表 ======================
    @Tool(
            name = "saveFeedback",
            value = "根据用户反馈信息生成反馈记录，并插入到tb_feedback数据表中"
    )
    public String saveFeedback(
            @P(value="用户id，即对话的memoryId，框架传递",required = true) Long userId,
            @P(value = "评价对象类型，0表示系统反馈，1表示商户反馈，不能为空",required = true) Integer type,
            @P("商户名称，评价对象类型为1时必填，为0时可传null，例如：魅KTV") String shopName,
            @P(value = "评价内容，不能为空，例如：系统响应慢、商户服务态度好",required = true) String content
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

        Feedback feedback=null;
        if(type == 1){
            List<Shop> shopByShopName = shopService.findShopByShopName(shopName);
            if(shopByShopName==null || shopByShopName.isEmpty()){
                return "未找到您反馈的商户，请检查商户名称！";
            }
            Shop shop = shopByShopName.get(0);
            feedback = new Feedback()
                    .setUserId(userId)
                    .setType(type)
                    .setShopId(shop.getId())
                    .setContent(content);
        }else{
            feedback = new Feedback()
                    .setUserId(userId)
                    .setType(type)
                    .setContent(content);
        }

        // 3. 插入MySQL表
        boolean saveSuccess = feedbackService.save(feedback);

        // 4. 结果返回
        if (saveSuccess) {
            // 返回插入成功的反馈信息（JSON格式）
            return "反馈信息插入成功，反馈详情：" + JSONUtil.toJsonStr(feedback);
        } else {
            return "反馈信息插入失败，请检查您的反馈信息是否包含所需内容。";
        }
    }
}