package com.hmdp.aichat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import javax.annotation.Resource;

@SpringBootTest
class AIChatServiceTest {

    @Resource
    private AIChatService aiChatService;

    @Test
    void chat() {
        System.out.println(aiChatService.chat(1,"你好"));
    }

    @Test
    void chatWithMemory(){
        System.out.println(aiChatService.chat(1,"你好，我是Jasmine！"));
        System.out.println(aiChatService.chat(1,"你好，我是谁？"));
    }
    @Test
    void chatWithTools(){
        aiChatService.chat(1010,"你好，请查询我的优惠券信息");
        aiChatService.chat(1010,"你好，请查询ktv有哪些？");
        aiChatService.chat(1010,"你好，请查询魅的商户信息和商户优惠券");
        aiChatService.chat(1010,"你好，我要投诉魅这家店，店大欺客，反复无常！");
    }

    @Test
    void chatWithMCP(){
        aiChatService.chat(1010,"魅这家店的位置是？");
        aiChatService.chat(1010,"魅附近有哪些奶茶店？");
    }

    @Test
    void chatWithCustomTools(){
        aiChatService.chat(1010,"我的优惠券有哪些？");
        aiChatService.chat(1010,"平台说的魅这家ktv在什么位置？");
        aiChatService.chat(1010,"这个位置附近有什么奶茶店？");
    }

}