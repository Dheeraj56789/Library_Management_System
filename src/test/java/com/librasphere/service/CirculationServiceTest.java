package com.librasphere.service;

import com.librasphere.dto.CirculationDtos;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.*;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CirculationServiceTest {

    @Mock private BookLoanRepository loanRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private ReservationRepository reservationRepository;
    @Mock private FineRepository fineRepository;
    @Mock private SettingsService settingsService;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogService auditLogService;
    @Mock private EntityMapper mapper;

    private CirculationService circulationService;
    private AppUser staffUser;
    private Member member;
    private Book book;
    private BookCopy copy;

    @BeforeEach
    void setUp() {
        circulationService = new CirculationService(loanRepository, bookCopyRepository, memberRepository,
                reservationRepository, fineRepository, settingsService, notificationService, auditLogService, mapper);

        staffUser = new AppUser();
        staffUser.setId(2L);
        staffUser.setUsername("librarian");

        AppUser memberUser = new AppUser();
        memberUser.setId(3L);
        memberUser.setUsername("member");
        memberUser.setFullName("Aarav Sharma");

        member = new Member();
        member.setId(10L);
        member.setUser(memberUser);
        member.setMemberCode("MEM-2026-0001");
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setMembershipExpiryDate(LocalDate.now().plusMonths(6));
        member.setMaxBorrowLimit(5);

        book = new Book();
        book.setId(50L);
        book.setTitle("Designing Data-Intensive Applications");
        book.setArchived(false);

        copy = new BookCopy();
        copy.setId(100L);
        copy.setBook(book);
        copy.setCopyCode("CPY-2026-AAA111");
        copy.setBarcode("LS-2026-AAA111");
        copy.setStatus(CopyStatus.AVAILABLE);
    }

    @Test
    void issueBookSucceedsAndMarksCopyIssued() {
        when(memberRepository.findByIdWithLock(10L)).thenReturn(Optional.of(member));
        when(bookCopyRepository.findByIdWithLock(100L)).thenReturn(Optional.of(copy));
        when(settingsService.getBigDecimal("max_unpaid_fine_before_block", new BigDecimal("25.00")))
                .thenReturn(new BigDecimal("25.00"));
        when(fineRepository.sumOutstandingByMemberId(10L)).thenReturn(BigDecimal.ZERO);
        when(loanRepository.countByMemberIdAndStatusIn(eq(10L), any())).thenReturn(1L);
        when(loanRepository.existsByBookCopyIdAndStatusIn(eq(100L), any())).thenReturn(false);
        when(settingsService.getInt("default_loan_days", 14)).thenReturn(14);
        when(settingsService.getInt("max_renewals", 2)).thenReturn(2);
        when(settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50")))
                .thenReturn(new BigDecimal("1.50"));
        when(loanRepository.save(any(BookLoan.class))).thenAnswer(inv -> {
            BookLoan l = inv.getArgument(0);
            l.setId(999L);
            return l;
        });

        circulationService.issueBook(new CirculationDtos.IssueBookRequest(10L, 100L, null, null), staffUser);

        assertEquals(CopyStatus.ISSUED, copy.getStatus());
        verify(bookCopyRepository).save(copy);
        verify(loanRepository).save(any(BookLoan.class));
        verify(notificationService).send(eq(member.getUser()), eq(NotificationType.BOOK_ISSUED), any(), any(), eq("LOAN"), eq(999L));
    }

    @Test
    void issueBookBlockedWhenBorrowLimitReached() {
        when(memberRepository.findByIdWithLock(10L)).thenReturn(Optional.of(member));
        when(bookCopyRepository.findByIdWithLock(100L)).thenReturn(Optional.of(copy));
        when(settingsService.getBigDecimal("max_unpaid_fine_before_block", new BigDecimal("25.00")))
                .thenReturn(new BigDecimal("25.00"));
        when(fineRepository.sumOutstandingByMemberId(10L)).thenReturn(BigDecimal.ZERO);
        when(loanRepository.countByMemberIdAndStatusIn(eq(10L), any())).thenReturn(5L);

        assertThrows(BusinessRuleException.class, () ->
                circulationService.issueBook(new CirculationDtos.IssueBookRequest(10L, 100L, null, null), staffUser));
    }

    @Test
    void returnOverdueBookAssessesFineAndPromotesWaitingReservation() {
        copy.setStatus(CopyStatus.ISSUED);
        BookLoan loan = new BookLoan();
        loan.setId(77L);
        loan.setLoanCode("LN-2026-000077");
        loan.setMember(member);
        loan.setBookCopy(copy);
        loan.setIssueDate(LocalDateTime.now().minusDays(20));
        loan.setDueDate(LocalDateTime.now().minusDays(4));
        loan.setStatus(LoanStatus.OVERDUE);

        AppUser waiterUser = new AppUser();
        waiterUser.setId(4L);
        waiterUser.setUsername("waiter");
        Member waiter = new Member();
        waiter.setId(11L);
        waiter.setUser(waiterUser);
        Reservation waitingRes = new Reservation();
        waitingRes.setId(55L);
        waitingRes.setBook(book);
        waitingRes.setMember(waiter);
        waitingRes.setQueuePosition(1);
        waitingRes.setStatus(ReservationStatus.WAITING);

        when(loanRepository.findByIdWithLock(77L)).thenReturn(Optional.of(loan));
        when(bookCopyRepository.findByIdWithLock(100L)).thenReturn(Optional.of(copy));
        when(settingsService.getBigDecimal("daily_fine_amount", new BigDecimal("1.50")))
                .thenReturn(new BigDecimal("1.50"));
        when(fineRepository.findByLoanId(77L)).thenReturn(Optional.empty());
        when(fineRepository.save(any(Fine.class))).thenAnswer(inv -> {
            Fine f = inv.getArgument(0);
            f.setId(300L);
            return f;
        });
        when(reservationRepository.findWaitingQueueByBookIdWithLock(50L)).thenReturn(List.of(waitingRes));
        when(settingsService.getInt("reservation_pickup_expiry_hours", 48)).thenReturn(48);
        when(settingsService.getInt("max_renewals", 2)).thenReturn(2);
        when(loanRepository.save(any(BookLoan.class))).thenAnswer(inv -> inv.getArgument(0));

        circulationService.returnBook(new CirculationDtos.ReturnBookRequest(77L, null, null, false, false, null), staffUser);

        ArgumentCaptor<Fine> fineCaptor = ArgumentCaptor.forClass(Fine.class);
        verify(fineRepository).save(fineCaptor.capture());
        assertEquals(0, new BigDecimal("6.00").compareTo(fineCaptor.getValue().getAmount()));
        assertEquals(FineStatus.UNPAID, fineCaptor.getValue().getStatus());

        assertEquals(ReservationStatus.READY_FOR_PICKUP, waitingRes.getStatus());
        assertEquals(CopyStatus.RESERVED, copy.getStatus());
        assertEquals(LoanStatus.RETURNED, loan.getStatus());
    }

    @Test
    void renewLoanBlockedWhenReservationExists() {
        BookLoan loan = new BookLoan();
        loan.setId(88L);
        loan.setMember(member);
        loan.setBookCopy(copy);
        loan.setDueDate(LocalDateTime.now().plusDays(3));
        loan.setRenewalCount(0);
        loan.setStatus(LoanStatus.ACTIVE);

        when(loanRepository.findByIdWithLock(88L)).thenReturn(Optional.of(loan));
        when(settingsService.getInt("max_renewals", 2)).thenReturn(2);
        when(reservationRepository.existsByBookIdAndStatusIn(eq(50L), any())).thenReturn(true);

        assertThrows(BusinessRuleException.class, () ->
                circulationService.renewLoan(88L, null, member.getUser(), false));
    }
}
