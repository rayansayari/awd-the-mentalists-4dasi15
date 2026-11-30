package com.reserv.payment.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI paymentOpenAPI() {
        return new OpenAPI().info(new Info()
                .title("RE'SERV - Payment Service API")
                .description("Gestion des paiements, remboursements et factures de la plateforme RE'SERV. "
                        + "Le paiement est simulé : un montant supérieur à 10 000 est refusé (402).")
                .version("1.0.0")
                .contact(new Contact().name("Youssef Gomri")));
    }
}