package com.roomit.roomit.global.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI roomitOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Roomit API")
                        .description("Roomit API 문서")
                        .version("v1"));
    }
}
