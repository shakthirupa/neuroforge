package com.neuroforge.nexus.service;

import com.neuroforge.nexus.dto.LoginResponse;
import com.neuroforge.nexus.dto.RegisterRequest;
import com.neuroforge.nexus.dto.RoleInformationDto;
import com.neuroforge.nexus.dto.UserProfileDto;
import com.neuroforge.nexus.entity.Role;
import com.neuroforge.nexus.entity.RoleAuditLog;
import com.neuroforge.nexus.entity.UserProfile;
import com.neuroforge.nexus.exception.ConflictException;
import com.neuroforge.nexus.exception.ResourceNotFoundException;
import com.neuroforge.nexus.repository.RoleAuditLogRepository;
import com.neuroforge.nexus.repository.UserProfileRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class UserService {

    private final UserProfileRepository userRepo;
    private final PasswordEncoder passwordEncoder;
    private final RoleAuditLogRepository auditRepo;
    private final JwtService jwtService;
    private final KeycloakAdminService keycloakAdminService;

    // Roles allowed via public registration
    private static final List<Role> PUBLIC_ROLES = List.of(Role.DEVELOPER);

    public UserService(UserProfileRepository userRepo, PasswordEncoder passwordEncoder,
                       RoleAuditLogRepository auditRepo, JwtService jwtService,
                       KeycloakAdminService keycloakAdminService) {
        this.userRepo = userRepo;
        this.passwordEncoder = passwordEncoder;
        this.auditRepo = auditRepo;
        this.jwtService = jwtService;
        this.keycloakAdminService = keycloakAdminService;
    }

    public LoginResponse login(String email, String password) {
        UserProfile user = userRepo.findByEmail(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
        if (!user.isActive())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is deactivated");
        if (!passwordEncoder.matches(password, user.getPasswordHash()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        String token = jwtService.generate(user.getKeycloakUserId(), user.getEmail(), user.getRole().name());
        return new LoginResponse(token, UserProfileDto.from(user));
    }

    @Transactional
    public UserProfileDto register(RegisterRequest request) {
        if (userRepo.existsByEmail(request.email())) {
            UserProfile existing = userRepo.findByEmail(request.email()).get();
            Role existingRole = existing.getRole();
            Role requestedRole = Role.DEVELOPER;
            if (request.role() != null && !request.role().isBlank()) {
                try { requestedRole = Role.valueOf(request.role().toUpperCase()); } catch (Exception ignored) {}
            }
            if (existingRole == requestedRole) {
                throw new ConflictException("SAME_ROLE:" + existingRole.name());
            } else {
                throw new ConflictException("DIFF_ROLE:" + existingRole.name());
            }
        }
        Role role = Role.DEVELOPER;
        if (request.role() != null && !request.role().isBlank()) {
            try {
                Role requested = Role.valueOf(request.role().toUpperCase());
                if (!PUBLIC_ROLES.contains(requested)) {
                    throw new AccessDeniedException("Role not allowed for public registration: " + request.role());
                }
                role = requested;
            } catch (IllegalArgumentException e) {
                throw new IllegalArgumentException("Invalid role: " + request.role());
            }
        }
        String keycloakId = keycloakAdminService.createUser(
                request.email(), request.fullName(), request.password(), role.name());

        UserProfile profile = new UserProfile();
        profile.setKeycloakUserId(keycloakId);
        profile.setFullName(request.fullName());
        profile.setEmail(request.email());
        profile.setPasswordHash(passwordEncoder.encode(request.password()));
        profile.setRole(role);
        return UserProfileDto.from(userRepo.save(profile));
    }


    @Transactional
    public UserProfile getOrCreateProfile(String keycloakUserId, String email, String fullName, String role) {
        return userRepo.findByKeycloakUserId(keycloakUserId).map(profile -> {
            // Always sync name from Keycloak in case it was updated
            if (fullName != null && !fullName.isBlank() && !fullName.equals(profile.getFullName())) {
                profile.setFullName(fullName);
                return userRepo.save(profile);
            }
            return profile;
        }).orElseGet(() -> {
            UserProfile profile = new UserProfile();
            profile.setKeycloakUserId(keycloakUserId);
            profile.setEmail(email);
            profile.setFullName(fullName != null && !fullName.isBlank() ? fullName : email);
            try { profile.setRole(Role.valueOf(role)); } catch (Exception e) { profile.setRole(Role.DEVELOPER); }
            return userRepo.save(profile);
        });
    }

    public List<UserProfileDto> searchUsers(String search, Role role) {
        return userRepo.searchUsers(search, role).stream().map(UserProfileDto::from).toList();
    }

    public UserProfileDto getById(UUID id) {
        return UserProfileDto.from(findById(id));
    }

    @Transactional
    public UserProfileDto updateRole(UUID id, Role newRole, UserProfile actor, String reason) {
        UserProfile user = findById(id);
        Role previousRole = user.getRole();
        if (user.getKeycloakUserId() != null && !user.getKeycloakUserId().isBlank())
            keycloakAdminService.replaceApplicationRole(user.getKeycloakUserId(), newRole.name());
        user.setRole(newRole);
        UserProfile saved = userRepo.save(user);

        RoleAuditLog log = new RoleAuditLog();
        log.setActor(actor);
        log.setTargetUser(saved);
        log.setPreviousRole(previousRole);
        log.setNewRole(newRole);
        log.setReason(reason);
        auditRepo.save(log);

        return UserProfileDto.from(saved);
    }

    @Transactional
    public UserProfileDto updateStatus(UUID id, boolean active) {
        UserProfile user = findById(id);
        user.setActive(active);
        return UserProfileDto.from(userRepo.save(user));
    }

    public UserProfile findById(UUID id) {
        return userRepo.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + id));
    }

    public UserProfile findByKeycloakId(String keycloakId) {
        return userRepo.findByKeycloakUserId(keycloakId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found for id: " + keycloakId));
    }

    public RoleInformationDto getRoleInformation(UserProfile user) {
        Role role = user.getRole();
        RoleMetadata meta = RoleMetadata.of(role);
        return new RoleInformationDto(
                user.getId(), user.getFullName(), user.getEmail(),
                role.name(), meta.displayName(), meta.description(),
                meta.responsibilities(), meta.accessibleModules(),
                meta.permissions(), meta.restrictions(),
                meta.approvalRequirements(), meta.workflowDescription(),
                user.getCreatedAt()
        );
    }

    // ── Centralized role metadata ──────────────────────────────────────────────
    private record RoleMetadata(
            String displayName, String description,
            List<String> responsibilities, List<String> accessibleModules,
            List<String> permissions, List<String> restrictions,
            List<String> approvalRequirements, String workflowDescription
    ) {
        static RoleMetadata of(Role role) {
            return switch (role) {
                case ADMIN -> new RoleMetadata(
                        "System Administrator",
                        "Responsible for platform-wide administration, user management, and access governance.",
                        List.of("Manage all user accounts", "Assign and change user roles", "Oversee all projects and teams",
                                "Configure access policies", "Monitor platform activity", "Review audit logs"),
                        List.of("Admin Dashboard", "User Management", "Project Management",
                                "Team Management", "Sprint Management", "Task Management", "Audit Logs"),
                        List.of("VIEW_ALL_USERS", "MANAGE_USERS", "ASSIGN_ROLES", "VIEW_ALL_PROJECTS",
                                "MANAGE_ALL_PROJECTS", "VIEW_AUDIT_LOGS", "MANAGE_TEAMS", "MANAGE_SPRINTS", "MANAGE_TASKS"),
                        List.of("Sensitive operations are audited", "Cannot expose unrestricted public ADMIN registration"),
                        List.of("Critical system changes require confirmation"),
                        "Admin oversees the entire platform, managing users, roles, and all project resources."
                );
                case PROJECT_MANAGER -> new RoleMetadata(
                        "Project Manager",
                        "Responsible for planning, coordinating, assigning, and monitoring software projects.",
                        List.of("Create and manage authorized projects", "Organize project teams",
                                "Assign project members", "Create and manage sprints",
                                "Create and assign tasks", "Monitor project progress"),
                        List.of("Dashboard", "Project Management", "Team Management",
                                "Sprint Management", "Task Management", "Kanban Board"),
                        List.of("PROJECT_VIEW", "PROJECT_CREATE", "PROJECT_UPDATE", "TEAM_VIEW",
                                "TEAM_MANAGE", "SPRINT_VIEW", "SPRINT_CREATE", "SPRINT_MANAGE",
                                "TASK_VIEW", "TASK_CREATE", "TASK_ASSIGN", "TASK_UPDATE"),
                        List.of("Cannot create or promote ADMIN accounts",
                                "Cannot modify global security settings",
                                "Cannot access unauthorized projects",
                                "Cannot modify system-wide configuration"),
                        List.of("Project deletion requires Admin approval"),
                        "Project Manager creates projects → assigns Developers and Testers → creates Sprints → monitors progress."
                );
                case DEVELOPER -> new RoleMetadata(
                        "Developer",
                        "Responsible for developing software features and completing assigned implementation tasks.",
                        List.of("Work on assigned tasks", "Update implementation progress",
                                "Participate in sprints", "Add task comments",
                                "Collaborate with testers", "Submit development updates"),
                        List.of("Dashboard", "Assigned Projects", "My Tasks", "Sprint Board", "Kanban Board"),
                        List.of("PROJECT_VIEW", "TASK_VIEW", "TASK_UPDATE", "SPRINT_VIEW", "TASK_COMMENT"),
                        List.of("Cannot create or delete projects",
                                "Cannot manage user accounts or roles",
                                "Cannot assign tasks to others",
                                "Cannot access Admin-only modules",
                                "Cannot modify unauthorized project data"),
                        List.of("Task reassignment requires Project Manager approval",
                                "Sprint scope changes require Project Manager approval"),
                        "Project Manager assigns tasks → Developer implements → updates status → Tester validates."
                );
                case TESTER -> new RoleMetadata(
                        "Tester",
                        "Responsible for validating software functionality and maintaining product quality.",
                        List.of("Execute assigned test activities", "Validate developed features",
                                "Report defects via tasks", "Update testing progress",
                                "Track testing outcomes", "Collaborate with developers"),
                        List.of("Dashboard", "Assigned Projects", "Testing Tasks", "Kanban Board"),
                        List.of("PROJECT_VIEW", "TASK_VIEW", "TASK_UPDATE", "SPRINT_VIEW",
                                "TASK_COMMENT", "DEFECT_REPORT"),
                        List.of("Cannot create or delete projects",
                                "Cannot manage user roles",
                                "Cannot modify developer assignments",
                                "Cannot access Admin-only modules",
                                "Cannot access unauthorized project information"),
                        List.of("Defect escalation may require Project Manager review"),
                        "Developer completes task → Tester validates → reports defects → Developer fixes → Tester re-validates."
                );
                case DEVOPS_ENGINEER -> new RoleMetadata(
                        "DevOps Engineer",
                        "Responsible for build automation, deployment workflows, and operational monitoring.",
                        List.of("Monitor assigned project deployments", "Review operational logs",
                                "Track operational issues", "Support release management",
                                "View monitoring metrics"),
                        List.of("Dashboard", "Assigned Projects", "Task Management (Coming Soon: Build & Deploy Modules)"),
                        List.of("PROJECT_VIEW", "TASK_VIEW", "SPRINT_VIEW", "DEPLOYMENT_VIEW"),
                        List.of("Cannot manage user roles",
                                "Cannot modify project ownership",
                                "Cannot access Admin-only modules",
                                "Cannot deploy to protected environments without authorization",
                                "Cannot access unauthorized projects"),
                        List.of("Protected deployments require Admin or Project Manager authorization",
                                "Build & Deploy modules are planned for Milestone 3"),
                        "Project Manager plans release → DevOps Engineer manages deployment pipeline → monitors operational health."
                );
                case SCRUM_MASTER -> new RoleMetadata(
                        "Scrum Master",
                        "Facilitates agile ceremonies, removes team blockers, and coaches the team on Scrum practices.",
                        List.of("Facilitate sprint planning, reviews, and retrospectives", "Remove impediments blocking the team",
                                "Coach team on agile best practices", "Track sprint velocity and burndown",
                                "Shield team from external interruptions", "Coordinate with Project Manager on delivery"),
                        List.of("Dashboard", "Sprint Management", "Task Management", "Kanban Board", "Assigned Projects"),
                        List.of("PROJECT_VIEW", "SPRINT_VIEW", "SPRINT_MANAGE", "TASK_VIEW", "TASK_UPDATE", "TASK_COMMENT"),
                        List.of("Cannot create or delete projects",
                                "Cannot manage user roles or accounts",
                                "Cannot access Admin-only modules",
                                "Cannot access unauthorized projects"),
                        List.of("Sprint scope changes require Project Manager approval"),
                        "Scrum Master facilitates ceremonies → removes blockers → tracks velocity → reports to Project Manager."
                );
                case TECH_LEAD -> new RoleMetadata(
                        "Tech Lead",
                        "Senior developer responsible for technical direction, code quality, and architecture decisions.",
                        List.of("Define technical architecture and standards", "Review and approve code changes",
                                "Mentor developers on best practices", "Resolve complex technical blockers",
                                "Coordinate with Project Manager on technical feasibility", "Manage technical debt"),
                        List.of("Dashboard", "Assigned Projects", "Task Management", "Sprint Board", "Kanban Board"),
                        List.of("PROJECT_VIEW", "TASK_VIEW", "TASK_CREATE", "TASK_UPDATE", "TASK_ASSIGN",
                                "SPRINT_VIEW", "TASK_COMMENT", "CODE_REVIEW"),
                        List.of("Cannot manage user roles or accounts",
                                "Cannot delete projects",
                                "Cannot access Admin-only modules",
                                "Cannot access unauthorized projects"),
                        List.of("Architecture changes require Project Manager sign-off",
                                "Task reassignment outside team requires Project Manager approval"),
                        "Tech Lead defines architecture → assigns tasks to Developers → reviews code → ensures quality before Tester validation."
                );
                case BUSINESS_ANALYST -> new RoleMetadata(
                        "Business Analyst",
                        "Bridges business requirements and technical delivery by defining acceptance criteria and validating outcomes.",
                        List.of("Gather and document business requirements", "Define acceptance criteria for tasks",
                                "Validate delivered features against requirements", "Communicate with stakeholders",
                                "Assist in sprint planning with requirement clarity", "Produce functional specifications"),
                        List.of("Dashboard", "Assigned Projects", "Task Management", "Sprint Board"),
                        List.of("PROJECT_VIEW", "TASK_VIEW", "TASK_COMMENT", "SPRINT_VIEW"),
                        List.of("Cannot create or delete projects",
                                "Cannot manage user roles or accounts",
                                "Cannot modify task assignments",
                                "Cannot access Admin-only modules",
                                "Cannot access unauthorized projects"),
                        List.of("Requirement changes during active sprint require Project Manager approval"),
                        "Business Analyst defines requirements → Project Manager plans sprint → Developers implement → BA validates acceptance criteria."
                );
            };
        }
    }
}
