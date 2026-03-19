package com.flower.shop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private final AdminAuthInterceptor adminAuthInterceptor;
    private final ClientAuthInterceptor clientAuthInterceptor;

    public WebConfig(AdminAuthInterceptor adminAuthInterceptor, ClientAuthInterceptor clientAuthInterceptor) {
        this.adminAuthInterceptor = adminAuthInterceptor;
        this.clientAuthInterceptor = clientAuthInterceptor;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOriginPatterns("http://localhost:*", "http://127.0.0.1:*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true);
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(adminAuthInterceptor)
                .addPathPatterns("/api/admin/**")
                .excludePathPatterns("/api/admin/auth/**");

        registry.addInterceptor(clientAuthInterceptor)
                .addPathPatterns("/api/client/**")
                .excludePathPatterns("/api/client/auth/**");
    }
}
