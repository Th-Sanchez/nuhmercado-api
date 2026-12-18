package com.nuhmercado.api.shared.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI nuhMercadoOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("NuhMercado API")
                        .version("0.1.0")
                        .description("API REST do NuhMercado para gestão de listas de compras, leitura híbrida de notinhas fiscais e cálculo de melhor custo-benefício entre mercados."));
    }
}
