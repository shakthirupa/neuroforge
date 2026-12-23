import { Component, OnInit } from '@angular/core';
import { Router } from '@angular/router';
import { RoleMetadataService, RoleMeta } from '../../core/services/role-metadata.service';
import { Role } from '../../core/models/models';

@Component({
  selector: 'app-role-information',
  standalone: false,
  templateUrl: './role-information.component.html',
  styleUrls: ['./role-information.component.css']
})
export class RoleInformationComponent implements OnInit {
  meta: RoleMeta | null = null;
  fullName = '';
  email = '';
  showDetails = false;

  constructor(private router: Router, private roleMeta: RoleMetadataService) {}

  ngOnInit(): void {
    const state = history.state as { role?: Role; fullName?: string; email?: string };
    if (!state?.role) {
      this.router.navigate(['/login']);
      return;
    }
    this.meta = this.roleMeta.get(state.role);
    this.fullName = state.fullName ?? '';
    this.email = state.email ?? '';
  }

  continueToLogin(): void {
    this.router.navigate(['/login']);
  }

  toggleDetails(): void {
    this.showDetails = !this.showDetails;
  }

  get workflowIndex(): number {
    if (!this.meta) return -1;
    return this.meta.workflowSteps.findIndex(s =>
      s.toLowerCase().includes(this.meta!.displayName.toLowerCase().split(' ')[0].toLowerCase())
    );
  }
}
