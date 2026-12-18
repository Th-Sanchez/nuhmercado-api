package com.nuhmercado.api.shared.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH_SCHEME = "bearerAuth";

    @Bean
    public OpenAPI nuhMercadoOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("NuhMercado API")
                        .version("0.1.0")
                        .description("API REST do NuhMercado para gestão de listas de compras, leitura híbrida de notinhas fiscais e cálculo de melhor custo-benefício entre mercados."))
                .components(new Components()
                        .addSecuritySchemes(BEARER_AUTH_SCHEME, new SecurityScheme()
                                .type(SecurityScheme.Type.HTTP)
                                .scheme("bearer")
                                .bearerFormat("JWT")
                                .description("Informe o access token JWT obtido em /api/v1/auth/login ou /api/v1/auth/register.")));
    }
}
