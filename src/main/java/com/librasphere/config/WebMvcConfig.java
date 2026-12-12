package com.librasphere.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

@Configuration
public class WebMvcConfig implements WebMvcConfigurer {

    @Value("${app.upload.covers-dir:./uploads/covers}")
    private String coversDir;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploadPath = Paths.get(coversDir).toAbsolutePath().normalize().toUri().toString();
        registry.addResourceHandler("/uploads/covers/**")
                .addResourceLocations(uploadPath);
    }
}
