package com.librasphere.security;

import com.librasphere.entity.AppUser;
import com.librasphere.entity.enums.RoleName;
import com.librasphere.exception.UnauthorizedActionException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class SecurityUtils {

    private SecurityUtils() {}

    public static AppUser getCurrentUserOrNull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.isAuthenticated() && auth.getPrincipal() instanceof CustomUserDetails details) {
            return details.getUser();
        }
        return null;
    }

    public static AppUser requireCurrentUser() {
        AppUser user = getCurrentUserOrNull();
        if (user == null) {
            throw new UnauthorizedActionException("Authentication required.");
        }
        return user;
    }

    public static boolean isStaff(AppUser user) {
        return user != null && user.getRoles().stream()
                .anyMatch(r -> r.getName() == RoleName.ROLE_ADMIN || r.getName() == RoleName.ROLE_LIBRARIAN);
    }
}
