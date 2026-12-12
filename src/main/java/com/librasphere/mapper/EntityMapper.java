package com.librasphere.mapper;

import com.librasphere.dto.*;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.CopyStatus;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.entity.enums.ReservationStatus;
import com.librasphere.repository.BookCopyRepository;
import com.librasphere.repository.BookLoanRepository;
import com.librasphere.repository.FineRepository;
import com.librasphere.repository.ReservationRepository;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class EntityMapper {

    private static final List<LoanStatus> ACTIVE_LOAN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);

    private final BookCopyRepository bookCopyRepository;
    private final BookLoanRepository bookLoanRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;

    public EntityMapper(BookCopyRepository bookCopyRepository,
                        BookLoanRepository bookLoanRepository,
                        ReservationRepository reservationRepository,
                        FineRepository fineRepository) {
        this.bookCopyRepository = bookCopyRepository;
        this.bookLoanRepository = bookLoanRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
    }

    public AuthDtos.AuthUserResponse toAuthUserResponse(AppUser user, Member member) {
        Set<String> roleNames = user.getRoles().stream()
                .map(r -> r.getName().name())
                .collect(Collectors.toSet());
        return new AuthDtos.AuthUserResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.getAvatarUrl(),
                roleNames,
                member != null ? member.getId() : null,
                member != null ? member.getMemberCode() : null,
                member != null ? member.getMembershipStatus().name() : null,
                member != null ? member.getMembershipExpiryDate() : null,
                member != null ? member.getMaxBorrowLimit() : null,
                member != null ? member.getAddress() : null,
                member != null ? member.getDateOfBirth() : null,
                user.getLastLoginAt()
        );
    }

    public UserDtos.UserSummaryResponse toUserSummary(AppUser user) {
        return new UserDtos.UserSummaryResponse(
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                user.isEnabled(),
                user.isAccountLocked(),
                user.getRoles().stream().map(r -> r.getName().name()).collect(Collectors.toSet()),
                user.getLastLoginAt(),
                user.getCreatedAt()
        );
    }

    public MemberDtos.MemberResponse toMemberResponse(Member member) {
        AppUser user = member.getUser();
        long activeLoans = bookLoanRepository.countByMemberIdAndStatusIn(member.getId(), ACTIVE_LOAN_STATUSES);
        BigDecimal outstandingFines = fineRepository.sumOutstandingByMemberId(member.getId());
        return new MemberDtos.MemberResponse(
                member.getId(),
                user.getId(),
                user.getUsername(),
                user.getEmail(),
                user.getFullName(),
                user.getPhone(),
                member.getMemberCode(),
                member.getAddress(),
                member.getDateOfBirth(),
                member.getMembershipStartDate(),
                member.getMembershipExpiryDate(),
                member.getMembershipStatus(),
                member.getMaxBorrowLimit(),
                activeLoans,
                outstandingFines != null ? outstandingFines : BigDecimal.ZERO,
                member.getNotes(),
                member.getCreatedAt()
        );
    }

    public CatalogDtos.AuthorDto toAuthorDto(Author author) {
        return new CatalogDtos.AuthorDto(author.getId(), author.getName(), author.getBiography(), author.getNationality());
    }

    public CatalogDtos.PublisherDto toPublisherDto(Publisher publisher) {
        return new CatalogDtos.PublisherDto(
                publisher.getId(),
                publisher.getName(),
                publisher.getWebsite(),
                publisher.getAddress(),
                publisher.getContactEmail()
        );
    }

    public CatalogDtos.BookCopyDto toBookCopyDto(BookCopy copy) {
        return new CatalogDtos.BookCopyDto(
                copy.getId(),
                copy.getBook().getId(),
                copy.getBook().getTitle(),
                copy.getBook().getIsbn(),
                copy.getCopyCode(),
                copy.getBarcode(),
                copy.getStatus(),
                copy.getShelfLocation(),
                copy.getConditionNotes(),
                copy.getAcquiredAt()
        );
    }

    public CatalogDtos.BookResponse toBookResponse(Book book) {
        long total = bookCopyRepository.countByBookId(book.getId());
        long available = bookCopyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE);
        long issued = bookCopyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.ISSUED);
        long reserved = bookCopyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.RESERVED);
        long waitingReservations = reservationRepository.countByBookIdAndStatus(book.getId(), ReservationStatus.WAITING);

        List<CatalogDtos.AuthorDto> authors = book.getAuthors().stream()
                .sorted(Comparator.comparing(Author::getName))
                .map(this::toAuthorDto)
                .toList();

        return new CatalogDtos.BookResponse(
                book.getId(),
                book.getTitle(),
                book.getIsbn(),
                book.getPublisher() != null ? book.getPublisher().getId() : null,
                book.getPublisher() != null ? book.getPublisher().getName() : null,
                book.getCategory().getId(),
                book.getCategory().getName(),
                book.getCategory().getColorCode(),
                book.getPublicationYear(),
                book.getLanguage(),
                book.getDescription(),
                book.getEdition(),
                book.getPageCount(),
                book.getCoverImageUrl(),
                book.isArchived(),
                authors,
                total,
                available,
                issued,
                reserved,
                waitingReservations,
                book.getCreatedAt(),
                book.getUpdatedAt()
        );
    }

    public CirculationDtos.BookLoanResponse toLoanResponse(BookLoan loan, int maxRenewals, BigDecimal dailyFineRate) {
        LocalDateTime referenceEnd = loan.getReturnDate() != null ? loan.getReturnDate() : LocalDateTime.now();
        long calculatedOverdue = 0;
        if (referenceEnd.isAfter(loan.getDueDate())) {
            calculatedOverdue = Math.max(1, ChronoUnit.DAYS.between(loan.getDueDate().toLocalDate(), referenceEnd.toLocalDate()));
        }
        final long overdueDays = calculatedOverdue;
        BigDecimal fineAmount = fineRepository.findByLoanId(loan.getId())
                .map(Fine::getAmount)
                .orElseGet(() -> overdueDays > 0 && dailyFineRate != null
                        ? dailyFineRate.multiply(BigDecimal.valueOf(overdueDays))
                        : BigDecimal.ZERO);

        return new CirculationDtos.BookLoanResponse(
                loan.getId(),
                loan.getLoanCode(),
                loan.getMember().getId(),
                loan.getMember().getMemberCode(),
                loan.getMember().getUser().getFullName(),
                loan.getMember().getUser().getEmail(),
                loan.getBookCopy().getBook().getId(),
                loan.getBookCopy().getBook().getTitle(),
                loan.getBookCopy().getBook().getIsbn(),
                loan.getBookCopy().getId(),
                loan.getBookCopy().getCopyCode(),
                loan.getBookCopy().getBarcode(),
                loan.getIssuedByUser().getFullName(),
                loan.getReturnedToUser() != null ? loan.getReturnedToUser().getFullName() : null,
                loan.getIssueDate(),
                loan.getDueDate(),
                loan.getReturnDate(),
                loan.getRenewalCount(),
                maxRenewals,
                loan.getStatus(),
                overdueDays,
                fineAmount,
                loan.getNotes()
        );
    }

    public ReservationDtos.ReservationResponse toReservationResponse(Reservation r) {
        return new ReservationDtos.ReservationResponse(
                r.getId(),
                r.getReservationCode(),
                r.getBook().getId(),
                r.getBook().getTitle(),
                r.getBook().getIsbn(),
                r.getBook().getCoverImageUrl(),
                r.getMember().getId(),
                r.getMember().getMemberCode(),
                r.getMember().getUser().getFullName(),
                r.getAssignedCopy() != null ? r.getAssignedCopy().getId() : null,
                r.getAssignedCopy() != null ? r.getAssignedCopy().getCopyCode() : null,
                r.getAssignedCopy() != null ? r.getAssignedCopy().getBarcode() : null,
                r.getQueuePosition(),
                r.getStatus(),
                r.getReservedAt(),
                r.getReadyAt(),
                r.getExpiresAt(),
                r.getCompletedAt(),
                r.getCancelledAt()
        );
    }

    public FineDtos.FinePaymentResponse toFinePaymentResponse(FinePayment fp) {
        return new FineDtos.FinePaymentResponse(
                fp.getId(),
                fp.getPaymentReference(),
                fp.getAmount(),
                fp.getPaymentMethod(),
                fp.getReceivedByUser().getFullName(),
                fp.getNotes(),
                fp.getPaidAt()
        );
    }

    public FineDtos.FineResponse toFineResponse(Fine fine, List<FinePayment> payments) {
        return new FineDtos.FineResponse(
                fine.getId(),
                fine.getFineCode(),
                fine.getLoan().getId(),
                fine.getLoan().getLoanCode(),
                fine.getLoan().getBookCopy().getBook().getTitle(),
                fine.getLoan().getBookCopy().getCopyCode(),
                fine.getMember().getId(),
                fine.getMember().getMemberCode(),
                fine.getMember().getUser().getFullName(),
                fine.getOverdueDays(),
                fine.getDailyRate(),
                fine.getAmount(),
                fine.getPaidAmount(),
                fine.getRemainingBalance(),
                fine.getStatus(),
                fine.getReason(),
                fine.getWaivedByUser() != null ? fine.getWaivedByUser().getFullName() : null,
                fine.getCreatedAt(),
                payments.stream().map(this::toFinePaymentResponse).toList()
        );
    }

    public NotificationDtos.NotificationResponse toNotificationResponse(Notification n) {
        return new NotificationDtos.NotificationResponse(
                n.getId(),
                n.getType(),
                n.getTitle(),
                n.getMessage(),
                n.isRead(),
                n.getReadAt(),
                n.getReferenceType(),
                n.getReferenceId(),
                n.getCreatedAt()
        );
    }

    public SettingDtos.LibrarySettingDto toSettingDto(LibrarySetting s) {
        return new SettingDtos.LibrarySettingDto(
                s.getId(),
                s.getSettingKey(),
                s.getSettingValue(),
                s.getValueType(),
                s.getDescription(),
                s.getUpdatedAt()
        );
    }

    public SettingDtos.AuditLogDto toAuditLogDto(AuditLog log) {
        return new SettingDtos.AuditLogDto(
                log.getId(),
                log.getActorUsername(),
                log.getAction(),
                log.getEntityType(),
                log.getEntityId(),
                log.getDetails(),
                log.getIpAddress(),
                log.getCreatedAt()
        );
    }
}
