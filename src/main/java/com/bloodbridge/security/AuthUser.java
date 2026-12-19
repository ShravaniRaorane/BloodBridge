package com.bloodbridge.security;

import java.util.UUID;

public record AuthUser(UUID id, String email, String role) {

    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(role);
    }

    public boolean isSeeker() {
        return "seeker".equalsIgnoreCase(role);
    }
}
