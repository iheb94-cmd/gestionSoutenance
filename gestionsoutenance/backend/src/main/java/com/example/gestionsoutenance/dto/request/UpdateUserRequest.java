package com.example.gestionsoutenance.dto.request;

public record UpdateUserRequest(
        String nom,
        String prenom,
        String email
) {}
