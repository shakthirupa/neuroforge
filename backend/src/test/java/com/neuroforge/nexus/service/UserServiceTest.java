package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.LoginResponse;
import com.neuroforge.nexus.dto.RegisterRequest;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.repository.RoleAuditLogRepository;
import com.neuroforge.nexus.repository.UserProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.lang.reflect.Field;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserProfileRepository userRepo;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtService jwtService;
    @Mock RoleAuditLogRepository auditRepo;
    @Mock KeycloakAdminService keycloakAdminService;
    @InjectMocks UserService userService;

    private UserProfile sampleUser;
    private UserProfile adminUser;

    @BeforeEach
    void setUp() throws Exception {
        sampleUser = new UserProfile();
        setId(sampleUser, UUID.randomUUID());
        sampleUser.setKeycloakUserId("kc-123");
        sampleUser.setFullName("John Doe");
        sampleUser.setEmail("john@example.com");
        sampleUser.setPasswordHash("$2a$10$hashed");
        sampleUser.setRole(Role.DEVELOPER);
        sampleUser.setActive(true);

        adminUser = new UserProfile();
        setId(adminUser, UUID.randomUUID());
        adminUser.setRole(Role.ADMIN);
        adminUser.setFullName("Admin");
        adminUser.setEmail("admin@neuroforge.com");
        adminUser.setKeycloakUserId("kc-admin");
    }

    private void setId(Object entity, UUID id) throws Exception {
        Field f = entity.getClass().getDeclaredField("id");
        f.setAccessible(true);
        f.set(entity, id);
    }

    @Test
    void register_success() {
        RegisterRequest req = new RegisterRequest("John Doe", "john@example.com", "Password1!", "DEVELOPER");
        when(userRepo.existsByEmail("john@example.com")).thenReturn(false);
        when(keycloakAdminService.createUser(any(), any(), any(), any())).thenReturn("kc-123");
        when(passwordEncoder.encode(any())).thenReturn("$2a$10$hashed");
        when(userRepo.save(any())).thenReturn(sampleUser);

        UserProfileDto result = userService.register(req);

        assertThat(result.email()).isEqualTo("john@example.com");
        assertThat(result.role()).isEqualTo(Role.DEVELOPER);
    }

    @Test
    void register_duplicateEmail_throwsConflict() {
        RegisterRequest req = new RegisterRequest("John Doe", "john@example.com", "Password1!", "DEVELOPER");
        when(userRepo.existsByEmail("john@example.com")).thenReturn(true);
        when(userRepo.findByEmail("john@example.com")).thenReturn(Optional.of(sampleUser));

        assertThatThrownBy(() -> userService.register(req))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void register_adminRole_throwsAccessDenied() {
        RegisterRequest req = new RegisterRequest("Hacker", "hack@example.com", "Password1!", "ADMIN");
        when(userRepo.existsByEmail(any())).thenReturn(false);

        assertThatThrownBy(() -> userService.register(req))
                .isInstanceOf(org.springframework.security.access.AccessDeniedException.class);
    }

    @Test
    void updateRole_changesRoleAndAudits() {
        when(userRepo.findById(sampleUser.getId())).thenReturn(Optional.of(sampleUser));
        when(userRepo.save(any())).thenReturn(sampleUser);
        when(auditRepo.save(any())).thenReturn(null);

        userService.updateRole(sampleUser.getId(), Role.PROJECT_MANAGER, adminUser, "Promotion");

        assertThat(sampleUser.getRole()).isEqualTo(Role.PROJECT_MANAGER);
        verify(userRepo).save(sampleUser);
        verify(auditRepo).save(any());
    }

    @Test
    void updateStatus_deactivatesUser() {
        when(userRepo.findById(sampleUser.getId())).thenReturn(Optional.of(sampleUser));
        when(userRepo.save(any())).thenReturn(sampleUser);

        userService.updateStatus(sampleUser.getId(), false);

        assertThat(sampleUser.isActive()).isFalse();
        verify(userRepo).save(sampleUser);
    }

    @Test
    void login_validCredentials_returnsToken() {
        when(userRepo.findByEmail("john@example.com")).thenReturn(Optional.of(sampleUser));
        when(passwordEncoder.matches("Password1!", "$2a$10$hashed")).thenReturn(true);
        when(jwtService.generate(any(), any(), any())).thenReturn("mock-token");

        LoginResponse res = userService.login("john@example.com", "Password1!");

        assertThat(res.token()).isEqualTo("mock-token");
    }
}
