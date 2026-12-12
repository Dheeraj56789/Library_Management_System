package com.librasphere.service;

import com.librasphere.dto.FineDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Fine;
import com.librasphere.entity.FinePayment;
import com.librasphere.entity.enums.FineStatus;
import com.librasphere.entity.enums.PaymentMethod;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.FinePaymentRepository;
import com.librasphere.repository.FineRepository;
import com.librasphere.validation.CodeGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
public class FineService {

    private final FineRepository fineRepository;
    private final FinePaymentRepository finePaymentRepository;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public FineService(FineRepository fineRepository,
                       FinePaymentRepository finePaymentRepository,
                       AuditLogService auditLogService,
                       EntityMapper mapper) {
        this.fineRepository = fineRepository;
        this.finePaymentRepository = finePaymentRepository;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<FineDtos.FineResponse> searchFines(Long memberId,
                                                            FineStatus status,
                                                            String search,
                                                            LocalDateTime fromDate,
                                                            LocalDateTime toDate,
                                                            Pageable pageable) {
        String normalized = (search == null || search.isBlank()) ? null : search.trim();
        Page<Fine> page = fineRepository.searchFines(memberId, status, normalized, fromDate, toDate, pageable);
        return PagedResponse.from(page.map(f -> mapper.toFineResponse(f, finePaymentRepository.findByFineIdOrderByPaidAtDesc(f.getId()))));
    }

    @Transactional(readOnly = true)
    public FineDtos.FineResponse getFine(Long id) {
        Fine fine = fineRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Fine record not found."));
        List<FinePayment> payments = finePaymentRepository.findByFineIdOrderByPaidAtDesc(fine.getId());
        return mapper.toFineResponse(fine, payments);
    }

    @Transactional
    public FineDtos.FineResponse recordPayment(Long fineId, FineDtos.RecordFinePaymentRequest request, AppUser staffUser) {
        Fine fine = fineRepository.findByIdWithLock(fineId)
                .orElseThrow(() -> new ResourceNotFoundException("Fine record not found."));

        if (fine.getStatus() == FineStatus.PAID || fine.getStatus() == FineStatus.WAIVED) {
            throw new BusinessRuleException("This fine is already settled (" + fine.getStatus() + ").");
        }
        if (request.paymentMethod() == PaymentMethod.WAIVER) {
            throw new BusinessRuleException("Use the waive endpoint to waive a fine.");
        }

        BigDecimal remaining = fine.getRemainingBalance();
        if (request.amount().compareTo(remaining) > 0) {
            throw new BusinessRuleException("Payment amount ($" + request.amount()
                    + ") exceeds remaining fine balance ($" + remaining + ").");
        }

        FinePayment payment = new FinePayment();
        payment.setPaymentReference(CodeGenerator.generateCode("PAY"));
        payment.setFine(fine);
        payment.setAmount(request.amount());
        payment.setPaymentMethod(request.paymentMethod());
        payment.setReceivedByUser(staffUser);
        payment.setNotes(request.notes() != null && !request.notes().isBlank() ? request.notes().trim() : "Recorded at library desk");
        payment.setPaidAt(LocalDateTime.now());
        finePaymentRepository.save(payment);

        BigDecimal updatedPaid = fine.getPaidAmount().add(request.amount());
        fine.setPaidAmount(updatedPaid);
        if (updatedPaid.compareTo(fine.getAmount()) >= 0) {
            fine.setStatus(FineStatus.PAID);
        } else {
            fine.setStatus(FineStatus.PARTIALLY_PAID);
        }
        Fine saved = fineRepository.save(fine);

        auditLogService.log(staffUser, "RECORD_FINE_PAYMENT", "FINE", saved.getId(),
                "Recorded $" + request.amount() + " (" + request.paymentMethod() + ") for fine " + saved.getFineCode());

        List<FinePayment> payments = finePaymentRepository.findByFineIdOrderByPaidAtDesc(saved.getId());
        return mapper.toFineResponse(saved, payments);
    }

    @Transactional
    public FineDtos.FineResponse waiveFine(Long fineId, FineDtos.WaiveFineRequest request, AppUser staffUser) {
        Fine fine = fineRepository.findByIdWithLock(fineId)
                .orElseThrow(() -> new ResourceNotFoundException("Fine record not found."));

        if (fine.getStatus() == FineStatus.PAID || fine.getStatus() == FineStatus.WAIVED) {
            throw new BusinessRuleException("This fine is already settled (" + fine.getStatus() + ").");
        }

        BigDecimal waivedBalance = fine.getRemainingBalance();
        FinePayment waiverRecord = new FinePayment();
        waiverRecord.setPaymentReference(CodeGenerator.generateCode("WAV"));
        waiverRecord.setFine(fine);
        waiverRecord.setAmount(waivedBalance);
        waiverRecord.setPaymentMethod(PaymentMethod.WAIVER);
        waiverRecord.setReceivedByUser(staffUser);
        waiverRecord.setNotes("Waived: " + request.reason().trim());
        waiverRecord.setPaidAt(LocalDateTime.now());
        finePaymentRepository.save(waiverRecord);

        fine.setStatus(FineStatus.WAIVED);
        fine.setWaivedByUser(staffUser);
        fine.setReason(fine.getReason() + " [Waived: " + request.reason().trim() + "]");
        Fine saved = fineRepository.save(fine);

        auditLogService.log(staffUser, "WAIVE_FINE", "FINE", saved.getId(),
                "Waived remaining $" + waivedBalance + " on fine " + saved.getFineCode() + " (" + request.reason().trim() + ")");

        List<FinePayment> payments = finePaymentRepository.findByFineIdOrderByPaidAtDesc(saved.getId());
        return mapper.toFineResponse(saved, payments);
    }
}
