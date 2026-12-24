package com.reserv.catalogue.config;

import feign.RequestInterceptor;
import feign.Target;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Configuration OpenFeign du Service Catalogue.
 * Relaye le header Authorization Bearer uniquement vers user-service.
 */
@Configuration
public class FeignConfig {

    private static final String USER_SERVICE_CLIENT_NAME = "user-service";

    @Bean
    public RequestInterceptor authorizationForwardingInterceptor() {
        return template -> {
            Target<?> target = template.feignTarget();
            if (target != null && !USER_SERVICE_CLIENT_NAME.equalsIgnoreCase(target.name())) {
                return;
            }
            RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
            if (attrs instanceof ServletRequestAttributes sra) {
                HttpServletRequest request = sra.getRequest();
                String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
                if (authHeader != null
                        && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)
                        && authHeader.trim().length() > 7) {
                    template.header(HttpHeaders.AUTHORIZATION, authHeader.trim());
                }
            }
        };
    }
}
