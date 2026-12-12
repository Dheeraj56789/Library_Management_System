package com.librasphere.service;

import com.librasphere.dto.CatalogDtos;
import com.librasphere.dto.CirculationDtos;
import com.librasphere.dto.DashboardDtos;
import com.librasphere.dto.ReservationDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.entity.enums.ReservationStatus;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class DashboardService {

    private static final List<LoanStatus> ACTIVE_LOAN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);
    private static final List<ReservationStatus> ACTIVE_RES_STATUSES =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY_FOR_PICKUP);

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final MemberRepository memberRepository;
    private final BookLoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final FinePaymentRepository finePaymentRepository;
    private final AuditLogRepository auditLogRepository;
    private final NotificationRepository notificationRepository;
    private final SettingsService settingsService;
    private final EntityMapper mapper;

    public DashboardService(BookRepository bookRepository,
                            BookCopyRepository bookCopyRepository,
                            MemberRepository memberRepository,
                            BookLoanRepository loanRepository,
                            ReservationRepository reservationRepository,
                            FineRepository fineRepository,
                            FinePaymentRepository finePaymentRepository,
                            AuditLogRepository auditLogRepository,
                            NotificationRepository notificationRepository,
                            SettingsService settingsService,
                            EntityMapper mapper) {
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.memberRepository = memberRepository;
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.finePaymentRepository = finePaymentRepository;
        this.auditLogRepository = auditLogRepository;
        this.notificationRepository = notificationRepository;
        this.settingsService = settingsService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public DashboardDtos.DashboardSummaryResponse getStaffDashboard(LocalDate fromDate, LocalDate toDate) {
        LocalDate effectiveTo = toDate != null ? toDate : LocalDate.now();
        LocalDate effectiveFrom = fromDate != null ? fromDate : effectiveTo.minusDays(29);
        LocalDateTime fromDt = effectiveFrom.atStartOfDay();
        LocalDateTime toDt = effectiveTo.plusDays(1).atStartOfDay().minusNanos(1);

        long totalBooks = bookRepository.countByArchivedFalse();
        long totalCopies = bookCopyRepository.count();
        long availableCopies = bookCopyRepository.countByStatus(CopyStatus.AVAILABLE);
        long issuedCopies = bookCopyRepository.countByStatus(CopyStatus.ISSUED);
        long registeredMembers = memberRepository.count();
        long activeReservations = reservationRepository.countByStatusIn(ACTIVE_RES_STATUSES);
        long overdueBooks = loanRepository.countOverdueLoans(LocalDateTime.now());
        BigDecimal outstandingFines = fineRepository.sumTotalOutstandingFines();

        long rangeIssued = loanRepository.countIssuedBetween(fromDt, toDt);
        long rangeReturned = loanRepository.countReturnedBetween(fromDt, toDt);
        BigDecimal rangeFinesCollected = finePaymentRepository.sumCashCollectedBetween(fromDt, toDt);

        List<DashboardDtos.MonthlyMetricDto> monthlyCirculation = buildMonthlySeries(6);
        List<DashboardDtos.TopBookMetricDto> topBooks = loanRepository.findMostBorrowedBooks(fromDt, toDt, 6)
                .stream()
                .map(row -> new DashboardDtos.TopBookMetricDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        ((Number) row[4]).longValue()
                ))
                .toList();

        List<DashboardDtos.CategoryMetricDto> popularCategories = loanRepository.findPopularCategories(fromDt, toDt)
                .stream()
                .map(row -> new DashboardDtos.CategoryMetricDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        ((Number) row[3]).longValue()
                ))
                .toList();

        List<DashboardDtos.RecentActivityDto> recentActivities = auditLogRepository
                .findAll(PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent()
                .stream()
                .map(a -> new DashboardDtos.RecentActivityDto(
                        a.getId(), a.getActorUsername(), a.getAction(), a.getEntityType(),
                        a.getEntityId(), a.getDetails(), a.getCreatedAt()
                ))
                .toList();

        int maxRenewals = settingsService.getInt("max_renewals", 2);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        List<CirculationDtos.BookLoanResponse> recentTransactions = loanRepository
                .searchLoans(null, null, null, null, null, PageRequest.of(0, 8, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent()
                .stream()
                .map(l -> mapper.toLoanResponse(l, maxRenewals, dailyRate))
                .toList();

        return new DashboardDtos.DashboardSummaryResponse(
                totalBooks,
                totalCopies,
                availableCopies,
                issuedCopies,
                registeredMembers,
                activeReservations,
                overdueBooks,
                outstandingFines != null ? outstandingFines : BigDecimal.ZERO,
                rangeIssued,
                rangeReturned,
                rangeFinesCollected != null ? rangeFinesCollected : BigDecimal.ZERO,
                monthlyCirculation,
                topBooks,
                popularCategories,
                recentActivities,
                recentTransactions
        );
    }

    @Transactional(readOnly = true)
    public DashboardDtos.MemberDashboardResponse getMemberDashboard(AppUser user) {
        Member member = memberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found."));

        int maxRenewals = settingsService.getInt("max_renewals", 2);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));

        List<CirculationDtos.BookLoanResponse> activeLoans = loanRepository
                .searchLoans(member.getId(), null, null, null, null,
                        PageRequest.of(0, 20, Sort.by(Sort.Direction.ASC, "dueDate")))
                .getContent()
                .stream()
                .filter(l -> ACTIVE_LOAN_STATUSES.contains(l.getStatus()))
                .map(l -> mapper.toLoanResponse(l, maxRenewals, dailyRate))
                .toList();

        long overdueCount = activeLoans.stream()
                .filter(l -> l.status() == LoanStatus.OVERDUE || l.overdueDays() > 0)
                .count();

        List<ReservationDtos.ReservationResponse> activeReservations = reservationRepository
                .searchReservations(member.getId(), null, null, null, null,
                        PageRequest.of(0, 20, Sort.by(Sort.Direction.DESC, "reservedAt")))
                .getContent()
                .stream()
                .filter(r -> ACTIVE_RES_STATUSES.contains(r.getStatus()))
                .map(mapper::toReservationResponse)
                .toList();

        long unreadNotifications = notificationRepository.countByUserIdAndIsReadFalse(user.getId());
        BigDecimal outstandingFines = fineRepository.sumOutstandingByMemberId(member.getId());

        List<CatalogDtos.BookResponse> recommended = bookRepository
                .findPopularBooks(PageRequest.of(0, 4))
                .getContent()
                .stream()
                .map(mapper::toBookResponse)
                .toList();

        return new DashboardDtos.MemberDashboardResponse(
                mapper.toMemberResponse(member),
                activeLoans.size(),
                overdueCount,
                activeReservations.size(),
                unreadNotifications,
                outstandingFines != null ? outstandingFines : BigDecimal.ZERO,
                activeLoans,
                activeReservations,
                recommended
        );
    }

    private List<DashboardDtos.MonthlyMetricDto> buildMonthlySeries(int months) {
        YearMonth current = YearMonth.now();
        YearMonth start = current.minusMonths(months - 1L);
        LocalDateTime startDt = start.atDay(1).atStartOfDay();

        Map<String, Long> issuedMap = new HashMap<>();
        for (Object[] row : loanRepository.countMonthlyIssuedSince(startDt)) {
            issuedMap.put((String) row[0], ((Number) row[1]).longValue());
        }

        Map<String, Long> returnedMap = new HashMap<>();
        for (Object[] row : loanRepository.countMonthlyReturnedSince(startDt)) {
            returnedMap.put((String) row[0], ((Number) row[1]).longValue());
        }

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM");
        List<DashboardDtos.MonthlyMetricDto> series = new ArrayList<>();
        for (int i = 0; i < months; i++) {
            YearMonth ym = start.plusMonths(i);
            String key = ym.format(fmt);
            series.add(new DashboardDtos.MonthlyMetricDto(
                    key,
                    issuedMap.getOrDefault(key, 0L),
                    returnedMap.getOrDefault(key, 0L)
            ));
        }
        return series;
    }
}
