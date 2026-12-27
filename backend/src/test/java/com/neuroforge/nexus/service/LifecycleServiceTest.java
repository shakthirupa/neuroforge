package com.neuroforge.nexus.service;
import com.neuroforge.nexus.dto.LifecycleDto.*;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class LifecycleServiceTest {
    ProjectRepository projects=mock(ProjectRepository.class);
    ProjectMemberRepository members=mock(ProjectMemberRepository.class);
    UserProfileRepository users=mock(UserProfileRepository.class);
    RequirementRepository requirements=mock(RequirementRepository.class);
    TestCaseRepository tests=mock(TestCaseRepository.class);
    TestExecutionRepository executions=mock(TestExecutionRepository.class);
    LifecycleService service=new LifecycleService(projects,members,users,requirements,tests,executions,
        mock(AuditService.class),mock(EventService.class));
    UUID project=UUID.randomUUID();
    void login(String role){
        var jwt=Jwt.withTokenValue("test").header("alg","none").subject("user-1").build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt,List.of(new SimpleGrantedAuthority("ROLE_"+role))));
    }
    @AfterEach void clear(){SecurityContextHolder.clearContext();}
    @Test void memberRequired(){
        login("DEVELOPER");var p=new Project();var u=new UserProfile();
        when(projects.findById(project)).thenReturn(Optional.of(p));
        when(users.findByKeycloakUserId("user-1")).thenReturn(Optional.of(u));
        assertThrows(org.springframework.security.access.AccessDeniedException.class,()->service.requirements(project));
    }
    @Test void rejectsUnknownRequirementStatus(){
        login("ADMIN");when(projects.findById(project)).thenReturn(Optional.of(new Project()));
        assertThrows(IllegalArgumentException.class,()->service.saveRequirement(project,null,
            new RequirementRequest("Login","",Priority.HIGH,"INVALID")));
        verifyNoInteractions(requirements);
    }
    @Test void rejectsInvalidExecution(){
        login("ADMIN");var p=mock(Project.class);when(p.getId()).thenReturn(project);
        when(projects.findById(project)).thenReturn(Optional.of(p));
        var t=new TestCase();t.setProject(p);UUID id=UUID.randomUUID();
        when(tests.findById(id)).thenReturn(Optional.of(t));
        assertThrows(IllegalArgumentException.class,()->service.execute(project,id,new ExecutionRequest("UNKNOWN","")));
        verifyNoInteractions(executions);
    }
}
