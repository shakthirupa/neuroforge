import { Injectable } from '@angular/core';

@Injectable({ providedIn: 'root' })
export class ThemeService {
  private readonly KEY = 'nf_theme';
  private _dark = true;

  constructor() {
    const saved = localStorage.getItem(this.KEY);
    this._dark = saved ? saved === 'dark' : true;
    this.apply();
  }

  get isDark(): boolean { return this._dark; }

  toggle(): void {
    this._dark = !this._dark;
    localStorage.setItem(this.KEY, this._dark ? 'dark' : 'light');
    this.apply();
  }

  private apply(): void {
    document.documentElement.setAttribute('data-theme', this._dark ? 'dark' : 'light');
  }
}
