package com.hmdp.aichat.service;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;

public interface AIChatService {
    String chat(@MemoryId Object userId, @UserMessage String msg);
}
