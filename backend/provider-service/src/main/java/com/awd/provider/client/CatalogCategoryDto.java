package com.awd.provider.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.LocalDateTime;

/** DTO representant une categorie exposee par le Service Catalog (GET /api/categories). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record CatalogCategoryDto(
        Long id,
        String name,
        String description,
        LocalDateTime createdAt
) {}
