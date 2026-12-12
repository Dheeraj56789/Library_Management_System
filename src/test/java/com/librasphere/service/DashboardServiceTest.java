package com.librasphere.service;

import com.librasphere.dto.DashboardDtos;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock private BookRepository bookRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private BookLoanRepository loanRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private FineRepository fineRepository;
    @Mock private FinePaymentRepository finePaymentRepository;
    @Mock private AuditLogRepository auditLogRepository;
    @Mock private NotificationRepository notificationRepository;
    @Mock private SettingsService settingsService;
    @Mock private EntityMapper mapper;

    @Test
    void staffDashboardAggregatesRealRepositoryMetrics() {
        DashboardService service = new DashboardService(bookRepository, bookCopyRepository, memberRepository,
                loanRepository, reservationRepository, fineRepository, finePaymentRepository,
                auditLogRepository, notificationRepository, settingsService, mapper);

        when(bookRepository.countByArchivedFalse()).thenReturn(24L);
        when(bookCopyRepository.count()).thenReturn(60L);
        when(bookCopyRepository.countByStatus(CopyStatus.AVAILABLE)).thenReturn(42L);
        when(bookCopyRepository.countByStatus(CopyStatus.ISSUED)).thenReturn(15L);
        when(memberRepository.count()).thenReturn(18L);
        when(reservationRepository.countByStatusIn(any())).thenReturn(3L);
        when(loanRepository.countOverdueLoans(any())).thenReturn(2L);
        when(fineRepository.sumTotalOutstandingFines()).thenReturn(new BigDecimal("19.50"));
        when(loanRepository.countIssuedBetween(any(), any())).thenReturn(12L);
        when(loanRepository.countReturnedBetween(any(), any())).thenReturn(9L);
        when(finePaymentRepository.sumCashCollectedBetween(any(), any())).thenReturn(new BigDecimal("12.00"));
        when(loanRepository.countMonthlyIssuedSince(any())).thenReturn(List.of());
        when(loanRepository.countMonthlyReturnedSince(any())).thenReturn(List.of());
        when(loanRepository.findMostBorrowedBooks(any(), any(), anyInt())).thenReturn(List.of());
        when(loanRepository.findPopularCategories(any(), any())).thenReturn(List.of());
        when(auditLogRepository.findAll(any(org.springframework.data.domain.Pageable.class))).thenReturn(Page.empty());
        when(loanRepository.searchLoans(any(), any(), any(), any(), any(), any())).thenReturn(Page.empty());

        DashboardDtos.DashboardSummaryResponse summary = service.getStaffDashboard(
                LocalDate.now().minusDays(7), LocalDate.now());

        assertEquals(24L, summary.totalBooks());
        assertEquals(60L, summary.totalCopies());
        assertEquals(42L, summary.availableCopies());
        assertEquals(15L, summary.issuedCopies());
        assertEquals(18L, summary.registeredMembers());
        assertEquals(2L, summary.overdueBooks());
        assertEquals(0, new BigDecimal("19.50").compareTo(summary.outstandingFines()));
        assertEquals(6, summary.monthlyCirculation().size());
    }
}
