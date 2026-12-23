package com.awd.provider.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers le User Service (GET /api/v1/users/{id}).
 * En profil "integration", url est vide : resolution dynamique via Eureka + LoadBalancer (http://user-service).
 */
@FeignClient(name = "user-service", url = "${user-service.url:${user.service.url:}}")
public interface UserFeignClient {

    @GetMapping("/api/v1/users/{id}")
    UserInfo getUserById(@PathVariable("id") Long id);
}
