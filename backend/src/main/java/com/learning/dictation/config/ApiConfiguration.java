package com.learning.dictation.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class ApiConfiguration implements WebMvcConfigurer {
    private final String[] origins;

    public ApiConfiguration(@Value("${app.allowed-origins}") String origins) {
        this.origins = origins.split(",");
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins(origins).allowedMethods("GET", "POST")
                .allowedHeaders("Content-Type", "Range", "X-XSRF-TOKEN").exposedHeaders("Content-Range", "Accept-Ranges")
                .allowCredentials(true);
    }
}
