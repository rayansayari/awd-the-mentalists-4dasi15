package com.awd.provider.config;

import com.awd.provider.exception.BadRequestException;
import com.awd.provider.exception.ForbiddenException;
import com.awd.provider.exception.ResourceNotFoundException;
import com.awd.provider.exception.ServiceUnavailableException;
import feign.RequestInterceptor;
import feign.Response;
import feign.Target;
import feign.codec.ErrorDecoder;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Configuration OpenFeign : active les clients Feign, relaye le header Authorization
 * Bearer uniquement vers le User Service, et traduit les codes HTTP d'erreur en exceptions metier.
 */
@Configuration
@EnableFeignClients(basePackages = "com.awd.provider.client")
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
                if (authHeader != null && authHeader.regionMatches(true, 0, "Bearer ", 0, 7)
                        && authHeader.trim().length() > 7) {
                    template.header(HttpHeaders.AUTHORIZATION, authHeader.trim());
                }
            }
        };
    }

    @Bean
    public ErrorDecoder feignErrorDecoder() {
        ErrorDecoder defaultDecoder = new ErrorDecoder.Default();
        return (String methodKey, Response response) -> {
            int status = response.status();
            return switch (status) {
                case 400 -> new BadRequestException("Requete invalide vers le service distant (" + methodKey + ")");
                case 401, 403 -> new ForbiddenException("Acces refuse par le service distant (" + methodKey + ")");
                case 404 -> new ResourceNotFoundException("Ressource introuvable sur le service distant (" + methodKey + ")");
                case 500, 502, 503, 504 -> new ServiceUnavailableException(
                        "Service distant indisponible (HTTP " + status + ") pour " + methodKey);
                default -> defaultDecoder.decode(methodKey, response);
            };
        };
    }
}
