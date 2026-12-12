package com.librasphere.service;

import com.librasphere.dto.AuthDtos;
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
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Service
public class AuthService {

    private final AppUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public AuthService(AppUserRepository userRepository,
                       RoleRepository roleRepository,
                       MemberRepository memberRepository,
                       PasswordEncoder passwordEncoder,
                       SettingsService settingsService,
                       AuditLogService auditLogService,
                       EntityMapper mapper) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.memberRepository = memberRepository;
        this.passwordEncoder = passwordEncoder;
        this.settingsService = settingsService;
        this.auditLogService = auditLogService;
        this.mapper = mapper;
    }

    @Transactional
    public AuthDtos.AuthUserResponse registerMember(AuthDtos.RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' is already taken.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("An account with email '" + email + "' already exists.");
        }

        // Security rule: public registration ALWAYS assigns ROLE_MEMBER only.
        Role memberRole = roleRepository.findByName(RoleName.ROLE_MEMBER)
                .orElseThrow(() -> new ResourceNotFoundException("ROLE_MEMBER is not configured."));

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(trimToNull(request.phone()));
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(true);
        user.setAccountLocked(false);
        user.getRoles().add(memberRole);

        AppUser savedUser = userRepository.save(user);

        Member member = new Member();
        member.setUser(savedUser);
        member.setMemberCode(generateUniqueMemberCode());
        member.setAddress(trimToNull(request.address()));
        member.setDateOfBirth(request.dateOfBirth());
        LocalDate today = LocalDate.now();
        member.setMembershipStartDate(today);
        member.setMembershipExpiryDate(today.plusYears(1));
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setMaxBorrowLimit(settingsService.getInt("default_borrow_limit", 5));

        Member savedMember = memberRepository.save(member);
        auditLogService.log(savedUser, "REGISTER_MEMBER", "MEMBER", savedMember.getId(),
                "Self-registered member " + savedMember.getMemberCode());

        return mapper.toAuthUserResponse(savedUser, savedMember);
    }

    @Transactional(readOnly = true)
    public AuthDtos.AuthUserResponse getCurrentUser(AppUser user) {
        Member member = memberRepository.findByUserId(user.getId()).orElse(null);
        return mapper.toAuthUserResponse(user, member);
    }

    @Transactional
    public AuthDtos.AuthUserResponse updateOwnProfile(AppUser currentUser, AuthDtos.UpdateProfileRequest request) {
        AppUser user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String newEmail = request.email().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(newEmail) && userRepository.existsByEmailIgnoreCase(newEmail)) {
            throw new DuplicateResourceException("Email '" + newEmail + "' is already in use.");
        }

        user.setFullName(request.fullName().trim());
        user.setEmail(newEmail);
        user.setPhone(trimToNull(request.phone()));
        userRepository.save(user);

        Member member = memberRepository.findByUserId(user.getId()).orElse(null);
        if (member != null) {
            member.setAddress(trimToNull(request.address()));
            member.setDateOfBirth(request.dateOfBirth());
            memberRepository.save(member);
        }

        auditLogService.log(user, "UPDATE_PROFILE", "APP_USER", user.getId(), "Updated personal profile");
        return mapper.toAuthUserResponse(user, member);
    }

    @Transactional
    public void changePassword(AppUser currentUser, AuthDtos.ChangePasswordRequest request) {
        AppUser user = userRepository.findById(currentUser.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("Current password is incorrect.");
        }
        if (passwordEncoder.matches(request.newPassword(), user.getPasswordHash())) {
            throw new BusinessRuleException("New password must be different from your current password.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        userRepository.save(user);
        auditLogService.log(user, "CHANGE_PASSWORD", "APP_USER", user.getId(), "Changed account password");
    }

    @Transactional
    public void recordLoginSuccess(Long userId) {
        userRepository.findById(userId).ifPresent(user -> {
            user.setLastLoginAt(LocalDateTime.now());
            userRepository.save(user);
            auditLogService.log(user, "LOGIN", "APP_USER", user.getId(), "User logged in");
        });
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
