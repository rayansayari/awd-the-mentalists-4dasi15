package com.awd.provider.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** DTO representant une prestation exposee par le Service Catalog (GET /api/services). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogServiceDto(
        Long id,
        String name,
        String description,
        BigDecimal price,
        Integer duration,
        Long categoryId,
        String status,
        LocalDateTime createdAt
) {
    public boolean isAvailable() {
        return "Available".equalsIgnoreCase(status);
    }
}
