package com.librasphere.service;

import com.librasphere.dto.CirculationDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.*;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.exception.UnauthorizedActionException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import com.librasphere.validation.CodeGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Service
public class CirculationService {

    private static final List<LoanStatus> ACTIVE_LOAN_STATUSES = List.of(LoanStatus.ACTIVE, LoanStatus.OVERDUE);
    private static final List<ReservationStatus> BLOCKING_RESERVATION_STATUSES =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY_FOR_PICKUP);

    private final BookLoanRepository loanRepository;
    private final BookCopyRepository bookCopyRepository;
    private final MemberRepository memberRepository;
    private final ReservationRepository reservationRepository;
    private final FineRepository fineRepository;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public CirculationService(BookLoanRepository loanRepository,
                              BookCopyRepository bookCopyRepository,
                              MemberRepository memberRepository,
                              ReservationRepository reservationRepository,
                              FineRepository fineRepository,
                              SettingsService settingsService,
                              NotificationService notificationService,
                              AuditLogService auditLogService,
                              EntityMapper mapper) {
        this.loanRepository = loanRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.memberRepository = memberRepository;
        this.reservationRepository = reservationRepository;
        this.fineRepository = fineRepository;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional
    public CirculationDtos.BookLoanResponse issueBook(CirculationDtos.IssueBookRequest request, AppUser staffUser) {
        Member member = memberRepository.findByIdWithLock(request.memberId())
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        BookCopy copy = bookCopyRepository.findByIdWithLock(request.bookCopyId())
                .orElseThrow(() -> new ResourceNotFoundException("Book copy not found."));

        if (member.getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new BusinessRuleException("Member account is " + member.getMembershipStatus() + " and cannot borrow books.");
        }
        if (member.getMembershipExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Member's library membership expired on " + member.getMembershipExpiryDate() + ".");
        }
        if (copy.getBook().isArchived()) {
            throw new BusinessRuleException("Archived books cannot be issued.");
        }

        BigDecimal maxAllowedUnpaid = settingsService.getBigDecimal("max_unpaid_fine_before_block", new BigDecimal("25.00"));
        BigDecimal currentUnpaid = fineRepository.sumOutstandingByMemberId(member.getId());
        if (currentUnpaid != null && currentUnpaid.compareTo(maxAllowedUnpaid) > 0) {
            throw new BusinessRuleException("Member has unpaid fines of $" + currentUnpaid
                    + " exceeding the limit of $" + maxAllowedUnpaid + ". Collect fine payment before issuing.");
        }

        long activeLoanCount = loanRepository.countByMemberIdAndStatusIn(member.getId(), ACTIVE_LOAN_STATUSES);
        if (activeLoanCount >= member.getMaxBorrowLimit()) {
            throw new BusinessRuleException("Member has reached the borrowing limit (" + activeLoanCount + "/" + member.getMaxBorrowLimit() + ").");
        }

        if (loanRepository.existsByBookCopyIdAndStatusIn(copy.getId(), ACTIVE_LOAN_STATUSES)) {
            throw new BusinessRuleException("This physical copy already has an active loan.");
        }

        Reservation fulfilledReservation = null;
        if (copy.getStatus() == CopyStatus.RESERVED) {
            fulfilledReservation = reservationRepository
                    .findReadyReservationForMemberAndBook(copy.getBook().getId(), member.getId())
                    .orElseThrow(() -> new BusinessRuleException("This copy is currently reserved for another member."));
            if (fulfilledReservation.getAssignedCopy() != null
                    && !fulfilledReservation.getAssignedCopy().getId().equals(copy.getId())) {
                throw new BusinessRuleException("This copy is held for a different reservation.");
            }
        } else if (copy.getStatus() != CopyStatus.AVAILABLE) {
            throw new BusinessRuleException("Book copy is not available for issue (current status: " + copy.getStatus() + ").");
        }

        int loanDays = (request.loanDays() != null && request.loanDays() > 0)
                ? request.loanDays()
                : settingsService.getInt("default_loan_days", 14);

        LocalDateTime now = LocalDateTime.now();
        BookLoan loan = new BookLoan();
        loan.setLoanCode(CodeGenerator.generateCode("LN"));
        loan.setMember(member);
        loan.setBookCopy(copy);
        loan.setIssuedByUser(staffUser);
        loan.setIssueDate(now);
        loan.setDueDate(now.plusDays(loanDays));
        loan.setRenewalCount(0);
        loan.setStatus(LoanStatus.ACTIVE);
        loan.setNotes(request.notes() != null && !request.notes().isBlank() ? request.notes().trim() : null);

        copy.setStatus(CopyStatus.ISSUED);
        bookCopyRepository.save(copy);
        BookLoan savedLoan = loanRepository.save(loan);

        if (fulfilledReservation != null) {
            fulfilledReservation.setStatus(ReservationStatus.COMPLETED);
            fulfilledReservation.setCompletedAt(now);
            reservationRepository.save(fulfilledReservation);
        }

        notificationService.send(
                member.getUser(),
                NotificationType.BOOK_ISSUED,
                "Book Issued: " + copy.getBook().getTitle(),
                "Copy " + copy.getCopyCode() + " has been issued to you. Due date: " + savedLoan.getDueDate().toLocalDate() + ".",
                "LOAN",
                savedLoan.getId()
        );

        auditLogService.log(staffUser, "ISSUE_BOOK", "BOOK_LOAN", savedLoan.getId(),
                "Issued copy " + copy.getCopyCode() + " of '" + copy.getBook().getTitle() + "' to " + member.getMemberCode());

        int maxRenewals = settingsService.getInt("max_renewals", 2);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        return mapper.toLoanResponse(savedLoan, maxRenewals, dailyRate);
    }

    @Transactional(readOnly = true)
    public CirculationDtos.ReturnPreviewResponse previewReturn(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new BusinessRuleException("Please enter a loan code, copy code, or barcode.");
        }
        BookLoan loan = loanRepository.findActiveByLoanCodeOrCopyIdentifier(identifier.trim(), ACTIVE_LOAN_STATUSES)
                .orElseThrow(() -> new ResourceNotFoundException("No active loan found for '" + identifier + "'."));

        LocalDateTime now = LocalDateTime.now();
        long overdueDays = calculateOverdueDays(loan.getDueDate(), now);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        BigDecimal estimatedFine = overdueDays > 0
                ? dailyRate.multiply(BigDecimal.valueOf(overdueDays))
                : BigDecimal.ZERO;
        boolean hasWaiting = reservationRepository.countByBookIdAndStatus(
                loan.getBookCopy().getBook().getId(), ReservationStatus.WAITING) > 0;
        int maxRenewals = settingsService.getInt("max_renewals", 2);

        return new CirculationDtos.ReturnPreviewResponse(
                mapper.toLoanResponse(loan, maxRenewals, dailyRate),
                overdueDays,
                dailyRate,
                estimatedFine,
                hasWaiting
        );
    }

    @Transactional
    public CirculationDtos.BookLoanResponse returnBook(CirculationDtos.ReturnBookRequest request, AppUser staffUser) {
        BookLoan targetLoan;
        if (request.loanId() != null) {
            targetLoan = loanRepository.findByIdWithLock(request.loanId())
                    .orElseThrow(() -> new ResourceNotFoundException("Loan not found."));
        } else if (request.identifier() != null && !request.identifier().isBlank()) {
            BookLoan found = loanRepository.findActiveByLoanCodeOrCopyIdentifier(request.identifier().trim(), ACTIVE_LOAN_STATUSES)
                    .orElseThrow(() -> new ResourceNotFoundException("No active loan found for '" + request.identifier() + "'."));
            targetLoan = loanRepository.findByIdWithLock(found.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Loan not found."));
        } else {
            throw new BusinessRuleException("Provide either loanId or copy/loan identifier to return a book.");
        }

        if (targetLoan.getStatus() == LoanStatus.RETURNED || targetLoan.getStatus() == LoanStatus.LOST) {
            throw new BusinessRuleException("This loan has already been closed.");
        }

        BookCopy copy = bookCopyRepository.findByIdWithLock(targetLoan.getBookCopy().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Book copy not found."));

        LocalDateTime now = LocalDateTime.now();
        targetLoan.setReturnDate(now);
        targetLoan.setReturnedToUser(staffUser);
        if (request.notes() != null && !request.notes().isBlank()) {
            targetLoan.setNotes(request.notes().trim());
        }
        if (request.conditionNotes() != null && !request.conditionNotes().isBlank()) {
            copy.setConditionNotes(request.conditionNotes().trim());
        }

        long overdueDays = calculateOverdueDays(targetLoan.getDueDate(), now);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));

        if (overdueDays > 0 && dailyRate.compareTo(BigDecimal.ZERO) > 0 && fineRepository.findByLoanId(targetLoan.getId()).isEmpty()) {
            BigDecimal fineAmount = dailyRate.multiply(BigDecimal.valueOf(overdueDays));
            Fine fine = new Fine();
            fine.setFineCode(CodeGenerator.generateCode("FIN"));
            fine.setLoan(targetLoan);
            fine.setMember(targetLoan.getMember());
            fine.setOverdueDays((int) overdueDays);
            fine.setDailyRate(dailyRate);
            fine.setAmount(fineAmount);
            fine.setPaidAmount(BigDecimal.ZERO);
            fine.setStatus(FineStatus.UNPAID);
            fine.setReason("Overdue return by " + overdueDays + " day(s) for '" + copy.getBook().getTitle() + "'");
            Fine savedFine = fineRepository.save(fine);

            notificationService.send(
                    targetLoan.getMember().getUser(),
                    NotificationType.FINE_CREATED,
                    "Overdue Fine Assessed ($" + fineAmount + ")",
                    "A fine of $" + fineAmount + " was assessed for returning '" + copy.getBook().getTitle() + "' " + overdueDays + " day(s) late.",
                    "FINE",
                    savedFine.getId()
            );
        }

        if (request.markLost()) {
            targetLoan.setStatus(LoanStatus.LOST);
            copy.setStatus(CopyStatus.LOST);
        } else {
            targetLoan.setStatus(LoanStatus.RETURNED);
            if (request.markDamaged()) {
                copy.setStatus(CopyStatus.DAMAGED);
            } else {
                assignCopyToNextReservationOrAvailable(copy, now);
            }
        }

        bookCopyRepository.save(copy);
        BookLoan savedLoan = loanRepository.save(targetLoan);

        notificationService.send(
                targetLoan.getMember().getUser(),
                NotificationType.BOOK_RETURNED,
                "Book Returned: " + copy.getBook().getTitle(),
                "Copy " + copy.getCopyCode() + " was returned successfully." +
                        (overdueDays > 0 ? " Overdue by " + overdueDays + " day(s)." : ""),
                "LOAN",
                savedLoan.getId()
        );

        auditLogService.log(staffUser, "RETURN_BOOK", "BOOK_LOAN", savedLoan.getId(),
                "Returned copy " + copy.getCopyCode() + " (status: " + savedLoan.getStatus() + ", overdueDays: " + overdueDays + ")");

        int maxRenewals = settingsService.getInt("max_renewals", 2);
        return mapper.toLoanResponse(savedLoan, maxRenewals, dailyRate);
    }

    @Transactional
    public CirculationDtos.BookLoanResponse renewLoan(Long loanId,
                                                      CirculationDtos.RenewLoanRequest request,
                                                      AppUser actor,
                                                      boolean isStaff) {
        BookLoan loan = loanRepository.findByIdWithLock(loanId)
                .orElseThrow(() -> new ResourceNotFoundException("Loan not found."));

        if (!isStaff && !loan.getMember().getUser().getId().equals(actor.getId())) {
            throw new UnauthorizedActionException("You can only renew your own active loans.");
        }
        if (loan.getStatus() == LoanStatus.RETURNED || loan.getStatus() == LoanStatus.LOST) {
            throw new BusinessRuleException("Closed loans cannot be renewed.");
        }
        if (loan.getMember().getMembershipStatus() != MembershipStatus.ACTIVE) {
            throw new BusinessRuleException("Suspended or expired memberships cannot renew loans.");
        }

        int maxRenewals = settingsService.getInt("max_renewals", 2);
        if (loan.getRenewalCount() >= maxRenewals) {
            throw new BusinessRuleException("Maximum renewal limit (" + maxRenewals + ") has been reached for this loan.");
        }

        Long bookId = loan.getBookCopy().getBook().getId();
        if (reservationRepository.existsByBookIdAndStatusIn(bookId, BLOCKING_RESERVATION_STATUSES)) {
            throw new BusinessRuleException("This book cannot be renewed because another member has an active reservation.");
        }

        int extraDays = (request != null && request.extraDays() != null && request.extraDays() > 0)
                ? request.extraDays()
                : settingsService.getInt("default_loan_days", 14);

        LocalDateTime baseDate = loan.getDueDate().isAfter(LocalDateTime.now())
                ? loan.getDueDate()
                : LocalDateTime.now();
        loan.setDueDate(baseDate.plusDays(extraDays));
        loan.setRenewalCount(loan.getRenewalCount() + 1);
        loan.setStatus(LoanStatus.ACTIVE);

        BookLoan saved = loanRepository.save(loan);

        notificationService.send(
                loan.getMember().getUser(),
                NotificationType.BOOK_ISSUED,
                "Loan Renewed: " + loan.getBookCopy().getBook().getTitle(),
                "Your loan " + loan.getLoanCode() + " was renewed. New due date: " + saved.getDueDate().toLocalDate() + ".",
                "LOAN",
                saved.getId()
        );

        auditLogService.log(actor, "RENEW_LOAN", "BOOK_LOAN", saved.getId(),
                "Renewed loan " + saved.getLoanCode() + " (renewal #" + saved.getRenewalCount() + ")");

        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        return mapper.toLoanResponse(saved, maxRenewals, dailyRate);
    }

    @Transactional(readOnly = true)
    public PagedResponse<CirculationDtos.BookLoanResponse> searchLoans(Long memberId,
                                                                       LoanStatus status,
                                                                       String search,
                                                                       LocalDateTime fromDate,
                                                                       LocalDateTime toDate,
                                                                       Pageable pageable) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        int maxRenewals = settingsService.getInt("max_renewals", 2);
        BigDecimal dailyRate = settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50"));
        Page<BookLoan> page = loanRepository.searchLoans(memberId, status, normalizedSearch, fromDate, toDate, pageable);
        return PagedResponse.from(page.map(l -> mapper.toLoanResponse(l, maxRenewals, dailyRate)));
    }

    private void assignCopyToNextReservationOrAvailable(BookCopy copy, LocalDateTime now) {
        List<Reservation> waitingQueue = reservationRepository.findWaitingQueueByBookIdWithLock(copy.getBook().getId());
        if (waitingQueue.isEmpty()) {
            copy.setStatus(CopyStatus.AVAILABLE);
            return;
        }

        int expiryHours = settingsService.getInt("reservation_pickup_expiry_hours", 48);
        Reservation next = waitingQueue.get(0);
        next.setStatus(ReservationStatus.READY_FOR_PICKUP);
        next.setAssignedCopy(copy);
        next.setReadyAt(now);
        next.setExpiresAt(now.plusHours(expiryHours));
        next.setQueuePosition(0);
        reservationRepository.save(next);

        for (int i = 1; i < waitingQueue.size(); i++) {
            Reservation r = waitingQueue.get(i);
            r.setQueuePosition(i);
            reservationRepository.save(r);
        }

        copy.setStatus(CopyStatus.RESERVED);
        notificationService.send(
                next.getMember().getUser(),
                NotificationType.RESERVATION_READY,
                "Reserved Book Ready for Pickup: " + copy.getBook().getTitle(),
                "Copy " + copy.getCopyCode() + " is now held for you until " + next.getExpiresAt().toLocalDate()
                        + ". Please pick it up before the reservation expires.",
                "RESERVATION",
                next.getId()
        );
    }

    private long calculateOverdueDays(LocalDateTime dueDate, LocalDateTime returnTime) {
        if (!returnTime.isAfter(dueDate)) {
            return 0;
        }
        long days = ChronoUnit.DAYS.between(dueDate.toLocalDate(), returnTime.toLocalDate());
        return Math.max(1, days);
    }
}
