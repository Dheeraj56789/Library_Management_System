package com.librasphere.service;

import com.librasphere.dto.CirculationDtos;
import com.librasphere.dto.DashboardDtos;
import com.librasphere.dto.FineDtos;
import com.librasphere.dto.ReservationDtos;
import com.librasphere.dto.SettingDtos;
import com.librasphere.entity.Book;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.entity.enums.FineStatus;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
public class ReportService {

    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final BookLoanRepository loanRepository;
    private final FineRepository fineRepository;
    private final FinePaymentRepository finePaymentRepository;
    private final ReservationRepository reservationRepository;
    private final DashboardService dashboardService;
    private final SettingsService settingsService;
    private final EntityMapper mapper;

    public ReportService(BookRepository bookRepository,
                         BookCopyRepository bookCopyRepository,
                         BookLoanRepository loanRepository,
                         FineRepository fineRepository,
                         FinePaymentRepository finePaymentRepository,
                         ReservationRepository reservationRepository,
                         DashboardService dashboardService,
                         SettingsService settingsService,
                         EntityMapper mapper) {
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.loanRepository = loanRepository;
        this.fineRepository = fineRepository;
        this.finePaymentRepository = finePaymentRepository;
        this.reservationRepository = reservationRepository;
        this.dashboardService = dashboardService;
        this.settingsService = settingsService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public List<SettingDtos.InventoryReportRow> getInventoryReport(String search) {
        String normalized = (search == null || search.isBlank()) ? null : search.trim();
        List<Book> books = bookRepository.searchCatalog(normalized, null, null, false, false,
                PageRequest.of(0, 500, Sort.by("title"))).getContent();
        return books.stream().map(b -> {
            long total = bookCopyRepository.countByBookId(b.getId());
            long avail = bookCopyRepository.countByBookIdAndStatus(b.getId(), CopyStatus.AVAILABLE);
            long issued = bookCopyRepository.countByBookIdAndStatus(b.getId(), CopyStatus.ISSUED);
            long reserved = bookCopyRepository.countByBookIdAndStatus(b.getId(), CopyStatus.RESERVED);
            long lostOrDamaged = bookCopyRepository.countByBookIdAndStatus(b.getId(), CopyStatus.LOST)
                    + bookCopyRepository.countByBookIdAndStatus(b.getId(), CopyStatus.DAMAGED);
            String authors = b.getAuthors().stream().map(a -> a.getName()).sorted().collect(Collectors.joining(", "));
            return new SettingDtos.InventoryReportRow(
                    b.getId(), b.getTitle(), b.getIsbn(), b.getCategory().getName(), authors,
                    total, avail, issued, reserved, lostOrDamaged
            );
        }).toList();
    }

    @Transactional(readOnly = true)
    public List<DashboardDtos.MonthlyMetricDto> getMonthlyCirculationReport(LocalDate fromDate, LocalDate toDate) {
        return dashboardService.getStaffDashboard(fromDate, toDate).monthlyCirculation();
    }

    @Transactional(readOnly = true)
    public List<DashboardDtos.TopBookMetricDto> getMostBorrowedBooks(LocalDate fromDate, LocalDate toDate, int limit) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return loanRepository.findMostBorrowedBooks(fromDt, toDt, limit).stream()
                .map(row -> new DashboardDtos.TopBookMetricDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        ((Number) row[4]).longValue()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DashboardDtos.CategoryMetricDto> getPopularCategories(LocalDate fromDate, LocalDate toDate) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return loanRepository.findPopularCategories(fromDt, toDt).stream()
                .map(row -> new DashboardDtos.CategoryMetricDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        ((Number) row[3]).longValue()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SettingDtos.ActiveMemberReportDto> getMostActiveMembers(LocalDate fromDate, LocalDate toDate, int limit) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return loanRepository.findMostActiveMembers(fromDt, toDt, limit).stream()
                .map(row -> new SettingDtos.ActiveMemberReportDto(
                        ((Number) row[0]).longValue(),
                        (String) row[1],
                        (String) row[2],
                        (String) row[3],
                        ((Number) row[4]).longValue()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<CirculationDtos.BookLoanResponse> getOverdueReport() {
        int maxRenewals = settingsService.getInt("max_renewals", 2);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        LocalDateTime now = LocalDateTime.now();
        return loanRepository.searchLoans(null, null, null, null, null,
                        PageRequest.of(0, 500, Sort.by(Sort.Direction.ASC, "dueDate")))
                .getContent().stream()
                .filter(l -> (l.getStatus() == LoanStatus.OVERDUE)
                        || (l.getStatus() == LoanStatus.ACTIVE && l.getDueDate().isBefore(now)))
                .map(l -> mapper.toLoanResponse(l, maxRenewals, dailyRate))
                .toList();
    }

    @Transactional(readOnly = true)
    public SettingDtos.FineCollectionSummary getFineCollectionSummary(LocalDate fromDate, LocalDate toDate) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        BigDecimal totalOutstanding = fineRepository.sumTotalOutstandingFines();
        BigDecimal collectedInRange = finePaymentRepository.sumCashCollectedBetween(fromDt, toDt);
        return new SettingDtos.FineCollectionSummary(
                totalOutstanding != null ? totalOutstanding : BigDecimal.ZERO,
                collectedInRange != null ? collectedInRange : BigDecimal.ZERO,
                fineRepository.countByStatusIn(List.of(FineStatus.UNPAID)),
                fineRepository.countByStatusIn(List.of(FineStatus.PARTIALLY_PAID)),
                fineRepository.countByStatusIn(List.of(FineStatus.PAID)),
                fineRepository.countByStatusIn(List.of(FineStatus.WAIVED))
        );
    }

    @Transactional(readOnly = true)
    public List<FineDtos.FineResponse> getFineDetailsReport(LocalDate fromDate, LocalDate toDate) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return fineRepository.searchFines(null, null, null, fromDt, toDt,
                        PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "createdAt")))
                .getContent().stream()
                .map(f -> mapper.toFineResponse(f, finePaymentRepository.findByFineIdOrderByPaidAtDesc(f.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReservationDtos.ReservationResponse> getReservationReport(LocalDate fromDate, LocalDate toDate) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return reservationRepository.searchReservations(null, null, null, fromDt, toDt,
                        PageRequest.of(0, 500, Sort.by(Sort.Direction.DESC, "reservedAt")))
                .getContent().stream()
                .map(mapper::toReservationResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public String exportCsv(String reportType, LocalDate fromDate, LocalDate toDate, String search) {
        StringBuilder csv = new StringBuilder();
        switch (reportType.toLowerCase()) {
            case "inventory" -> {
                csv.append("Book ID,Title,ISBN,Category,Authors,Total Copies,Available,Issued,Reserved,Lost/Damaged\n");
                for (var r : getInventoryReport(search)) {
                    csv.append(r.bookId()).append(',')
                            .append(esc(r.title())).append(',')
                            .append(esc(r.isbn())).append(',')
                            .append(esc(r.categoryName())).append(',')
                            .append(esc(r.authors())).append(',')
                            .append(r.totalCopies()).append(',')
                            .append(r.availableCopies()).append(',')
                            .append(r.issuedCopies()).append(',')
                            .append(r.reservedCopies()).append(',')
                            .append(r.lostOrDamagedCopies()).append('\n');
                }
            }
            case "overdue" -> {
                csv.append("Loan Code,Member Code,Member Name,Book Title,Copy Code,Due Date,Overdue Days,Estimated Fine\n");
                for (var r : getOverdueReport()) {
                    csv.append(esc(r.loanCode())).append(',')
                            .append(esc(r.memberCode())).append(',')
                            .append(esc(r.memberName())).append(',')
                            .append(esc(r.bookTitle())).append(',')
                            .append(esc(r.copyCode())).append(',')
                            .append(r.dueDate()).append(',')
                            .append(r.overdueDays()).append(',')
                            .append(r.estimatedOrAssessedFine()).append('\n');
                }
            }
            case "fines" -> {
                csv.append("Fine Code,Loan Code,Member Code,Member Name,Book Title,Overdue Days,Amount,Paid,Remaining,Status\n");
                for (var f : getFineDetailsReport(fromDate, toDate)) {
                    csv.append(esc(f.fineCode())).append(',')
                            .append(esc(f.loanCode())).append(',')
                            .append(esc(f.memberCode())).append(',')
                            .append(esc(f.memberName())).append(',')
                            .append(esc(f.bookTitle())).append(',')
                            .append(f.overdueDays()).append(',')
                            .append(f.amount()).append(',')
                            .append(f.paidAmount()).append(',')
                            .append(f.remainingBalance()).append(',')
                            .append(f.status()).append('\n');
                }
            }
            case "reservations" -> {
                csv.append("Reservation Code,Book Title,Member Code,Member Name,Queue Position,Status,Reserved At,Expires At\n");
                for (var r : getReservationReport(fromDate, toDate)) {
                    csv.append(esc(r.reservationCode())).append(',')
                            .append(esc(r.bookTitle())).append(',')
                            .append(esc(r.memberCode())).append(',')
                            .append(esc(r.memberName())).append(',')
                            .append(r.queuePosition()).append(',')
                            .append(r.status()).append(',')
                            .append(r.reservedAt()).append(',')
                            .append(r.expiresAt() != null ? r.expiresAt() : "").append('\n');
                }
            }
            case "members" -> {
                csv.append("Member ID,Member Code,Full Name,Email,Total Loans\n");
                for (var m : getMostActiveMembers(fromDate, toDate, 100)) {
                    csv.append(m.memberId()).append(',')
                            .append(esc(m.memberCode())).append(',')
                            .append(esc(m.fullName())).append(',')
                            .append(esc(m.email())).append(',')
                            .append(m.loanCount()).append('\n');
                }
            }
            case "most-borrowed" -> {
                csv.append("Book ID,Title,ISBN,Category,Total Borrows\n");
                for (var b : getMostBorrowedBooks(fromDate, toDate, 100)) {
                    csv.append(b.bookId()).append(',')
                            .append(esc(b.title())).append(',')
                            .append(esc(b.isbn())).append(',')
                            .append(esc(b.categoryName())).append(',')
                            .append(b.borrowCount()).append('\n');
                }
            }
            case "categories" -> {
                csv.append("Category ID,Category Name,Total Borrows\n");
                for (var c : getPopularCategories(fromDate, toDate)) {
                    csv.append(c.categoryId()).append(',')
                            .append(esc(c.name())).append(',')
                            .append(c.borrowCount()).append('\n');
                }
            }
            default -> {
                csv.append("Month,Issued Count,Returned Count\n");
                for (var m : getMonthlyCirculationReport(fromDate, toDate)) {
                    csv.append(esc(m.month())).append(',')
                            .append(m.issuedCount()).append(',')
                            .append(m.returnedCount()).append('\n');
                }
            }
        }
        return csv.toString();
    }

    private String esc(String val) {
        if (val == null) return "";
        String escaped = val.replace("\"", "\"\"");
        return "\"" + escaped + "\"";
    }
}
