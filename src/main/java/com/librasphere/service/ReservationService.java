package com.librasphere.service;

import com.librasphere.dto.PagedResponse;
import com.librasphere.dto.ReservationDtos;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ReservationService {

    private static final List<ReservationStatus> ACTIVE_RESERVATION_STATUSES =
            List.of(ReservationStatus.WAITING, ReservationStatus.READY_FOR_PICKUP);

    private final ReservationRepository reservationRepository;
    private final BookRepository bookRepository;
    private final BookCopyRepository bookCopyRepository;
    private final MemberRepository memberRepository;
    private final BookLoanRepository loanRepository;
    private final SettingsService settingsService;
    private final NotificationService notificationService;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public ReservationService(ReservationRepository reservationRepository,
                              BookRepository bookRepository,
                              BookCopyRepository bookCopyRepository,
                              MemberRepository memberRepository,
                              BookLoanRepository loanRepository,
                              SettingsService settingsService,
                              NotificationService notificationService,
                              AuditLogService auditLogService,
                              EntityMapper mapper) {
        this.reservationRepository = reservationRepository;
        this.bookRepository = bookRepository;
        this.bookCopyRepository = bookCopyRepository;
        this.memberRepository = memberRepository;
        this.loanRepository = loanRepository;
        this.settingsService = settingsService;
        this.notificationService = notificationService;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional
    public ReservationDtos.ReservationResponse createReservation(ReservationDtos.CreateReservationRequest request,
                                                                 AppUser actor,
                                                                 boolean isStaff) {
        Member member;
        if (isStaff && request.memberId() != null) {
            member = memberRepository.findById(request.memberId())
                    .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        } else {
            member = memberRepository.findByUserId(actor.getId())
                    .orElseThrow(() -> new BusinessRuleException("Only registered members can reserve books."));
        }

        if (member.getMembershipStatus() != MembershipStatus.ACTIVE || member.getMembershipExpiryDate().isBefore(LocalDate.now())) {
            throw new BusinessRuleException("Your membership must be active and unexpired to reserve books.");
        }

        Book book = bookRepository.findById(request.bookId())
                .orElseThrow(() -> new ResourceNotFoundException("Book not found."));
        if (book.isArchived()) {
            throw new BusinessRuleException("Archived books cannot be reserved.");
        }

        long availableCount = bookCopyRepository.countByBookIdAndStatus(book.getId(), CopyStatus.AVAILABLE);
        if (availableCount > 0) {
            throw new BusinessRuleException(
                    "This book currently has " + availableCount + " available cop(ies) on shelf. Borrow it directly at the desk.");
        }

        if (reservationRepository.existsByBookIdAndMemberIdAndStatusIn(book.getId(), member.getId(), ACTIVE_RESERVATION_STATUSES)) {
            throw new BusinessRuleException("You already have an active reservation for this book.");
        }

        long totalCopies = bookCopyRepository.countByBookId(book.getId());
        if (totalCopies == 0) {
            throw new BusinessRuleException("This book has no physical copies registered in the library.");
        }

        int nextPosition = reservationRepository.findMaxQueuePosition(book.getId(), List.of(ReservationStatus.WAITING)) + 1;
        Reservation reservation = new Reservation();
        reservation.setReservationCode(CodeGenerator.generateCode("RES"));
        reservation.setBook(book);
        reservation.setMember(member);
        reservation.setQueuePosition(nextPosition);
        reservation.setStatus(ReservationStatus.WAITING);
        reservation.setReservedAt(LocalDateTime.now());

        Reservation saved = reservationRepository.save(reservation);

        notificationService.send(
                member.getUser(),
                NotificationType.RESERVATION_CONFIRMED,
                "Reservation Confirmed: " + book.getTitle(),
                "You are #" + saved.getQueuePosition() + " in the queue for '" + book.getTitle() + "'. We will notify you when a copy is returned.",
                "RESERVATION",
                saved.getId()
        );

        auditLogService.log(actor, "CREATE_RESERVATION", "RESERVATION", saved.getId(),
                "Reserved '" + book.getTitle() + "' for " + member.getMemberCode() + " at queue #" + saved.getQueuePosition());

        return mapper.toReservationResponse(saved);
    }

    @Transactional
    public ReservationDtos.ReservationResponse cancelReservation(Long reservationId, AppUser actor, boolean isStaff) {
        Reservation reservation = reservationRepository.findByIdWithLock(reservationId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found."));

        if (!isStaff && !reservation.getMember().getUser().getId().equals(actor.getId())) {
            throw new UnauthorizedActionException("You can only cancel your own reservations.");
        }
        if (!ACTIVE_RESERVATION_STATUSES.contains(reservation.getStatus())) {
            throw new BusinessRuleException("Only WAITING or READY_FOR_PICKUP reservations can be cancelled.");
        }

        LocalDateTime now = LocalDateTime.now();
        ReservationStatus previousStatus = reservation.getStatus();
        BookCopy releasedCopy = reservation.getAssignedCopy();

        reservation.setStatus(ReservationStatus.CANCELLED);
        reservation.setCancelledAt(now);
        reservation.setQueuePosition(0);
        reservation.setAssignedCopy(null);
        Reservation saved = reservationRepository.save(reservation);

        if (previousStatus == ReservationStatus.READY_FOR_PICKUP && releasedCopy != null) {
            reassignOrReleaseCopy(releasedCopy, now);
        } else {
            recompactWaitingQueue(reservation.getBook().getId());
        }

        auditLogService.log(actor, "CANCEL_RESERVATION", "RESERVATION", saved.getId(),
                "Cancelled reservation " + saved.getReservationCode());
        return mapper.toReservationResponse(saved);
    }

    @Transactional
    public void reassignOrReleaseCopy(BookCopy copy, LocalDateTime now) {
        BookCopy lockedCopy = bookCopyRepository.findByIdWithLock(copy.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Book copy not found."));
        List<Reservation> waiting = reservationRepository.findWaitingQueueByBookIdWithLock(lockedCopy.getBook().getId());
        if (waiting.isEmpty()) {
            lockedCopy.setStatus(CopyStatus.AVAILABLE);
            bookCopyRepository.save(lockedCopy);
            return;
        }
        int expiryHours = settingsService.getInt("reservation_pickup_expiry_hours", 48);
        Reservation next = waiting.get(0);
        next.setStatus(ReservationStatus.READY_FOR_PICKUP);
        next.setAssignedCopy(lockedCopy);
        next.setReadyAt(now);
        next.setExpiresAt(now.plusHours(expiryHours));
        next.setQueuePosition(0);
        reservationRepository.save(next);

        for (int i = 1; i < waiting.size(); i++) {
            Reservation r = waiting.get(i);
            r.setQueuePosition(i);
            reservationRepository.save(r);
        }

        lockedCopy.setStatus(CopyStatus.RESERVED);
        bookCopyRepository.save(lockedCopy);

        notificationService.send(
                next.getMember().getUser(),
                NotificationType.RESERVATION_READY,
                "Reserved Book Ready for Pickup: " + lockedCopy.getBook().getTitle(),
                "Copy " + lockedCopy.getCopyCode() + " is now ready for you until " + next.getExpiresAt().toLocalDate() + ".",
                "RESERVATION",
                next.getId()
        );
    }

    @Transactional
    public void recompactWaitingQueue(Long bookId) {
        List<Reservation> waiting = reservationRepository.findWaitingByBookIdOrdered(bookId);
        for (int i = 0; i < waiting.size(); i++) {
            Reservation r = waiting.get(i);
            r.setQueuePosition(i + 1);
            reservationRepository.save(r);
        }
    }

    @Transactional(readOnly = true)
    public PagedResponse<ReservationDtos.ReservationResponse> searchReservations(Long memberId,
                                                                               ReservationStatus status,
                                                                               String search,
                                                                               LocalDateTime fromDate,
                                                                               LocalDateTime toDate,
                                                                               Pageable pageable) {
        String normalized = (search == null || search.isBlank()) ? null : search.trim();
        Page<Reservation> page = reservationRepository.searchReservations(memberId, status, normalized, fromDate, toDate, pageable);
        return PagedResponse.from(page.map(mapper::toReservationResponse));
    }
}
