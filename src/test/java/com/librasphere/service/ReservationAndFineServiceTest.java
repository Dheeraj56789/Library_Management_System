package com.librasphere.service;

import com.librasphere.dto.FineDtos;
import com.librasphere.dto.ReservationDtos;
import com.librasphere.entity.*;
import com.librasphere.entity.enums.*;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReservationAndFineServiceTest {

    @Mock private ReservationRepository reservationRepository;
    @Mock private BookRepository bookRepository;
    @Mock private BookCopyRepository bookCopyRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private BookLoanRepository loanRepository;
    @Mock private SettingsService settingsService;
    @Mock private NotificationService notificationService;
    @Mock private AuditLogService auditLogService;
    @Mock private EntityMapper mapper;
    @Mock private FineRepository fineRepository;
    @Mock private FinePaymentRepository finePaymentRepository;

    @Test
    void createReservationBlockedWhenCopiesAvailableOnShelf() {
        ReservationService service = new ReservationService(reservationRepository, bookRepository,
                bookCopyRepository, memberRepository, loanRepository, settingsService,
                notificationService, auditLogService, mapper);

        AppUser user = new AppUser();
        user.setId(5L);
        Member member = new Member();
        member.setId(12L);
        member.setUser(user);
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setMembershipExpiryDate(LocalDate.now().plusMonths(3));

        Book book = new Book();
        book.setId(20L);
        book.setArchived(false);

        when(memberRepository.findByUserId(5L)).thenReturn(Optional.of(member));
        when(bookRepository.findById(20L)).thenReturn(Optional.of(book));
        when(bookCopyRepository.countByBookIdAndStatus(20L, CopyStatus.AVAILABLE)).thenReturn(2L);

        assertThrows(BusinessRuleException.class, () ->
                service.createReservation(new ReservationDtos.CreateReservationRequest(20L, null), user, false));
    }

    @Test
    void finePartialAndFullPaymentUpdatesStatusCorrectly() {
        FineService fineService = new FineService(fineRepository, finePaymentRepository, auditLogService, mapper);

        AppUser staff = new AppUser();
        staff.setId(1L);
        staff.setUsername("librarian");

        Fine fine = new Fine();
        fine.setId(40L);
        fine.setFineCode("FIN-2026-000040");
        fine.setAmount(new BigDecimal("10.00"));
        fine.setPaidAmount(BigDecimal.ZERO);
        fine.setStatus(FineStatus.UNPAID);

        when(fineRepository.findByIdWithLock(40L)).thenReturn(Optional.of(fine));
        when(fineRepository.save(any(Fine.class))).thenAnswer(inv -> inv.getArgument(0));
        when(finePaymentRepository.findByFineIdOrderByPaidAtDesc(40L)).thenReturn(List.of());

        // Overpayment rejected
        assertThrows(BusinessRuleException.class, () ->
                fineService.recordPayment(40L, new FineDtos.RecordFinePaymentRequest(new BigDecimal("12.00"), PaymentMethod.CASH, null), staff));

        // Partial payment
        fineService.recordPayment(40L, new FineDtos.RecordFinePaymentRequest(new BigDecimal("4.00"), PaymentMethod.CASH, "Partial"), staff);
        assertEquals(FineStatus.PARTIALLY_PAID, fine.getStatus());
        assertEquals(0, new BigDecimal("4.00").compareTo(fine.getPaidAmount()));

        // Remaining balance payment
        fineService.recordPayment(40L, new FineDtos.RecordFinePaymentRequest(new BigDecimal("6.00"), PaymentMethod.CARD_COUNTER, "Settled"), staff);
        assertEquals(FineStatus.PAID, fine.getStatus());
        assertEquals(0, new BigDecimal("10.00").compareTo(fine.getPaidAmount()));
    }
}
