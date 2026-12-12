package com.librasphere.controller;

import com.librasphere.dto.PagedResponse;
import com.librasphere.dto.ReservationDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.enums.ReservationStatus;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.repository.MemberRepository;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.ReservationService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/reservations")
@Tag(name = "Reservations", description = "FIFO book reservation queue and cancellation")
public class ReservationController {

    private final ReservationService reservationService;
    private final MemberRepository memberRepository;

    public ReservationController(ReservationService reservationService, MemberRepository memberRepository) {
        this.reservationService = reservationService;
        this.memberRepository = memberRepository;
    }

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
    public PagedResponse<ReservationDtos.ReservationResponse> listReservations(
            @RequestParam(required = false) Long memberId,
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return reservationService.searchReservations(memberId, status, search, null, null,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "reservedAt")));
    }

    @GetMapping("/my")
    public PagedResponse<ReservationDtos.ReservationResponse> myReservations(
            @RequestParam(required = false) ReservationStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        AppUser user = SecurityUtils.requireCurrentUser();
        Member member = memberRepository.findByUserId(user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Member profile not found."));
        return reservationService.searchReservations(member.getId(), status, null, null, null,
                PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "reservedAt")));
    }

    @PostMapping
    public ResponseEntity<ReservationDtos.ReservationResponse> createReservation(
            @Valid @RequestBody ReservationDtos.CreateReservationRequest request) {
        AppUser actor = SecurityUtils.requireCurrentUser();
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(reservationService.createReservation(request, actor, SecurityUtils.isStaff(actor)));
    }

    @PostMapping("/{id}/cancel")
    public ReservationDtos.ReservationResponse cancelReservation(@PathVariable Long id) {
        AppUser actor = SecurityUtils.requireCurrentUser();
        return reservationService.cancelReservation(id, actor, SecurityUtils.isStaff(actor));
    }
}
