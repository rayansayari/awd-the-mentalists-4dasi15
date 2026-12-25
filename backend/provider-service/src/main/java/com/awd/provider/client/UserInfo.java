package com.awd.provider.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Vue minimale d'un utilisateur renvoyee par le User Service (GET /api/v1/users/{id}). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record UserInfo(Long id, String name, String lastname, String email, String role, String imageUrl) {

    public boolean isProvider() {
        return "PROVIDER".equalsIgnoreCase(role);
    }
}
