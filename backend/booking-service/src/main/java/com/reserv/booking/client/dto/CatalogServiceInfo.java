package com.reserv.booking.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Vue minimale d'une prestation renvoyée par le Service Catalogue (GET /api/services/{id}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class CatalogServiceInfo {

    private Long id;
    private String name;
    private BigDecimal price;
    private Integer duration;
    private Long categoryId;
    private String status;

    public boolean isAvailable() {
        return "AVAILABLE".equalsIgnoreCase(status);
    }
}
