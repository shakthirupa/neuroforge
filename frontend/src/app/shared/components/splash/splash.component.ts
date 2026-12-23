
import {
  Component,
  OnInit,
  OnDestroy,
  ChangeDetectorRef,
  NgZone
} from '@angular/core';

import { Router } from '@angular/router';
import { AuthService } from '../../../core/services/auth.service';

@Component({
  selector: 'app-splash',
  standalone: false,
  templateUrl: './splash.component.html',
  styleUrls: ['./splash.component.css']
})
export class SplashComponent implements OnInit, OnDestroy {

  showSplash = true;
  showLanding = false;

  private splashTimer?: ReturnType<typeof setTimeout>;

  constructor(
    private auth: AuthService,
    private router: Router,
    private ngZone: NgZone,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit(): void {

    console.log('Splash initialized');

    if (this.auth.isLoggedIn) {
      this.router.navigate(['/dashboard']);
      return;
    }

    this.showSplash = true;
    this.showLanding = false;

    this.splashTimer = setTimeout(() => {

      this.ngZone.run(() => {

        this.showSplash = false;
        this.showLanding = true;

        // Force Angular to update the HTML
        this.cdr.detectChanges();

        console.log('Splash:', this.showSplash);
        console.log('Landing:', this.showLanding);

      });

    }, 1500);
  }

  goTo(path: string): void {
    this.router.navigate([path]);
  }

  ngOnDestroy(): void {
    if (this.splashTimer) {
      clearTimeout(this.splashTimer);
    }
  }
}
