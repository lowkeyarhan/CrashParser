package com.inito.crashParser.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    // Sets the title and description shown in Swagger UI.
    @Bean
    public OpenAPI crashParserOpenApi() {
        return new OpenAPI().info(new Info()
                .title("CrashParser API")
                .description("Upload weekly crash reports, track import batches and browse ranked issues.")
                .version("1.0"));
    }
}
