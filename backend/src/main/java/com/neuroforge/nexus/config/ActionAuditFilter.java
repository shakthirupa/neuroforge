package com.neuroforge.nexus.config;
import com.neuroforge.nexus.service.AuditService;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.security.access.AccessDeniedException;
import org.slf4j.*;
import java.io.IOException;
import java.util.Set;

public class ActionAuditFilter extends OncePerRequestFilter {
    private static final Logger log=LoggerFactory.getLogger(ActionAuditFilter.class);
    private final AuditService audit;
    public ActionAuditFilter(AuditService audit){this.audit=audit;}
    @Override protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain)
            throws ServletException,IOException {
        boolean track=req.getRequestURI().startsWith("/api/");
        try {
            chain.doFilter(req,res);
            if(track) record(req,res.getStatus()<400?"ALLOWED":"DENIED","HTTP "+res.getStatus());
        } catch(AccessDeniedException e){
            if(track) record(req,"DENIED","Access denied");
            throw e;
        }
    }
    private void record(HttpServletRequest req,String outcome,String detail){
        try { audit.record("HTTP_"+req.getMethod(),req.getRequestURI(),outcome,detail); }
        catch(RuntimeException e){log.error("Unable to persist action audit",e);}
    }
}
