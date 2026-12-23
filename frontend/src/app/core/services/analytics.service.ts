import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { VelocityChart } from '../models/models';

@Injectable({ providedIn: 'root' })
export class AnalyticsService {
  constructor(private http: HttpClient) {}

  getVelocity(projectId: string): Observable<VelocityChart> {
    return this.http.get<VelocityChart>(`${environment.apiUrl}/projects/${projectId}/velocity`);
  }
}
