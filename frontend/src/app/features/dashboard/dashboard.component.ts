import { Component, OnInit, ChangeDetectorRef } from '@angular/core';
import { DashboardService } from '../../core/services/dashboard.service';
import { AuthService } from '../../core/services/auth.service';
import { DashboardSummary, ChartData, DistributionResponse } from '../../core/models/models';

@Component({
  selector: 'app-dashboard',
  standalone: false,
  templateUrl: './dashboard.component.html',
  styleUrls: ['./dashboard.component.css']
})
export class DashboardComponent implements OnInit {
  operations: any = null;
  summary: DashboardSummary | null = null;
  projectStatusData: ChartData[] = [];
  userDistributionData: ChartData[] = [];
  taskStatusData: ChartData[] = [];
  loading = true;
  isAdmin = false;
  barsVisible = false;

  // animated display values
  displayValues: Record<string, number> = {};

  get totalUserCount(): number {
    return this.userDistributionData.reduce((sum, d) => sum + d.count, 0);
  }

  get totalTaskCount(): number {
    return this.taskStatusData.reduce((sum, d) => sum + d.count, 0);
  }

  constructor(public auth: AuthService, private dashboardService: DashboardService, private cdr: ChangeDetectorRef) {}

  ngOnInit(): void {
    this.dashboardService.getOperations().subscribe({next:r=>this.operations=r,error:()=>{}});
    this.isAdmin = this.auth.hasRole('ADMIN');
    this.dashboardService.getSummary().subscribe({
      next: (data: DashboardSummary) => {
        this.summary = data;
        this.loading = false;
        this.animateCounters(data);
        setTimeout(() => { this.barsVisible = true; this.cdr.markForCheck(); }, 100);
      },
      error: () => { this.loading = false; }
    });
    this.dashboardService.getProjectStatus().subscribe((res: DistributionResponse) => this.projectStatusData = res.data);
    this.dashboardService.getUserDistribution().subscribe((res: DistributionResponse) => this.userDistributionData = res.data);
    this.dashboardService.getTaskStatistics().subscribe((res: DistributionResponse) => this.taskStatusData = res.data);
  }

  private animateCounters(data: DashboardSummary): void {
    const fields: (keyof DashboardSummary)[] = [
      'totalUsers','totalProjects','activeProjects','completedProjects',
      'totalTeams','totalTasks','tasksDone','tasksInProgress','tasksBlocked'
    ];
    const duration = 900;
    const steps = 40;
    const interval = duration / steps;
    fields.forEach(key => {
      const target = (data[key] as number) ?? 0;
      let current = 0;
      this.displayValues[key] = 0;
      const step = target / steps;
      const timer = setInterval(() => {
        current = Math.min(current + step, target);
        this.displayValues[key] = Math.round(current);
        this.cdr.markForCheck();
        if (current >= target) clearInterval(timer);
      }, interval);
    });
  }
}
