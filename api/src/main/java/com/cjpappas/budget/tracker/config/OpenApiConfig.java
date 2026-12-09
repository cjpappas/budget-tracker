package com.cjpappas.budget.tracker.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springdoc.core.customizers.OperationCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {
    @Bean
    OpenAPI openApi() {
        return new OpenAPI().info(new Info().title("Budget Tracker API").version("v1"));
    }

    @Bean
    OperationCustomizer operationIds() {
        return (operation, handlerMethod) -> {
            String resource = handlerMethod.getBeanType().getSimpleName().replace("Controller", "");
            return operation.operationId(handlerMethod.getMethod().getName() + resource);
        };
    }
}
