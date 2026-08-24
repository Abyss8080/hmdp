package com.hmdp.feedback.controller;

import com.hmdp.feedback.dto.Result;
import com.hmdp.feedback.entity.Feedback;
import com.hmdp.feedback.service.IFeedbackService;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/feedback")
public class FeedbackController {

    @Resource
    private IFeedbackService feedbackService;

    @PostMapping
    public Result submit(@RequestBody Feedback feedback) {
        feedback.setCreateTime(LocalDateTime.now());
        feedback.setStatus(0);
        feedbackService.save(feedback);
        return Result.ok();
    }

    @GetMapping("/list")
    public Result list(@RequestParam(value = "userId", required = false) Long userId) {
        if (userId != null) {
            return Result.ok(feedbackService.lambdaQuery()
                    .eq(Feedback::getUserId, userId)
                    .list());
        }
        return Result.ok(feedbackService.list());
    }
}
