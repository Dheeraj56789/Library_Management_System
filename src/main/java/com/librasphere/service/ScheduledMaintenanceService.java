package com.librasphere.service;

import com.librasphere.entity.BookCopy;
import com.librasphere.entity.BookLoan;
import com.librasphere.entity.Member;
import com.librasphere.entity.Reservation;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.entity.enums.MembershipStatus;
import com.librasphere.entity.enums.NotificationType;
import com.librasphere.entity.enums.ReservationStatus;
import com.librasphere.repository.BookLoanRepository;
import com.librasphere.repository.MemberRepository;
import com.librasphere.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class ScheduledMaintenanceService {

    private static final Logger log = LoggerFactory.getLogger(ScheduledMaintenanceService.class);

    private final BookLoanRepository loanRepository;
    private final ReservationRepository reservationRepository;
    private final MemberRepository memberRepository;
    private final ReservationService reservationService;
    private final NotificationService notificationService;
    private final SettingsService settingsService;

    public ScheduledMaintenanceService(BookLoanRepository loanRepository,
                                       ReservationRepository reservationRepository,
                                       MemberRepository memberRepository,
                                       ReservationService reservationService,
                                       NotificationService notificationService,
                                       SettingsService settingsService) {
        this.loanRepository = loanRepository;
        this.reservationRepository = reservationRepository;
        this.memberRepository = memberRepository;
        this.reservationService = reservationService;
        this.notificationService = notificationService;
        this.settingsService = settingsService;
    }

    @Scheduled(fixedDelay = 900_000, initialDelay = 60_000)
    @Transactional
    public void runPeriodicMaintenance() {
        LocalDateTime now = LocalDateTime.now();
        markOverdueLoans(now);
        notifyDueSoonLoans(now);
        expireReadyReservations(now);
        checkMembershipExpirations(LocalDate.now());
    }

    @Transactional
    public void markOverdueLoans(LocalDateTime now) {
        List<BookLoan> overdue = loanRepository.findLoansToMarkOverdue(now);
        for (BookLoan loan : overdue) {
            loan.setStatus(LoanStatus.OVERDUE);
            loanRepository.save(loan);
            notificationService.sendIfNotRecentlySent(
                    loan.getMember().getUser(),
                    NotificationType.BOOK_OVERDUE,
                    "Book Overdue: " + loan.getBookCopy().getBook().getTitle(),
                    "Loan " + loan.getLoanCode() + " was due on " + loan.getDueDate().toLocalDate()
                            + ". Please return it promptly to minimize daily fines.",
                    "LOAN",
                    loan.getId(),
                    24
            );
        }
    }

    @Transactional
    public void notifyDueSoonLoans(LocalDateTime now) {
        int dueSoonDays = settingsService.getInt("due_soon_reminder_days", 2);
        List<BookLoan> dueSoon = loanRepository.findLoansDueSoon(now, now.plusDays(dueSoonDays));
        for (BookLoan loan : dueSoon) {
            notificationService.sendIfNotRecentlySent(
                    loan.getMember().getUser(),
                    NotificationType.BOOK_DUE_SOON,
                    "Book Due Soon: " + loan.getBookCopy().getBook().getTitle(),
                    "Reminder: Loan " + loan.getLoanCode() + " is due on " + loan.getDueDate().toLocalDate() + ".",
                    "LOAN",
                    loan.getId(),
                    24
            );
        }
    }

    @Transactional
    public void expireReadyReservations(LocalDateTime now) {
        List<Reservation> expired = reservationRepository.findExpiredReadyReservations(now);
        for (Reservation r : expired) {
            BookCopy copy = r.getAssignedCopy();
            r.setStatus(ReservationStatus.EXPIRED);
            r.setAssignedCopy(null);
            reservationRepository.save(r);
            if (copy != null) {
                reservationService.reassignOrReleaseCopy(copy, now);
            }
            log.info("Expired ready reservation {}", r.getReservationCode());
        }
    }

    @Transactional
    public void checkMembershipExpirations(LocalDate today) {
        List<Member> expiredActive = memberRepository.findExpiredActiveMembers(today);
        for (Member m : expiredActive) {
            m.setMembershipStatus(MembershipStatus.EXPIRED);
            memberRepository.save(m);
        }

        int reminderDays = settingsService.getInt("membership_expiry_reminder_days", 14);
        List<Member> expiring = memberRepository.findMembersWithExpiringMembership(today, today.plusDays(reminderDays));
        for (Member m : expiring) {
            notificationService.sendIfNotRecentlySent(
                    m.getUser(),
                    NotificationType.MEMBERSHIP_EXPIRY,
                    "Library Membership Expiring Soon",
                    "Your membership (" + m.getMemberCode() + ") expires on " + m.getMembershipExpiryDate() + ".",
                    "MEMBER",
                    m.getId(),
                    72
            );
        }
    }
}
