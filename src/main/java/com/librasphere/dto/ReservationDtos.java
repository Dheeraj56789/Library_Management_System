package com.librasphere.dto;

import com.librasphere.entity.enums.ReservationStatus;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDateTime;

public final class ReservationDtos {
    private ReservationDtos() {}

    public record CreateReservationRequest(
            @NotNull(message = "Book ID is required") Long bookId,
            Long memberId
    ) {}

    public record ReservationResponse(
            Long id,
            String reservationCode,
            Long bookId,
            String bookTitle,
            String bookIsbn,
            String coverImageUrl,
            Long memberId,
            String memberCode,
            String memberName,
            Long assignedCopyId,
            String assignedCopyCode,
            String assignedBarcode,
            Integer queuePosition,
            ReservationStatus status,
            LocalDateTime reservedAt,
            LocalDateTime readyAt,
            LocalDateTime expiresAt,
            LocalDateTime completedAt,
            LocalDateTime cancelledAt
    ) {}
}
