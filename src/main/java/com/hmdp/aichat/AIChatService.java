package com.hmdp.aichat;

import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.SystemMessage;
import dev.langchain4j.service.UserMessage;

public interface AIChatService {
    //@SystemMessage(fromResource = "system_message.txt")

    String chat(@MemoryId Object userId,
                @UserMessage String msg);
}
