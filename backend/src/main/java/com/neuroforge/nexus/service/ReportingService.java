package com.neuroforge.nexus.service;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.repository.*;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Duration;
import java.util.*;

@Service
public class ReportingService {
    private final AvailabilityMonitor availability;
    private final PipelineRunRepository runs;
    private final DeploymentRepository deployments;
    private final OpsAlertRepository alerts;
    private final MeterRegistry meters;
    public ReportingService(AvailabilityMonitor availability,PipelineRunRepository runs,DeploymentRepository deployments,
                            OpsAlertRepository alerts,MeterRegistry meters){
        this.availability=availability;this.runs=runs;this.deployments=deployments;this.alerts=alerts;this.meters=meters;
    }
    public record Report(long builds,long successfulBuilds,long failedBuilds,long openAlerts,
        Double mttrMinutes, double mttrGoalMinutes, AvailabilityMonitor.Availability availability,
        long requests,long serverErrors, Double meanResponseMs, List<DeploymentStatus> deployments) {}
    public record DeploymentStatus(UUID pipelineId,String pipelineName,DeploymentEnvironment environment,String version,PipelineStatus status) {}
    @Transactional(readOnly=true)
    public Report report(){
        var all=runs.findAll();
        long success=all.stream().filter(r->r.getStatus()==PipelineStatus.SUCCESS).count();
        long failed=all.stream().filter(r->r.getStatus()==PipelineStatus.FAILED).count();
        var incidents=alerts.findAll().stream().filter(a->a.getSeverity()==AlertSeverity.CRITICAL &&
            a.getResolvedAt()!=null && !a.getResolvedAt().isBefore(a.getCreatedAt())).toList();
        Double mttr=incidents.isEmpty()?null:incidents.stream().mapToLong(a->Duration.between(a.getCreatedAt(),a.getResolvedAt()).getSeconds()).average().orElse(0)/60;
        var timers=meters.find("http.server.requests").timers();
        long requests=timers.stream().mapToLong(t->t.count()).sum();
        long errors=timers.stream().filter(t->{String s=t.getId().getTag("status");return s!=null && s.startsWith("5");})
            .mapToLong(t->t.count()).sum();
        double ms=timers.stream().mapToDouble(t->t.totalTime(java.util.concurrent.TimeUnit.MILLISECONDS)).sum();
        Map<String,DeploymentStatus> latest=new LinkedHashMap<>();
        for(var d:deployments.findAllByOrderByCreatedAtDesc()){
            var p=d.getPipeline(); String key=p.getId()+":"+d.getEnvironment();
            latest.putIfAbsent(key,new DeploymentStatus(p.getId(),p.getName(),d.getEnvironment(),d.getVersion(),d.getStatus()));
        }
        return new Report(all.size(),success,failed,alerts.countByStatusNot(AlertStatus.RESOLVED),mttr,12,
            availability.lastDay(),requests,errors,requests==0?null:ms/requests,List.copyOf(latest.values()));
    }
}
