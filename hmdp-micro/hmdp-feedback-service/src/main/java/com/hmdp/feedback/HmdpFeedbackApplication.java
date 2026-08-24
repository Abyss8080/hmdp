package com.hmdp.feedback;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.client.discovery.EnableDiscoveryClient;

@SpringBootApplication
@EnableDiscoveryClient
@MapperScan("com.hmdp.feedback.mapper")
public class HmdpFeedbackApplication {
    public static void main(String[] args) {
        SpringApplication.run(HmdpFeedbackApplication.class, args);
    }
}
