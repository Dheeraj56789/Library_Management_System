package com.librasphere.controller;

import com.librasphere.dto.AuthDtos;
import com.librasphere.entity.AppUser;
import com.librasphere.security.CustomUserDetails;
import com.librasphere.security.SecurityUtils;
import com.librasphere.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Authentication", description = "Session login, member self-registration, CSRF, and profile endpoints")
public class AuthController {

    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final AuthService authService;

    public AuthController(AuthenticationManager authenticationManager,
                          SecurityContextRepository securityContextRepository,
                          AuthService authService) {
        this.authenticationManager = authenticationManager;
        this.securityContextRepository = securityContextRepository;
        this.authService = authService;
    }

    @GetMapping("/csrf")
    @Operation(summary = "Issue CSRF token cookie and return token metadata")
    public Map<String, String> csrf(CsrfToken token) {
        return Map.of("token", token.getToken(), "headerName", token.getHeaderName());
    }

    @PostMapping("/login")
    @Operation(summary = "Authenticate user and establish HTTP-only session cookie")
    public ResponseEntity<AuthDtos.AuthUserResponse> login(@Valid @RequestBody AuthDtos.LoginRequest request,
                                                           HttpServletRequest httpRequest,
                                                           HttpServletResponse httpResponse) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.usernameOrEmail().trim(), request.password())
        );

        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        securityContextRepository.saveContext(context, httpRequest, httpResponse);

        CustomUserDetails principal = (CustomUserDetails) authentication.getPrincipal();
        authService.recordLoginSuccess(principal.getId());
        return ResponseEntity.ok(authService.getCurrentUser(principal.getUser()));
    }

    @PostMapping("/register")
    @Operation(summary = "Self-register a new library member (always ROLE_MEMBER)")
    public ResponseEntity<AuthDtos.AuthUserResponse> register(@Valid @RequestBody AuthDtos.RegisterRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerMember(request));
    }

    @PostMapping("/logout")
    @Operation(summary = "Invalidate session and log out")
    public ResponseEntity<AuthDtos.MessageResponse> logout(HttpServletRequest request, HttpServletResponse response) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        new SecurityContextLogoutHandler().logout(request, response, auth);
        return ResponseEntity.ok(new AuthDtos.MessageResponse("Logged out successfully."));
    }

    @GetMapping("/me")
    @Operation(summary = "Get currently authenticated user profile or 401 if unauthenticated")
    public ResponseEntity<?> me() {
        AppUser user = SecurityUtils.getCurrentUserOrNull();
        if (user == null) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("authenticated", false, "message", "Not authenticated"));
        }
        return ResponseEntity.ok(authService.getCurrentUser(user));
    }

    @PutMapping("/profile")
    @Operation(summary = "Update authenticated user's own profile")
    public ResponseEntity<AuthDtos.AuthUserResponse> updateProfile(@Valid @RequestBody AuthDtos.UpdateProfileRequest request) {
        AppUser user = SecurityUtils.requireCurrentUser();
        return ResponseEntity.ok(authService.updateOwnProfile(user, request));
    }

    @PostMapping("/change-password")
    @Operation(summary = "Change authenticated user's password")
    public ResponseEntity<AuthDtos.MessageResponse> changePassword(@Valid @RequestBody AuthDtos.ChangePasswordRequest request) {
        AppUser user = SecurityUtils.requireCurrentUser();
        authService.changePassword(user, request);
        return ResponseEntity.ok(new AuthDtos.MessageResponse("Password changed successfully."));
    }
}
