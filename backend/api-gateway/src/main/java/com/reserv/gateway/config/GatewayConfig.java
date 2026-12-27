package com.reserv.gateway.config;

import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class GatewayConfig {

    @Bean
    public RouteLocator customRouteLocator(RouteLocatorBuilder builder) {
        return builder.routes()
                .route("booking-service", r -> r
                        .path("/api/bookings/**")
                        .uri("lb://booking-service"))
                .route("provider-service", r -> r
                        .path("/api/providers/**", "/api/skills/**")
                        .uri("lb://provider-service"))
                .route("user-service", r -> r
                        .path("/api/v1/users/**", "/api/v1/auth/**")
                        .uri("lb://user-service"))
                .route("review-service", r -> r
                        .path("/api/reviews/**")
                        .uri("lb://review-service"))
                .route("catalogue-service", r -> r
                        .path("/api/services/**", "/api/categories/**")
                        .uri("lb://catalogue-service"))
                .route("payment-service", r -> r
                        .path("/api/payments/**")
                        .uri("lb://payment-service"))
                .route("notification-service", r -> r
                        .path("/api/notifications/**")
                        .uri("lb://notification-service"))
                .build();
    }
}
