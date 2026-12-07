package br.com.software.api_tarefas.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;

@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("API de Tarefas")
                        .version("1.0.0")
                        .description("""
                                API REST para gerenciamento de tarefas,
                                desenvolvida com Spring Boot.

                                Tecnologias utilizadas:
                                - Spring Web
                                - Spring Data JPA
                                - PostgreSQL
                                - Docker
                                """)
                        .contact(new Contact()
                                .name("Rainer Sacks - COTI Informática")));
    }
}
