package com.librasphere.dto;

import jakarta.validation.constraints.NotBlank;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class SettingDtos {
    private SettingDtos() {}

    public record LibrarySettingDto(
            Long id,
            String settingKey,
            String settingValue,
            String valueType,
            String description,
            LocalDateTime updatedAt
    ) {}

    public record UpdateSettingRequest(
            @NotBlank(message = "Setting value cannot be blank")
            String settingValue
    ) {}

    public record AuditLogDto(
            Long id,
            String actorUsername,
            String action,
            String entityType,
            Long entityId,
            String details,
            String ipAddress,
            LocalDateTime createdAt
    ) {}

    public record ActiveMemberReportDto(
            Long memberId,
            String memberCode,
            String fullName,
            String email,
            long loanCount
    ) {}

    public record InventoryReportRow(
            Long bookId,
            String title,
            String isbn,
            String categoryName,
            String authors,
            long totalCopies,
            long availableCopies,
            long issuedCopies,
            long reservedCopies,
            long lostOrDamagedCopies
    ) {}

    public record FineCollectionSummary(
            BigDecimal totalOutstanding,
            BigDecimal collectedInRange,
            long unpaidFineCount,
            long partiallyPaidFineCount,
            long paidFineCount,
            long waivedFineCount
    ) {}
}
