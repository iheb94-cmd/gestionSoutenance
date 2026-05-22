package com.example.gestionsoutenance.dto.response;

import com.example.gestionsoutenance.enums.Role;

public record AuthResponse(
        String token,
        Role role,
        Long userId,
        Long expiresIn  // seconds (86400 = 24h)
) {}
