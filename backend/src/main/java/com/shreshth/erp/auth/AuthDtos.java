package com.shreshth.erp.auth;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public final class AuthDtos {

    private AuthDtos() {
    }

    public record LoginRequest(
            @NotBlank @Size(max = 40) String tenantCode,
            @NotBlank @Size(max = 80) String username,
            @NotBlank @Size(min = 4, max = 128) String password
    ) {}

    public record RefreshRequest(
            @NotBlank String refreshToken
    ) {}

    public record LogoutRequest(
            @NotBlank String refreshToken
    ) {}

    public record UserSummary(
            UUID id,
            UUID tenantId,
            String tenantCode,
            String tenantName,
            String username,
            String email,
            String fullName,
            Role role,
            boolean active
    ) {}

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            long expiresInSeconds,
            UserSummary user
    ) {}

    public record UserDto(
            UUID id,
            String username,
            String email,
            String fullName,
            Role role,
            boolean active,
            int failedLoginAttempts,
            Instant lockedUntil,
            Instant createdAt,
            Instant updatedAt
    ) {}

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 80) String username,
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(max = 160) String fullName,
            @NotBlank @Size(min = 8, max = 128) String password,
            @NotNull Role role
    ) {}

    public record UpdateUserRequest(
            @NotBlank @Email @Size(max = 160) String email,
            @NotBlank @Size(max = 160) String fullName,
            @NotNull Role role,
            boolean active
    ) {}

    public record ResetPasswordRequest(
            @NotBlank @Size(min = 8, max = 128) String newPassword
    ) {}
}
