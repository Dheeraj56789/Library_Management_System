package com.librasphere.service;

import com.librasphere.dto.PagedResponse;
import com.librasphere.dto.UserDtos;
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
import java.util.HashSet;
import java.util.Set;

@Service
public class UserService {

    private final AppUserRepository userRepository;
    private final RoleRepository roleRepository;
    private final MemberRepository memberRepository;
    private final PasswordEncoder passwordEncoder;
    private final SettingsService settingsService;
    private final AuditLogService auditLogService;
    private final EntityMapper mapper;

    public UserService(AppUserRepository userRepository,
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

    @Transactional(readOnly = true)
    public PagedResponse<UserDtos.UserSummaryResponse> searchUsers(String search, RoleName role, Pageable pageable) {
        String normalizedSearch = (search == null || search.isBlank()) ? null : search.trim();
        Page<AppUser> page = userRepository.searchUsers(normalizedSearch, role, pageable);
        return PagedResponse.from(page.map(mapper::toUserSummary));
    }

    @Transactional(readOnly = true)
    public UserDtos.UserSummaryResponse getUser(Long id) {
        AppUser user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));
        return mapper.toUserSummary(user);
    }

    @Transactional
    public UserDtos.UserSummaryResponse createUser(UserDtos.CreateUserRequest request, AppUser actor) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase();

        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new DuplicateResourceException("Username '" + username + "' already exists.");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' already exists.");
        }

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setEnabled(request.enabled());
        user.setRoles(resolveRoles(request.roles()));

        AppUser saved = userRepository.save(user);

        if (request.roles().contains(RoleName.ROLE_MEMBER)) {
            ensureMemberProfile(saved);
        }

        auditLogService.log(actor, "CREATE_USER", "APP_USER", saved.getId(),
                "Created user '" + saved.getUsername() + "' with roles " + request.roles());
        return mapper.toUserSummary(saved);
    }

    @Transactional
    public UserDtos.UserSummaryResponse updateUser(Long id, UserDtos.UpdateUserRequest request, AppUser actor) {
        AppUser user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found."));

        String email = request.email().trim().toLowerCase();
        if (!user.getEmail().equalsIgnoreCase(email) && userRepository.existsByEmailIgnoreCase(email)) {
            throw new DuplicateResourceException("Email '" + email + "' is already in use.");
        }

        if (actor.getId().equals(id) && (!request.enabled() || request.accountLocked())) {
            throw new BusinessRuleException("You cannot disable or lock your own active admin account.");
        }
        if (actor.getId().equals(id) && !request.roles().contains(RoleName.ROLE_ADMIN)) {
            throw new BusinessRuleException("You cannot remove ROLE_ADMIN from your own account.");
        }

        user.setEmail(email);
        user.setFullName(request.fullName().trim());
        user.setPhone(request.phone() != null ? request.phone().trim() : null);
        user.setEnabled(request.enabled());
        user.setAccountLocked(request.accountLocked());
        user.setRoles(resolveRoles(request.roles()));

        AppUser saved = userRepository.save(user);
        if (request.roles().contains(RoleName.ROLE_MEMBER)) {
            ensureMemberProfile(saved);
        }

        auditLogService.log(actor, "UPDATE_USER", "APP_USER", saved.getId(),
                "Updated user '" + saved.getUsername() + "'");
        return mapper.toUserSummary(saved);
    }

    private Set<Role> resolveRoles(Set<RoleName> roleNames) {
        Set<Role> roles = new HashSet<>();
        for (RoleName roleName : roleNames) {
            Role role = roleRepository.findByName(roleName)
                    .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + roleName));
            roles.add(role);
        }
        return roles;
    }

    private void ensureMemberProfile(AppUser user) {
        if (memberRepository.findByUserId(user.getId()).isPresent()) {
            return;
        }
        Member member = new Member();
        member.setUser(user);
        String code;
        do {
            code = CodeGenerator.generateCode("MEM");
        } while (memberRepository.existsByMemberCodeIgnoreCase(code));
        member.setMemberCode(code);
        member.setMembershipStartDate(LocalDate.now());
        member.setMembershipExpiryDate(LocalDate.now().plusYears(1));
        member.setMembershipStatus(MembershipStatus.ACTIVE);
        member.setMaxBorrowLimit(settingsService.getInt("default_borrow_limit", 5));
        memberRepository.save(member);
    }
}
