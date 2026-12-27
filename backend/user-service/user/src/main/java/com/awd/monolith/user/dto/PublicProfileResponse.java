package com.awd.monolith.user.dto;

import com.awd.monolith.user.entity.User;

/**
 * Public identity of a professional. Never contains the email or any other private data.
 */
public record PublicProfileResponse(Long id, String name, String lastname) {

    public static PublicProfileResponse from(User user) {
        return new PublicProfileResponse(user.getId(), user.getName(), user.getLastname());
    }
}
