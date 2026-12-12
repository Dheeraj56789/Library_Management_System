package com.librasphere.security;

import com.librasphere.controller.*;
import com.librasphere.dto.PagedResponse;
import com.librasphere.entity.AppUser;
import com.librasphere.entity.Role;
import com.librasphere.entity.enums.RoleName;
import com.librasphere.repository.MemberRepository;
import com.librasphere.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {
        AuthController.class,
        UserController.class,
        BookController.class,
        DashboardController.class
})
@Import(SecurityConfig.class)
class SecurityAccessTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private AuthService authService;
    @MockitoBean private UserService userService;
    @MockitoBean private CatalogService catalogService;
    @MockitoBean private FileStorageService fileStorageService;
    @MockitoBean private DashboardService dashboardService;
    @MockitoBean private MemberRepository memberRepository;

    private CustomUserDetails buildPrincipal(RoleName roleName) {
        Role role = new Role();
        role.setName(roleName);
        AppUser user = new AppUser();
        user.setId(1L);
        user.setUsername("testuser");
        user.setPasswordHash("hashed");
        user.setEnabled(true);
        user.setRoles(Set.of(role));
        return new CustomUserDetails(user);
    }

    @Test
    void unauthenticatedRequestsToProtectedApiReturn401() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/staff").accept("application/json"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicCatalogEndpointAccessibleWithoutLogin() throws Exception {
        when(catalogService.searchBooks(any(), any(), any(), any(Boolean.class), any(Boolean.class), any(), any(Integer.class), any(Integer.class)))
                .thenReturn(PagedResponse.from(Page.empty()));
        mockMvc.perform(get("/api/v1/books"))
                .andExpect(status().isOk());
    }

    @Test
    void memberForbiddenFromAdminUsersEndpoint() throws Exception {
        mockMvc.perform(get("/api/v1/users")
                        .with(SecurityMockMvcRequestPostProcessors.user(buildPrincipal(RoleName.ROLE_MEMBER)))
                        .accept("application/json"))
                .andExpect(status().isForbidden());
    }

    @Test
    void librarianAllowedOnStaffDashboardButForbiddenFromAdminUsers() throws Exception {
        mockMvc.perform(get("/api/v1/dashboard/staff")
                        .with(SecurityMockMvcRequestPostProcessors.user(buildPrincipal(RoleName.ROLE_LIBRARIAN)))
                        .accept("application/json"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users")
                        .with(SecurityMockMvcRequestPostProcessors.user(buildPrincipal(RoleName.ROLE_LIBRARIAN)))
                        .accept("application/json"))
                .andExpect(status().isForbidden());
    }

    @Test
    void mutatingRequestWithoutCsrfIsRejectedWith403() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void registerWithCsrfValidatesPayload() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                        .with(csrf())
                        .contentType("application/json")
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void memberAllowedOnSharedPagesButForbiddenFromStaffPages() throws Exception {
        var member = SecurityMockMvcRequestPostProcessors.user(buildPrincipal(RoleName.ROLE_MEMBER));
        mockMvc.perform(get("/librarian/loans.html").with(member))
                .andExpect(status().isOk());
        mockMvc.perform(get("/librarian/reservations.html").with(member))
                .andExpect(status().isOk());
        mockMvc.perform(get("/librarian/fines.html").with(member))
                .andExpect(status().isOk());
        mockMvc.perform(get("/librarian/issue-book.html").with(member).accept("application/json"))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/admin/settings.html").with(member).accept("application/json"))
                .andExpect(status().isForbidden());
    }
}
