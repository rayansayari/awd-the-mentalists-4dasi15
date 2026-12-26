package com.reserv.catalogue.client;

import com.reserv.catalogue.client.dto.UserDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Client OpenFeign vers user-service.
 * En profil integration, url est vide : resolution dynamique via Eureka + LoadBalancer (http://user-service).
 */
@FeignClient(name = "user-service", url = "${user-service.url:}")
public interface UserClient {

    @GetMapping("/api/v1/users/me")
    UserDto getCurrentUser();

    @GetMapping("/api/v1/users/{id}")
    UserDto getUserById(@PathVariable("id") Long id);
}
