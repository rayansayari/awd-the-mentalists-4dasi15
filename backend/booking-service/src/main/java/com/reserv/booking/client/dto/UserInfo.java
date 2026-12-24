package com.reserv.booking.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Vue minimale d'un utilisateur renvoyée par le User Service (GET /api/v1/users/{id}).
 */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonIgnoreProperties(ignoreUnknown = true)
public class UserInfo {

    private Long id;
    private String name;
    private String lastname;
    private String email;
    private String role;

    public boolean isClient() {
        return "CLIENT".equalsIgnoreCase(role);
    }
}
