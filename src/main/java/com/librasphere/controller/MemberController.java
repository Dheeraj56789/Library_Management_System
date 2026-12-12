package com.librasphere.controller;

import com.librasphere.dto.MemberDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.enums.MembershipStatus;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.MemberService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/members")
@PreAuthorize("hasAnyRole('ADMIN', 'LIBRARIAN')")
@Tag(name = "Members", description = "Library member profiles and membership lifecycle management")
public class MemberController {

    private final MemberService memberService;

    public MemberController(MemberService memberService) {
        this.memberService = memberService;
    }

    @GetMapping
    public PagedResponse<MemberDtos.MemberResponse> listMembers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) MembershipStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return memberService.searchMembers(search, status, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt")));
    }

    @GetMapping("/{id}")
    public MemberDtos.MemberResponse getMember(@PathVariable Long id) {
        return memberService.getMember(id);
    }

    @PostMapping
    public ResponseEntity<MemberDtos.MemberResponse> createMember(@Valid @RequestBody MemberDtos.CreateMemberRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(memberService.createMember(request, SecurityUtils.requireCurrentUser()));
    }

    @PutMapping("/{id}")
    public MemberDtos.MemberResponse updateMember(@PathVariable Long id,
                                                  @Valid @RequestBody MemberDtos.UpdateMemberRequest request) {
        return memberService.updateMember(id, request, SecurityUtils.requireCurrentUser());
    }

    @PatchMapping("/{id}/status")
    public MemberDtos.MemberResponse updateStatus(@PathVariable Long id,
                                                  @Valid @RequestBody MemberDtos.MemberStatusUpdateRequest request) {
        return memberService.updateMembershipStatus(id, request, SecurityUtils.requireCurrentUser());
    }
}
