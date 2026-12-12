package com.librasphere.service;

import com.librasphere.dto.MemberDtos;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.Role;
import com.librasphere.entity.enums.MembershipStatus;
import com.librasphere.entity.enums.RoleName;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.DuplicateResourceException;
import com.librasphere.exception.ResourceNotFoundException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.AppUserRepository;
import com.librasphere.repository.MemberRepository;
import com.librasphere.repository.RoleRepository;
import com.librasphere.validation.CodeGenerator;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
public class MemberService {

    private final MemberRepository memberRepository;
    private final AppUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public MemberService(MemberRepository memberRepository,
                         AppUserRepository userRepository,
                         RoleRepository roleRepository,
                         PasswordEncoder passwordEncoder,
                         SettingsService settingsService,
                         AuditLogService auditLogService,
                         EntityMapper mapper) {
        this.memberRepository = memberRepository;
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.settingsService = settingsService;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public PagedResponse<MemberDtos.MemberResponse> searchMembers(String search,
                                                                  MembershipStatus status,
                                                                  Pageable pageable) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<Member> page = memberRepository.searchMembers(normalizedSearch, status, pageable);
        return PagedResponse.from(page.map(mapper::toMemberResponse));
    }

    @Transactional(readOnly = true)
    public MemberDtos.MemberResponse getMember(Long id) {
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found with id: " + id));
        return mapper.toMemberResponse(member);
    }

    @Transactional
    public MemberDtos.MemberResponse createMember(MemberDtos.CreateMemberRequest request, AppUser actor) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already registered.");
        }

        Role memberRole = roleRepository.findByName(RoleName.ROLE_MEMBER)
                .orElseThrow(() -> new ResourceNotFoundException("ROLE_MEMBER not found."));

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.getRoles().add(memberRole);
        AppUser savedUser = userRepository.save(user);

        LocalDate start = request.membershipStartDate() != null ? request.membershipStartDate() : LocalDate.now();
        LocalDate expiry = request.membershipExpiryDate() != null ? request.membershipExpiryDate() : start.plusYears(1);
        if (expiry.isBefore(start)) {
            throw new BusinessRuleException("Membership expiry date cannot be earlier than start date.");
        }

        Member member = new Member();
        member.setUser(savedUser);
        member.setMemberCode(generateUniqueMemberCode());
        member.setAddress(trimToNull(request.address()));
        member.setDateOfBirth(request.dateOfBirth());
        member.setMembershipStartDate(start);
        member.setMembershipExpiryDate(expiry);
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setMaxBorrowLimit(request.maxBorrowLimit() != null
                ? request.maxBorrowLimit()
                : settingsService.getInt("default_borrow_limit", 5));
        member.setNotes(trimToNull(request.notes()));

        Member saved = memberRepository.save(member);
        auditLogService.log(actor, "CREATE_MEMBER", "MEMBER", saved.getId(),
                "Registered member " + saved.getMemberCode() + " (" + savedUser.getFullName() + ")");
        return mapper.toMemberResponse(saved);
    }

    @Transactional
    public MemberDtos.MemberResponse updateMember(Long id, MemberDtos.UpdateMemberRequest request, AppUser actor) {
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        AppUser user = member.getUser();

        String newEmail = request.email().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(newEmail) && userRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new DuplicateResourceException("Email '" + newEmail + "' is already in use.");
        }
        if (request.membershipExpiryDate().isBefore(member.getMembershipStartDate())) {
            throw new BusinessRuleException("Membership expiry date cannot precede start date.");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(newEmail);
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        member.setAddress(trimToNull(request.address()));
        member.setDateOfBirth(request.dateOfBirth());
        member.setMembershipExpiryDate(request.membershipExpiryDate());
        member.setMembershipStatus(request.membershipStatus());
        member.setMaxBorrowLimit(request.maxBorrowLimit());
        member.setNotes(trimToNull(request.notes()));

        Member saved = memberRepository.save(member);
        auditLogService.log(actor, "UPDATE_MEMBER", "MEMBER", saved.getId(),
                "Updated member " + saved.getMemberCode());
        return mapper.toMemberResponse(saved);
    }

    @Transactional
    public MemberDtos.MemberResponse updateMembershipStatus(Long id,
                                                            MemberDtos.MemberStatusUpdateRequest request,
                                                            AppUser actor) {
        Member member = memberRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Member not found."));
        MembershipStatus previous = member.getMembershipStatus();
        member.setMembershipStatus(request.membershipStatus());
        if (request.notes() != null && !request.notes().isBlank()) {
            member.setNotes(request.notes().trim());
        }
        if (request.membershipStatus() == MembershipStatus.ACTIVE
                && member.getMembershipExpiryDate().isBefore(LocalDate.now())) {
            member.setMembershipExpiryDate(LocalDate.now().plusYears(1));
        }

        Member saved = memberRepository.save(member);
        auditLogService.log(actor, "UPDATE_MEMBER_STATUS", "MEMBER", saved.getId(),
                "Changed member " + saved.getMemberCode() + " status from " + previous + " to " + request.membershipStatus());
        return mapper.toMemberResponse(saved);
    }

    private String generateUniqueMemberCode() {
        String code;
        do {
            code = CodeGenerator.generateCode("MEM");
        } while (memberRepository.existsByMemberCodeIgnoreCase(code));
        return code;
    }

    private String trimToNull(String val) {
        return (val == null || val.isBlank()) ? null : val.trim();
    }
}
