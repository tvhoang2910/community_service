package com.exam_bank.community_service.security;

import com.exam_bank.community_service.entity.Role;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class SecurityUtils {

    public Optional<String> getCurrentUserEmail() {
        return currentJwt().map(Jwt::getSubject).filter(subject -> !subject.isBlank());
    }

    public Optional<Role> getCurrentUserRole() {
        return currentJwt()
                .map(jwt -> jwt.getClaimAsString("role"))
                .filter(role -> role != null && !role.isBlank())
                .flatMap(this::parseRole);
    }

    public Optional<CurrentUser> getCurrentUser() {
        Optional<String> email = getCurrentUserEmail();
        Optional<Role> role = getCurrentUserRole();
        if (email.isEmpty() || role.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new CurrentUser(email.get(), role.get()));
    }

    private Optional<Role> parseRole(String role) {
        try {
            return Optional.of(Role.valueOf(role));
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private Optional<Jwt> currentJwt() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof Jwt jwt) {
            return Optional.of(jwt);
        }
        return Optional.empty();
    }
}
