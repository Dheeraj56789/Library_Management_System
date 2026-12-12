package com.librasphere.dto;

import com.librasphere.entity.enums.MembershipStatus;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public final class MemberDtos {
    private MemberDtos() {}

    public record MemberResponse(
            Long id,
            Long userId,
            String username,
            String email,
            String fullName,
            String phone,
            String memberCode,
            String address,
            LocalDate dateOfBirth,
            LocalDate membershipStartDate,
            LocalDate membershipExpiryDate,
            MembershipStatus membershipStatus,
            Integer maxBorrowLimit,
            long activeLoanCount,
            BigDecimal outstandingFineAmount,
            String notes,
            LocalDateTime createdAt
    ) {}

    public record CreateMemberRequest(
            @NotBlank @Size(min = 3, max = 50) String username,
            @NotBlank @Email String email,
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @Size(max = 30) String phone,
            @NotBlank @Size(min = 8, max = 100) String password,
            @Size(max = 255) String address,
            LocalDate dateOfBirth,
            LocalDate membershipStartDate,
            LocalDate membershipExpiryDate,
            @Min(1) @Max(20) Integer maxBorrowLimit,
            String notes
    ) {}

    public record UpdateMemberRequest(
            @NotBlank @Size(min = 2, max = 120) String fullName,
            @NotBlank @Email String email,
            @Size(max = 30) String phone,
            @Size(max = 255) String address,
            LocalDate dateOfBirth,
            @NotNull LocalDate membershipExpiryDate,
            @NotNull MembershipStatus membershipStatus,
            @NotNull @Min(1) @Max(20) Integer maxBorrowLimit,
            String notes
    ) {}

    public record MemberStatusUpdateRequest(
            @NotNull MembershipStatus membershipStatus,
            String notes
    ) {}
}
