package com.librasphere.service;

import com.librasphere.dto.AuthDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Member;
import com.librasphere.entity.Role;
import com.librasphere.entity.enums.RoleName;
import com.librasphere.exception.BusinessRuleException;
import com.librasphere.exception.DuplicateResourceException;
import com.librasphere.mapper.EntityMapper;
import com.librasphere.repository.AppUserRepository;
import com.librasphere.repository.MemberRepository;
import com.librasphere.repository.RoleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private AppUserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private MemberRepository memberRepository;
    @Mock private SettingsService settingsService;
    @Mock private AuditLogService auditLogService;
    @Mock private EntityMapper mapper;

    private PasswordEncoder passwordEncoder;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder(4);
        authService = new AuthService(userRepository, roleRepository, memberRepository,
                passwordEncoder, settingsService, auditLogService, mapper);
    }

    @Test
    void registerMemberAssignsOnlyRoleMemberAndHashesPassword() {
        Role memberRole = new Role();
        memberRole.setId(3L);
        memberRole.setName(RoleName.ROLE_MEMBER);

        when(userRepository.existsByUsernameIgnoreCase("alice")).thenReturn(false);
        when(userRepository.existsByEmailIgnoreCase("alice@example.com")).thenReturn(false);
        when(roleRepository.findByName(RoleName.ROLE_MEMBER)).thenReturn(Optional.of(memberRole));
        when(settingsService.getInt("default_borrow_limit", 5)).thenReturn(5);
        when(memberRepository.existsByMemberCodeIgnoreCase(any())).thenReturn(false);
        when(userRepository.save(any(AppUser.class))).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });
        when(memberRepository.save(any(Member.class))).thenAnswer(inv -> {
            Member m = inv.getArgument(0);
            m.setId(20L);
            return m;
        });
        when(mapper.toAuthUserResponse(any(), any())).thenAnswer(inv -> {
            AppUser u = inv.getArgument(0);
            Member m = inv.getArgument(1);
            return new AuthDtos.AuthUserResponse(u.getId(), u.getUsername(), u.getEmail(), u.getFullName(),
                    u.getPhone(), null, java.util.Set.of("ROLE_MEMBER"), m.getId(), m.getMemberCode(),
                    m.getMembershipStatus().name(), m.getMembershipExpiryDate(), m.getMaxBorrowLimit(),
                    m.getAddress(), m.getDateOfBirth(), null);
        });

        var req = new AuthDtos.RegisterRequest("alice", "Alice@Example.com", "Alice Wonderland",
                "+1-555-0100", "123 Book St", LocalDate.of(2000, 1, 1), "StrongPass123");

        AuthDtos.AuthUserResponse res = authService.registerMember(req);

        assertEquals(java.util.Set.of("ROLE_MEMBER"), res.roles());
        ArgumentCaptor<AppUser> userCaptor = ArgumentCaptor.forClass(AppUser.class);
        verify(userRepository).save(userCaptor.capture());
        AppUser saved = userCaptor.getValue();
        assertNotEquals("StrongPass123", saved.getPasswordHash());
        assertTrue(passwordEncoder.matches("StrongPass123", saved.getPasswordHash()));
        assertEquals("alice@example.com", saved.getEmail());
    }

    @Test
    void registerMemberRejectsDuplicateUsername() {
        when(userRepository.existsByUsernameIgnoreCase("alice")).thenReturn(true);
        var req = new AuthDtos.RegisterRequest("alice", "alice@example.com", "Alice", null, null, null, "StrongPass123");
        assertThrows(DuplicateResourceException.class, () -> authService.registerMember(req));
    }

    @Test
    void changePasswordVerifiesCurrentPassword() {
        AppUser user = new AppUser();
        user.setId(1L);
        user.setUsername("alice");
        user.setPasswordHash(passwordEncoder.encode("OldPass123"));
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThrows(BusinessRuleException.class, () ->
                authService.changePassword(user, new AuthDtos.ChangePasswordRequest("WrongPass", "NewPass123!")));

        authService.changePassword(user, new AuthDtos.ChangePasswordRequest("OldPass123", "NewPass123!"));
        assertTrue(passwordEncoder.matches("NewPass123!", user.getPasswordHash()));
    }
}
