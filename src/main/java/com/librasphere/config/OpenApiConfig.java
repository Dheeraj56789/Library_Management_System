package com.librasphere.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI libraSphereOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("LibraSphere Smart Library Management System API")
                        .version("1.0.0")
                        .description("REST API for catalog management, circulation, reservations, fines, notifications, and analytics.")
                        .contact(new Contact().name("LibraSphere Engineering")));
    }
}
