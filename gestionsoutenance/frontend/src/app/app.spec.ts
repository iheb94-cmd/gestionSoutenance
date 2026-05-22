import { provideZonelessChangeDetection } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { App } from './app';

describe('App', () => {
  beforeEach(async () => {
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [
        provideZonelessChangeDetection(),
        provideRouter([]),
        provideHttpClient(),
      ],
    }).compileComponents();
  });

  it('should create the app', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    expect(app).toBeTruthy();
  });

  it('should render the navigation bar', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('nav.navbar')).toBeTruthy();
  });

  it('should render the brand logo link', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    const logo = compiled.querySelector('.navbar__logo');
    expect(logo?.textContent?.trim()).toContain('Gestion Soutenances');
  });

  it('should render the hamburger button', () => {
    const fixture = TestBed.createComponent(App);
    fixture.detectChanges();
    const compiled = fixture.nativeElement as HTMLElement;
    expect(compiled.querySelector('.navbar__hamburger')).toBeTruthy();
  });

  it('should toggle menu open state when hamburger is clicked', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    fixture.detectChanges();

    expect(app.menuOpen()).toBeFalse();
    app.toggleMenu();
    expect(app.menuOpen()).toBeTrue();
    app.toggleMenu();
    expect(app.menuOpen()).toBeFalse();
  });

  it('should close menu when closeMenu is called', () => {
    const fixture = TestBed.createComponent(App);
    const app = fixture.componentInstance;
    app.menuOpen.set(true);
    app.closeMenu();
    expect(app.menuOpen()).toBeFalse();
  });
});
