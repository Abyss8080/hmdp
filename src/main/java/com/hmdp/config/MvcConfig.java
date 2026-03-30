package com.hmdp.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import javax.annotation.Resource;

@Configuration
public class MvcConfig implements WebMvcConfigurer {

    @Resource
    private RefreshTokenInterceptor refreshTokenInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(refreshTokenInterceptor).addPathPatterns("/**").order(0);
        registry.addInterceptor(new LoginInterceptor())
               .excludePathPatterns(
                       "/user/code",
                       "/user/login",
                       "/blog/hot",
                       "/shop/**",
                       "/shop-type/**",
                       "/upload/**",
                       "/voucher/**")
                .order(1);
    }
}
