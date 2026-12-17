package com.carebridge.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configures Springdoc OpenAPI / Swagger UI metadata for CareBridge REST endpoints.
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI careBridgeOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("CareBridge API")
                        .description("AI-powered trusted local assistance platform")
                        .version("1.0")
                        .contact(new Contact()
                                .name("CareBridge Platform Team")
                                .email("support@carebridge.local")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Local Development Server")
                ));
    }
}
