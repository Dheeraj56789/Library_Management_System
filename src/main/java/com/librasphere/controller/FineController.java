package com.librasphere.controller;

import com.librasphere.dto.FineDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.enums.FineStatus;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.repository.MemberRepository;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.FineService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/fines")
@Tag(name = "Fines", description = "Overdue fine tracking, counter payments, and waivers")
public class FineController {

    private final FineService fineService;
    private final MemberRepository memberRepository;

    public FineController(FineService fineService, MemberRepository memberRepository) {
        this.fineService = fineService;
        this.memberRepository = memberRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public PagedResponse<FineDtos.FineResponse> listFines(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) FineStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fineService.searchFines(memberId, status, search, null, null,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/my")
    public PagedResponse<FineDtos.FineResponse> myFines(
            @RequestParam(required = false) FineStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AppUser user = SecurityUtils.requireCurrentUser();
        Member member = memberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found."));
        return fineService.searchFines(member.getId(), status, null, null, null,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public FineDtos.FineResponse getFine(@PathVariable Long id) {
        return fineService.getFine(id);
    }

    @PostMapping("/{id}/payments")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public FineDtos.FineResponse recordPayment(@PathVariable Long id,
                                               @Valid @RequestBody FineDtos.RecordFinePaymentRequest request) {
        return fineService.recordPayment(id, request, SecurityUtils.requireCurrentUser());
    }

    @PostMapping("/{id}/waive")
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public FineDtos.FineResponse waiveFine(@PathVariable Long id,
                                           @Valid @RequestBody FineDtos.WaiveFineRequest request) {
        return fineService.waiveFine(id, request, SecurityUtils.requireCurrentUser());
    }
}
