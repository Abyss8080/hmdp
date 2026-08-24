package com.hmdp.aichat.client;

import com.hmdp.aichat.dto.Result;
import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;

@Component
public class FeedbackServiceClientFallbackFactory implements FallbackFactory<FeedbackServiceClient> {
    @Override
    public FeedbackServiceClient create(Throwable cause) {
        return new FeedbackServiceClient() {
            @Override
            public Result submitFeedback(String body) {
                return Result.fail("反馈服务暂不可用，请稍后再试");
            }
        };
    }
}
