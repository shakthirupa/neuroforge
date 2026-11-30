import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import { Task, TaskComment, TaskActivity, TaskRequest, TaskStatus, Priority } from '../models/models';

@Injectable({ providedIn: 'root' })
export class TaskService {
  private base = `${environment.apiUrl}/tasks`;
  constructor(private http: HttpClient) {}

  getAll(filters: {
    projectId?: string; sprintId?: string; assigneeId?: string;
    status?: TaskStatus; priority?: Priority; search?: string;
  } = {}): Observable<Task[]> {
    const params: any = {};
    Object.entries(filters).forEach(([k, v]) => { if (v) params[k] = v; });
    return this.http.get<Task[]>(this.base, { params });
  }

  getById(id: string): Observable<Task> {
    return this.http.get<Task>(`${this.base}/${id}`);
  }

  create(req: TaskRequest): Observable<Task> {
    return this.http.post<Task>(this.base, req);
  }

  update(id: string, req: TaskRequest): Observable<Task> {
    return this.http.put<Task>(`${this.base}/${id}`, req);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`${this.base}/${id}`);
  }

  updateStatus(id: string, status: TaskStatus): Observable<Task> {
    return this.http.patch<Task>(`${this.base}/${id}/status`, { status });
  }

  updateAssignee(id: string, assigneeId: string): Observable<Task> {
    return this.http.patch<Task>(`${this.base}/${id}/assignee`, { assigneeId });
  }

  getComments(id: string): Observable<TaskComment[]> {
    return this.http.get<TaskComment[]>(`${this.base}/${id}/comments`);
  }

  addComment(id: string, content: string): Observable<TaskComment> {
    return this.http.post<TaskComment>(`${this.base}/${id}/comments`, { content });
  }

  getActivity(id: string): Observable<TaskActivity[]> {
    return this.http.get<TaskActivity[]>(`${this.base}/${id}/activity`);
  }
}
