package com.example.shopapi.common.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.CacheControl;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Path;
import java.time.Duration;

@Configuration
public class StaticResourceConfig implements WebMvcConfigurer {

    private final String location;

    public StaticResourceConfig(
            @Value("${app.storage.upload-dir}") String uploadDir
    ) {
        Path root = Path.of(uploadDir).toAbsolutePath().normalize();
        String uri = root.toUri().toString();
        this.location = uri.endsWith("/") ? uri : uri + "/";
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(location)
                .setCacheControl(
                        CacheControl.maxAge(Duration.ofDays(30)).cachePublic()
                );
    }
}