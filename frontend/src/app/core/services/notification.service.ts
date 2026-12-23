import { Injectable } from '@angular/core';
import { Subject } from 'rxjs';

export interface Notification {
  type: 'success' | 'error' | 'info';
  message: string;
}

@Injectable({ providedIn: 'root' })
export class NotificationService {
  private subject = new Subject<Notification>();
  notifications$ = this.subject.asObservable();

  success(message: string): void { this.subject.next({ type: 'success', message }); }
  error(message: string): void { this.subject.next({ type: 'error', message }); }
  info(message: string): void { this.subject.next({ type: 'info', message }); }
}
