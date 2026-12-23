import { Component, OnInit } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { NotificationService } from '../../../core/services/notification.service';
import { environment } from '../../../../environments/environment';

@Component({
  selector: 'app-settings',
  standalone: false,
  templateUrl: './settings.component.html',
  styleUrls: ['./settings.component.css']
})
export class SettingsComponent implements OnInit {
  settings: any = null;
  loading = true;
  saving = false;

  constructor(private http: HttpClient, private notify: NotificationService) {}

  ngOnInit(): void {
    this.http.get<any>(`${environment.apiUrl}/admin/settings`).subscribe({
      next: s => { this.settings = s; this.loading = false; },
      error: () => this.loading = false
    });
  }

  save(): void {
    this.saving = true;
    this.http.put(`${environment.apiUrl}/admin/settings`, this.settings).subscribe({
      next: () => { this.notify.success('Settings saved successfully.'); this.saving = false; },
      error: () => { this.notify.error('Failed to save settings.'); this.saving = false; }
    });
  }
}
