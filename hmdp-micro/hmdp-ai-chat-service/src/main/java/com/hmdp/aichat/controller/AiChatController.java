package com.hmdp.aichat.controller;

import com.hmdp.aichat.dto.ChatRequest;
import com.hmdp.aichat.dto.Result;
import com.hmdp.aichat.service.AIChatService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;

@RestController
@RequestMapping("/api/chat")
public class AiChatController {

    @Resource
    private AIChatService aiChatService;

    @PostMapping
    public Result chat(@RequestBody ChatRequest request,
                       @RequestHeader("X-User-Id") Long userId) {
        if (request.getMessage() == null || request.getMessage().isBlank()) {
            return Result.fail("消息不能为空");
        }
        String reply = aiChatService.chat(userId, request.getMessage());
        return Result.ok(reply);
    }
}
