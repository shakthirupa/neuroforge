import { Injectable, NgZone } from '@angular/core';
import { HttpInterceptor, HttpRequest, HttpHandler, HttpEvent, HttpErrorResponse } from '@angular/common/http';
import { Observable, throwError } from 'rxjs';
import { catchError } from 'rxjs/operators';
import { AuthService } from '../services/auth.service';
import { NotificationService } from '../services/notification.service';
import { environment } from '../../../environments/environment';

@Injectable()
export class AuthInterceptor implements HttpInterceptor {
  constructor(private auth: AuthService, private notify: NotificationService, private zone: NgZone) {}

  intercept(req: HttpRequest<any>, next: HttpHandler): Observable<HttpEvent<any>> {
    if (req.url.startsWith(environment.apiUrl) && this.auth.accessToken) {
      req = req.clone({
        setHeaders: { Authorization: `Bearer ${this.auth.accessToken}` }
      });
    }
    const isAuthEndpoint = req.url.includes('/auth/');
    return next.handle(req).pipe(
      catchError((err: HttpErrorResponse) => {
        this.zone.run(() => {
          if (!isAuthEndpoint) {
            if (err.status === 401) {
              this.notify.error('Session expired. Please log in again.');
              this.auth.logout();
            } else if (err.status === 403) {
              this.notify.error('You do not have permission to perform this action.');
            } else if (err.status >= 500) {
              this.notify.error('A server error occurred. Please try again.');
            }
          }
        });
        return throwError(() => err);
      })
    );
  }
}
