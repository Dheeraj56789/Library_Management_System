package com.librasphere.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public final class DashboardDtos {
    private DashboardDtos() {}

    public record MonthlyMetricDto(String month, long issuedCount, long returnedCount) {}

    public record TopBookMetricDto(Long bookId, String title, String isbn, String categoryName, long borrowCount) {}

    public record CategoryMetricDto(Long categoryId, String name, String colorCode, long borrowCount) {}

    public record RecentActivityDto(
            Long id,
            String actorUsername,
            String action,
            String entityType,
            Long entityId,
            String details,
            LocalDateTime createdAt
    ) {}

    public record DashboardSummaryResponse(
            long totalBooks,
            long totalCopies,
            long availableCopies,
            long issuedCopies,
            long registeredMembers,
            long activeReservations,
            long overdueBooks,
            BigDecimal outstandingFines,
            long rangeIssuedBooks,
            long rangeReturnedBooks,
            BigDecimal rangeFinesCollected,
            List<MonthlyMetricDto> monthlyCirculation,
            List<TopBookMetricDto> mostBorrowedBooks,
            List<CategoryMetricDto> popularCategories,
            List<RecentActivityDto> recentActivities,
            List<CirculationDtos.BookLoanResponse> recentTransactions
    ) {}

    public record MemberDashboardResponse(
            MemberDtos.MemberResponse profile,
            long activeLoansCount,
            long overdueLoansCount,
            long activeReservationsCount,
            long unreadNotificationsCount,
            BigDecimal outstandingFinesAmount,
            List<CirculationDtos.BookLoanResponse> activeLoans,
            List<ReservationDtos.ReservationResponse> activeReservations,
            List<CatalogDtos.BookResponse> recommendedBooks
    ) {}
}
