package com.bloodbridge.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AdminRateLimitConfiguration implements WebMvcConfigurer {

    private final AdminRateLimitInterceptor adminRateLimitInterceptor;

    public AdminRateLimitConfiguration(AdminRateLimitInterceptor adminRateLimitInterceptor) {
        this.adminRateLimitInterceptor = adminRateLimitInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminRateLimitInterceptor).addPathPatterns("/api/admin/**");
    }
}
