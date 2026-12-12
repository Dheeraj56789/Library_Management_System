package com.librasphere.dto;

import com.librasphere.entity.enums.RoleName;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.util.Set;

public final class UserDtos {
    private UserDtos() {}

    public record UserSummaryResponse(
            Long id,
            String username,
            String email,
            String fullName,
            String phone,
            boolean enabled,
            boolean accountLocked,
            Set<String> roles,
            LocalDateTime lastLoginAt,
            LocalDateTime createdAt
    ) {}

    public record CreateUserRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @Size(max = 30) String phone,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotEmpty Set<RoleName> roles,
            boolean enabled
    ) {}

    public record UpdateUserRequest(
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @Size(max = 30) String phone,
            @NotEmpty Set<RoleName> roles,
            boolean enabled,
            boolean accountLocked
    ) {}
}
