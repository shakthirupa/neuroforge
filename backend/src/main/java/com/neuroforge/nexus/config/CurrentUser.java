package com.neuroforge.nexus.config;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Resolves the caller's identity for audit entries, events and alerts. */
public final class CurrentUser {

    private CurrentUser() {}

    public static boolean isAuthenticated() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.isAuthenticated() && !(a instanceof AnonymousAuthenticationToken);
    }

    public static String email() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || a instanceof AnonymousAuthenticationToken) return "system";
        Object principal = a.getPrincipal();
        if (principal instanceof Jwt jwt) {
            String email = jwt.getClaimAsString("email");
            if (email != null && !email.isBlank()) return email;
            String preferred = jwt.getClaimAsString("preferred_username");
            if (preferred != null && !preferred.isBlank()) return preferred;
            return jwt.getSubject() != null ? jwt.getSubject() : "unknown";
        }
        return a.getName() != null ? a.getName() : "unknown";
    }

    public static String role() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        if (a == null || a instanceof AnonymousAuthenticationToken) return "SYSTEM";
        for (GrantedAuthority ga : a.getAuthorities()) {
            String name = ga.getAuthority();
            if (name != null && name.startsWith("ROLE_")) return name.substring(5);
        }
        return "UNKNOWN";
    }
}
