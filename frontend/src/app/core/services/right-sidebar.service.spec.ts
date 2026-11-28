import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { RightSidebarService } from './right-sidebar.service';
import { OnboardingTourService } from './onboarding-tour.service';

describe('RightSidebarService & OnboardingTour mutual exclusion', () => {
  let rightSidebar: RightSidebarService;
  let tourService: OnboardingTourService;

  beforeEach(() => {
    localStorage.clear();
    TestBed.configureTestingModule({
      providers: [
        provideRouter([]),
        provideHttpClient(),
        provideHttpClientTesting(),
      ],
    });
    rightSidebar = TestBed.inject(RightSidebarService);
    tourService = TestBed.inject(OnboardingTourService);
  });

  afterEach(() => {
    localStorage.clear();
  });

  it('starts closed and toggles between tour and live-attendance mutually exclusively', () => {
    expect(rightSidebar.activeSidebar()).toBe('none');
    expect(rightSidebar.isAnyOpen()).toBe(false);

    rightSidebar.open('tour');
    expect(rightSidebar.isTourOpen()).toBe(true);
    expect(rightSidebar.isLiveAttendanceOpen()).toBe(false);

    rightSidebar.open('live-attendance');
    expect(rightSidebar.isTourOpen()).toBe(false);
    expect(rightSidebar.isLiveAttendanceOpen()).toBe(true);

    // Cerrar 'tour' no debe cerrar 'live-attendance' si no está activo
    rightSidebar.close('tour');
    expect(rightSidebar.activeSidebar()).toBe('live-attendance');

    rightSidebar.toggle('live-attendance');
    expect(rightSidebar.activeSidebar()).toBe('none');
  });

  it('automatically deactivates OnboardingTourService when live-attendance opens', () => {
    tourService.startTour();
    TestBed.flushEffects();
    expect(tourService.isTourActive()).toBe(true);
    expect(rightSidebar.activeSidebar()).toBe('tour');

    rightSidebar.open('live-attendance');
    TestBed.flushEffects();
    expect(tourService.isTourActive()).toBe(false);
    expect(rightSidebar.isLiveAttendanceOpen()).toBe(true);
  });

  it('closes tour sidebar in RightSidebarService when skipping or completing tour', () => {
    tourService.startTour();
    expect(rightSidebar.isTourOpen()).toBe(true);

    tourService.skipTour();
    expect(tourService.isTourActive()).toBe(false);
    expect(rightSidebar.activeSidebar()).toBe('none');

    tourService.resetAndRestartTour();
    expect(rightSidebar.isTourOpen()).toBe(true);

    tourService.completeTour();
    expect(tourService.isTourActive()).toBe(false);
    expect(rightSidebar.activeSidebar()).toBe('none');
  });
});
