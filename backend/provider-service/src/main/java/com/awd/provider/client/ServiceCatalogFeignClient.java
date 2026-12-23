package com.awd.provider.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

/**
 * Client OpenFeign vers le Catalogue Service (/api/services et /api/categories).
 * En profil "integration", url est vide : resolution dynamique via Eureka + LoadBalancer (http://catalogue-service).
 */
@FeignClient(name = "catalogue-service", url = "${service-catalog.url:}")
public interface ServiceCatalogFeignClient {

    @GetMapping("/api/services")
    List<CatalogServiceDto> getServices(@RequestParam(value = "includeUnavailable", defaultValue = "false") boolean includeUnavailable);

    @GetMapping("/api/services/{id}")
    CatalogServiceDto getServiceById(@PathVariable("id") Long id);

    @GetMapping("/api/categories")
    List<CatalogCategoryDto> getCategories();

    @GetMapping("/api/categories/{id}")
    CatalogCategoryDto getCategoryById(@PathVariable("id") Long id);
}
