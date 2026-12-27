package com.neuroforge.nexus.controller;
import com.neuroforge.nexus.repository.*;
import com.neuroforge.nexus.entity.*;
import com.neuroforge.nexus.service.ReportingService;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@RestController
@RequestMapping("/api/admin/reports")
@PreAuthorize("hasRole('ADMIN')")
public class AdminReportController {
    private final ReportingService reports;
    private final ProjectRepository projects;
    private final UserProfileRepository users;
    private final TeamRepository teams;
    private final SprintRepository sprints;
    private final TaskRepository tasks;
    public AdminReportController(ReportingService reports,ProjectRepository projects,UserProfileRepository users,
            TeamRepository teams,SprintRepository sprints,TaskRepository tasks){
        this.reports=reports;this.projects=projects;this.users=users;this.teams=teams;this.sprints=sprints;this.tasks=tasks;
    }
    @GetMapping("/summary") @Transactional(readOnly=true)
    public Map<String,Object> summary(){
        var r=reports.report();
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("totalProjects",projects.count());m.put("activeProjects",projects.countByStatus(ProjectStatus.ACTIVE));
        m.put("totalUsers",users.count());m.put("activeUsers",users.findAll().stream().filter(UserProfile::isActive).count());
        m.put("totalTeams",teams.count());m.put("totalSprints",sprints.count());m.put("totalTasks",tasks.count());
        m.put("completedTasks",tasks.countByStatus(TaskStatus.DONE));m.put("totalBuilds",r.builds());
        m.put("successfulBuilds",r.successfulBuilds());m.put("failedBuilds",r.failedBuilds());
        long finished=r.successfulBuilds()+r.failedBuilds();
        m.put("successRate",finished==0?0:Math.round(1000.0*r.successfulBuilds()/finished)/10.0);
        m.put("uptime",r.availability().percent());m.put("mttr",r.mttrMinutes()==null?null:Math.round(r.mttrMinutes()*10)/10.0);
        m.put("operations",r);return m;
    }
}
