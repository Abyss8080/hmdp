package com.hmdp.feedback.service.impl;

import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.hmdp.feedback.entity.Feedback;
import com.hmdp.feedback.mapper.FeedbackMapper;
import com.hmdp.feedback.service.IFeedbackService;
import org.springframework.stereotype.Service;

@Service
public class FeedbackServiceImpl extends ServiceImpl<FeedbackMapper, Feedback> implements IFeedbackService {
}
