package com.reserv.catalogue.client;

import com.reserv.catalogue.client.dto.ProviderPublicProfileDto;
import com.reserv.catalogue.client.dto.ProviderSkillDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.List;

/**
 * Client OpenFeign vers provider-service.
 * En profil integration, url est vide : resolution dynamique via Eureka + LoadBalancer (http://provider-service).
 */
@FeignClient(name = "provider-service", url = "${provider-service.url:}")
public interface ProviderClient {

    @GetMapping("/api/providers/{id}/public-profile")
    ProviderPublicProfileDto getPublicProfile(@PathVariable("id") Long id);

    @GetMapping("/api/skills")
    List<ProviderSkillDto> getAllSkills();
}
