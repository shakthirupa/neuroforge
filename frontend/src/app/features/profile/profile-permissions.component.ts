import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { AuthService } from '../../core/services/auth.service';
import { RoleMetadataService, RoleMeta } from '../../core/services/role-metadata.service';
import { NotificationService } from '../../core/services/notification.service';
import { RoleInformation, Role } from '../../core/models/models';
import { environment } from '../../../environments/environment';

@Component({
  selector: 'app-profile-permissions',
  standalone: false,
  templateUrl: './profile-permissions.component.html',
  styleUrls: ['./profile-permissions.component.css']
})
export class ProfilePermissionsComponent implements OnInit {
  roleInfo: RoleInformation | null = null;
  meta: RoleMeta | null = null;
  loading = true;

  constructor(
    public auth: AuthService,
    private http: HttpClient,
    private roleMeta: RoleMetadataService,
    private notify: NotificationService
  ) {}

  ngOnInit(): void {
    this.http.get<RoleInformation>(`${environment.apiUrl}/users/me/role-information`).subscribe({
      next: info => {
        this.roleInfo = info;
        this.meta = this.roleMeta.get(info.assignedRole as Role);
        this.loading = false;
      },
      error: () => {
        // Fallback to local role from token
        const role = this.auth.primaryRole;
        if (role) this.meta = this.roleMeta.get(role);
        this.loading = false;
        this.notify.error('Could not load role details from server.');
      }
    });
  }
}
