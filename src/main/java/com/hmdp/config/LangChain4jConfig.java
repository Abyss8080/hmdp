package com.hmdp.config;

import com.hmdp.aichat.RedisChatMemoryStore;
import dev.langchain4j.community.model.dashscope.QwenChatModel;
import dev.langchain4j.memory.chat.ChatMemoryProvider;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.annotation.Resource;
import java.util.List;

@Configuration
public class LangChain4jConfig {
    @Resource
    private RedisChatMemoryStore redisChatMemoryStore;

    @Value("${langchain4j.dashscope.api-key}")
    private String apiKey;

    @Value("${langchain4j.dashscope.model-name}")
    private String modelName;

    @Bean
    public ChatMemoryProvider chatMemoryProvider() {
        return memoryId -> MessageWindowChatMemory.builder()
                .id(memoryId)
                .maxMessages(20) // 最多保存20轮上下文
                .chatMemoryStore(redisChatMemoryStore) // 绑定Redis实现
                .build();
    }

    @Bean
    public ChatModel qwenChatModel() {
        ChatModel qwenChatModel = QwenChatModel.builder()
                .apiKey(apiKey)
                .modelName(modelName)
                .enableSearch(true)
                .maxTokens(4096)
//                .temperature(0.7F)
//                .stops(List.of("hello"))
                .build();
        return qwenChatModel;
    }
}