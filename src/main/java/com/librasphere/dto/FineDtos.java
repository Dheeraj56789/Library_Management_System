package com.librasphere.dto;

import com.librasphere.entity.enums.FineStatus;
import com.librasphere.entity.enums.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class FineDtos {
    private FineDtos() {}

    public record FinePaymentResponse(
            Long id,
            String paymentReference,
            BigDecimal amount,
            PaymentMethod paymentMethod,
            String receivedByName,
            String notes,
            LocalDateTime paidAt
    ) {}

    public record FineResponse(
            Long id,
            String fineCode,
            Long loanId,
            String loanCode,
            String bookTitle,
            String copyCode,
            Long memberId,
            String memberCode,
            String memberName,
            Integer overdueDays,
            BigDecimal dailyRate,
            BigDecimal amount,
            BigDecimal paidAmount,
            BigDecimal remainingBalance,
            FineStatus status,
            String reason,
            String waivedByName,
            LocalDateTime createdAt,
            List<FinePaymentResponse> payments
    ) {}

    public record RecordFinePaymentRequest(
            @NotNull @DecimalMin(value = "0.01", message = "Payment amount must be positive")
            BigDecimal amount,
            @NotNull(message = "Payment method is required")
            PaymentMethod paymentMethod,
            String notes
    ) {}

    public record WaiveFineRequest(
            @NotBlank(message = "Reason for waiving fine is required")
            String reason
    ) {}
}
