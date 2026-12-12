package com.librasphere.controller;

import com.librasphere.dto.CirculationDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.enums.LoanStatus;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.repository.MemberRepository;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.CirculationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/loans")
@Tag(name = "Circulation / Loans", description = "Book issuance, return processing, renewal, and loan history")
public class LoanController {

    private final CirculationService circulationService;
    private final MemberRepository memberRepository;

    public LoanController(CirculationService circulationService, MemberRepository memberRepository) {
        this.circulationService = circulationService;
        this.memberRepository = memberRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public PagedResponse<CirculationDtos.BookLoanResponse> listLoans(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) LoanStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate fromDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        LocalDateTime fromDt = fromDate != null ? fromDate.atStartOfDay() : null;
        LocalDateTime toDt = toDate != null ? toDate.plusDays(1).atStartOfDay().minusNanos(1) : null;
        return circulationService.searchLoans(memberId, status, search, fromDt, toDt,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "issueDate")));
    }

    @GetMapping("/my")
    public PagedResponse<CirculationDtos.BookLoanResponse> myLoans(
            @RequestParam(required = false) LoanStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AppUser user = SecurityUtils.requireCurrentUser();
        Member member = memberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found."));
        return circulationService.searchLoans(member.getId(), status, search, null, null,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "issueDate")));
    }

    @PostMapping("/issue")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public ResponseEntity<CirculationDtos.BookLoanResponse> issueBook(@Valid @RequestBody CirculationDtos.IssueBookRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(circulationService.issueBook(request, SecurityUtils.requireCurrentUser()));
    }

    @GetMapping("/return-preview")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public CirculationDtos.ReturnPreviewResponse previewReturn(@RequestParam String identifier) {
        return circulationService.previewReturn(identifier);
    }

    @PostMapping("/return")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public CirculationDtos.BookLoanResponse returnBook(@RequestBody CirculationDtos.ReturnBookRequest request) {
        return circulationService.returnBook(request, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/{loanId}/renew")
    public CirculationDtos.BookLoanResponse renewLoan(@PathVariable Long loanId,
                                                      @RequestBody(required = false) CirculationDtos.RenewLoanRequest request) {
        AppUser actor = SecurityUtils.requireCurrentUser();
        return circulationService.renewLoan(loanId, request, actor, SecurityUtils.isStaff(actor));
    }
}
