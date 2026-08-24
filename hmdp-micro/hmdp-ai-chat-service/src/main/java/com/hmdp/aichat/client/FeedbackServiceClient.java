package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "hmdp-feedback-service", fallbackFactory = FeedbackServiceClientFallbackFactory.class)
public interface FeedbackServiceClient {

    @PostMapping("/api/feedback")
    Result submitFeedback(@RequestBody String body);
}
