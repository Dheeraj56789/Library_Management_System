package com.librasphere.dto;

import com.librasphere.entity.enums.LoanStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public final class CirculationDtos {
    private CirculationDtos() {}

    public record IssueBookRequest(
            @NotNull(message = "Member is required") Long memberId,
            @NotNull(message = "Book copy is required") Long bookCopyId,
            Integer loanDays,
            String notes
    ) {}

    public record ReturnBookRequest(
            Long loanId,
            String identifier,
            String conditionNotes,
            boolean markDamaged,
            boolean markLost,
            String notes
    ) {}

    public record RenewLoanRequest(
            Integer extraDays
    ) {}

    public record BookLoanResponse(
            Long id,
            String loanCode,
            Long memberId,
            String memberCode,
            String memberName,
            String memberEmail,
            Long bookId,
            String bookTitle,
            String bookIsbn,
            Long bookCopyId,
            String copyCode,
            String barcode,
            String issuedByName,
            String returnedToName,
            LocalDateTime issueDate,
            LocalDateTime dueDate,
            LocalDateTime returnDate,
            Integer renewalCount,
            Integer maxRenewals,
            LoanStatus status,
            long overdueDays,
            BigDecimal estimatedOrAssessedFine,
            String notes
    ) {}

    public record ReturnPreviewResponse(
            BookLoanResponse loan,
            long overdueDays,
            BigDecimal dailyFineRate,
            BigDecimal estimatedFineAmount,
            boolean hasWaitingReservation
    ) {}
}
