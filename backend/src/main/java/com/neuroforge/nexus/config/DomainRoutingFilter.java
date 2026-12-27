package com.neuroforge.nexus.config;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
@Component
public class DomainRoutingFilter extends OncePerRequestFilter {
    @Value("${app.service.domain:all}") private String domain;
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
            throws ServletException,IOException {
        String path=req.getRequestURI();
        if (!domain.equals("all") && path.startsWith("/api/")) {
            String target=path.startsWith("/api/auth/")||path.startsWith("/api/users")?"user":
                path.startsWith("/api/projects")||path.startsWith("/api/teams")?"project":
                path.startsWith("/api/sprints")||path.startsWith("/api/tasks")?"sprint":
                path.startsWith("/api/cicd")?"cicd":
                path.startsWith("/api/ops")?"operations":
                path.startsWith("/api/dashboard")||path.startsWith("/api/admin/reports")?"reporting":"";
            if(!domain.equals(target)){res.sendError(404);return;}
        }
        chain.doFilter(req,res);
    }
}
