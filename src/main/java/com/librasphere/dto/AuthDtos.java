package com.librasphere.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

public final class AuthDtos {
    private AuthDtos() {}

    public record LoginRequest(
            @NotBlank(message = "Username or email is required")
            String usernameOrEmail,
            @NotBlank(message = "Password is required")
            String password
    ) {}

    public record RegisterRequest(
            @NotBlank(message = "Username is required")
            @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters")
            @Pattern(regexp = "^[a-zA-Z0-9._-]+$", message = "Username may only contain letters, numbers, dots, underscores, and hyphens")
            String username,
            @NotBlank(message = "Email is required")
            @Email(message = "Please enter a valid email address")
            String email,
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120, message = "Full name must be between 2 and 120 characters")
            String fullName,
            @Size(max = 30)
            String phone,
            @Size(max = 255)
            String address,
            LocalDate dateOfBirth,
            @NotBlank(message = "Password is required")
            @Size(min = 8, max = 100, message = "Password must be at least 8 characters")
            String password
    ) {}

    public record ChangePasswordRequest(
            @NotBlank(message = "Current password is required")
            String currentPassword,
            @NotBlank(message = "New password is required")
            @Size(min = 8, max = 100, message = "New password must be at least 8 characters")
            String newPassword
    ) {}

    public record UpdateProfileRequest(
            @NotBlank(message = "Full name is required")
            @Size(min = 2, max = 120)
            String fullName,
            @NotBlank(message = "Email is required")
            @Email(message = "Please enter a valid email address")
            String email,
            @Size(max = 30)
            String phone,
            @Size(max = 255)
            String address,
            LocalDate dateOfBirth
    ) {}

    public record AuthUserResponse(
            Long id,
            String username,
            String email,
            String fullName,
            String phone,
            String avatarUrl,
            Set<String> roles,
            Long memberId,
            String memberCode,
            String membershipStatus,
            LocalDate membershipExpiryDate,
            Integer maxBorrowLimit,
            String address,
            LocalDate dateOfBirth,
            LocalDateTime lastLoginAt
    ) {}

    public record MessageResponse(String message) {}
}
