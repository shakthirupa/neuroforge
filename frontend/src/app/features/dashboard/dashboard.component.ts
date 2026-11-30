import { Component, OnInit } from '@angular/core';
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
  summary: DashboardSummary | null = null;
  projectStatusData: ChartData[] = [];
  userDistributionData: ChartData[] = [];
  taskStatusData: ChartData[] = [];
  loading = true;
  isAdmin = false;

  get totalUserCount(): number {
    return this.userDistributionData.reduce((sum, d) => sum + d.count, 0);
  }

  get totalTaskCount(): number {
    return this.taskStatusData.reduce((sum, d) => sum + d.count, 0);
  }

  constructor(public auth: AuthService, private dashboardService: DashboardService) {}

  ngOnInit(): void {
    this.isAdmin = this.auth.hasRole('ADMIN');
    this.dashboardService.getSummary().subscribe({
      next: (data: DashboardSummary) => { this.summary = data; this.loading = false; },
      error: () => { this.loading = false; }
    });
    this.dashboardService.getProjectStatus().subscribe((res: DistributionResponse) => this.projectStatusData = res.data);
    this.dashboardService.getUserDistribution().subscribe((res: DistributionResponse) => this.userDistributionData = res.data);
    this.dashboardService.getTaskStatistics().subscribe((res: DistributionResponse) => this.taskStatusData = res.data);
  }
}
