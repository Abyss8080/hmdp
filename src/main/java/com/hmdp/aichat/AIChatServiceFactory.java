package com.hmdp.aichat;

import com.hmdp.aichat.tools.FeedbackTools;
import com.hmdp.aichat.tools.ShopTools;
import com.hmdp.aichat.tools.VoucherTools;
import dev.langchain4j.mcp.McpToolProvider;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.*;
import java.util.spi.ToolProvider;

@Configuration
public class AIChatServiceFactory {
    @Resource
    private ChatModel qwenChatModel;

    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;

    @Resource
    private ChatMemoryProvider chatMemoryProvider;

    @Resource
    private ShopTools shopTools;

    @Resource
    private FeedbackTools feedbackTools;

    @Resource
    private VoucherTools voucherTools;

    @Resource
    private McpToolProvider mcpToolProvider;

    @Bean
    public AIChatService aiChatService() {
        AIChatService build = AiServices.builder(AIChatService.class)
                .chatModel(qwenChatModel)
                .systemMessageProvider(memoryId ->
                        String.format(SystemPrompt.SYSTEM_PROMPT, memoryId))
                .chatMemoryProvider(chatMemoryProvider)
                .tools(shopTools, feedbackTools, voucherTools)
                .toolProvider(mcpToolProvider)
                .build();
        return build;
    }
}
