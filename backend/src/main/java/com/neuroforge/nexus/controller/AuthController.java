package com.neuroforge.nexus.controller;

import com.neuroforge.nexus.dto.RegisterRequest;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    public AuthController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserProfileDto register(@Valid @RequestBody RegisterRequest request) {
        return userService.register(request);
    }

    /**
     * Called by the frontend immediately after Keycloak login to ensure a local
     * UserProfile exists for the authenticated user.
     */
    @PostMapping("/sync")
    public UserProfileDto sync(@AuthenticationPrincipal Jwt jwt) {
        // Try sub first, fall back to sid (session id used by some Keycloak configs)
        String sub = jwt.getClaimAsString("sub");
        if (sub == null || sub.isBlank()) sub = jwt.getClaimAsString("sid");
        if (sub == null || sub.isBlank()) sub = jwt.getClaimAsString("jti");
        String email = jwt.getClaimAsString("email");
        String name = jwt.getClaimAsString("name");
        if (name == null || name.isBlank()) {
            String first = jwt.getClaimAsString("given_name");
            String last  = jwt.getClaimAsString("family_name");
            if (first != null && last != null) name = (first + " " + last).trim();
            else if (first != null)            name = first;
            else                               name = email;
        }
        var claims = jwt.getClaimAsStringList("roles");
        String role = "DEVELOPER";
        if (claims != null) {
            for (var candidate : com.neuroforge.nexus.entity.Role.values()) {
                if (claims.contains(candidate.name())) { role = candidate.name(); break; }
            }
        }
        return UserProfileDto.from(userService.getOrCreateProfile(sub, email, name, role));
    }
}
