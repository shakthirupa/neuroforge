import { Component, OnInit, OnDestroy } from '@angular/core';
import { Subscription } from 'rxjs';
import { NotificationService, Notification } from '../../../core/services/notification.service';

@Component({
  selector: 'app-notification',
  standalone: false,
  templateUrl: './notification.component.html',
  styleUrls: ['./notification.component.css']
})
export class NotificationComponent implements OnInit, OnDestroy {
  notifications: Notification[] = [];
  private sub?: Subscription;

  constructor(private notifyService: NotificationService) {}

  ngOnInit(): void {
    this.sub = this.notifyService.notifications$.subscribe(n => {
      this.notifications.push(n);
      setTimeout(() => this.notifications.shift(), 4000);
    });
  }

  ngOnDestroy(): void { this.sub?.unsubscribe(); }
}
