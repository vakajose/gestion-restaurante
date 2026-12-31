import { NgClass } from '@angular/common';
import {
  Component,
  DestroyRef,
  HostListener,
  OnInit,
  computed,
  effect,
  inject,
  signal,
} from '@angular/core';
import {
  ActivatedRouteSnapshot,
  NavigationEnd,
  Router,
  RouterLink,
  RouterLinkActive,
  RouterOutlet,
} from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';
import { ThemeService, isValidThemeId } from './core/services/theme.service';
import { AuthService } from './core/services/auth.service';
import { BranchContextService } from './core/services/branch-context.service';
import { CompanyService } from './core/services/company.service';
import { ConfigurationService } from './core/services/configuration.service';
import { FinanceService } from './core/services/finance.service';
import { OnboardingTourService } from './core/services/onboarding-tour.service';
import { IdleTimerService } from './core/services/idle-timer.service';
import { PlatformBrandingService } from './core/services/platform-branding.service';
import { AppVersionService } from './core/services/app-version.service';
import { VerticalProfileService } from './core/services/vertical-profile.service';
import { RightSidebarService } from './core/services/right-sidebar.service';
import { TopbarContextService } from './core/services/topbar-context.service';
import { TenantBindingService } from './features/auth/tenant-binding.service';
import {
  AppLauncherItem,
  NavigationRegistryService,
} from './core/services/navigation-registry.service';
import { ProductTourComponent } from './core/components/product-tour/product-tour.component';
import { InactivityWarningModalComponent } from './core/components/inactivity-modal/inactivity-modal.component';
import {
  BadgeComponent,
  IconComponent,
  LiveAttendanceSidebarComponent,
  ModuleContextChipsComponent,
  ThemeCustomizerComponent,
  ToastPortalComponent,
} from './shared/components/ui';
import { BranchDto, PublicTenantMetadataDto, TenantDto } from './core/models/company.models';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [
    NgClass,
    RouterOutlet,
    RouterLink,
    RouterLinkActive,
    ProductTourComponent,
    LiveAttendanceSidebarComponent,
    InactivityWarningModalComponent,
    IconComponent,
    BadgeComponent,
    ModuleContextChipsComponent,
    ToastPortalComponent,
    ThemeCustomizerComponent,
  ],
  templateUrl: './app.component.html',
  styleUrl: './app.component.css',
})
export class AppComponent implements OnInit {
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly themeService = inject(ThemeService);
  readonly authService = inject(AuthService);
  readonly branchContextService = inject(BranchContextService);
  readonly tourService = inject(OnboardingTourService);
  readonly idleTimerService = inject(IdleTimerService);
  readonly platformBrandingService = inject(PlatformBrandingService);
  readonly appVersionService = inject(AppVersionService, { optional: true });
  readonly verticalProfileService = inject(VerticalProfileService);
  readonly navigationRegistry = inject(NavigationRegistryService);
  readonly rightSidebarService = inject(RightSidebarService);
  readonly topbarContext = inject(TopbarContextService);
  private readonly companyService = inject(CompanyService, { optional: true });
  private readonly configurationService = inject(ConfigurationService, { optional: true });
  private readonly tenantBindingService = inject(TenantBindingService, { optional: true });
  private readonly financeService = inject(FinanceService, { optional: true });

  readonly title = this.platformBrandingService.brandName;
  readonly appVersionLabel = computed(() => this.appVersionService?.label() ?? '');
  readonly brandInitial = computed<string>(() => {
    const name = this.title().trim();
    return name.length > 0 ? name.charAt(0).toUpperCase() : 'T';
  });
  readonly companyInfo = signal<PublicTenantMetadataDto | TenantDto | null>(null);
  readonly restaurantDisplayName = computed<string>(() => {
    const info = this.companyInfo();
    const displayName =
      info && 'commercialName' in info
        ? info.commercialName?.trim()
        : info?.legalName?.trim();
    if (displayName && displayName.length > 0) {
      return displayName;
    }
    const bound = this.tenantBindingService?.getBoundTenant()?.commercialName?.trim();
    if (bound && bound.length > 0) {
      return bound;
    }
    return this.title();
  });
  readonly restaurantInitial = computed<string>(() => {
    const name = this.restaurantDisplayName().trim();
    return name.length > 0 ? name.charAt(0).toUpperCase() : 'R';
  });

  readonly isBranchDropdownOpen = signal<boolean>(false);
  readonly isSidebarOpen = signal<boolean>(false);
  readonly currentUrl = signal<string>('');
  readonly isFullscreenShell = signal<boolean>(false);
  readonly shouldRenderErpShell = computed<boolean>(() => {
    if (!this.authService.isAuthenticated() || this.isFullscreenShell()) {
      return false;
    }
    return !this.isPublicShellUrl(this.currentUrl());
  });
  readonly activeRouteApp = computed<AppLauncherItem | null>(() =>
    this.navigationRegistry.resolveActiveAppForUrl(this.currentUrl())
  );
  readonly temporaryActiveApp = computed<AppLauncherItem | null>(() => {
    const active = this.activeRouteApp();
    if (!active || this.navigationRegistry.isPinned(active.id)) {
      return null;
    }
    return active;
  });
  readonly isAppsHubActive = computed<boolean>(() => {
    const clean = (this.currentUrl() || '').split('?')[0].split('#')[0];
    return clean === '/apps' || clean.startsWith('/apps/');
  });
  private lastLoadedVerticalTenantId: string | null = null;
  private lastLoadedCompanyTenantId: string | null = null;
  private lastLoadedShiftBranchKey: string | null = null;

  readonly isShiftRelevantRoute = computed<boolean>(() => {
    const clean = (this.currentUrl() || '').split('?')[0].split('#')[0];
    return (
      clean === '/pos' ||
      clean.startsWith('/pos/') ||
      clean === '/cash-control' ||
      clean.startsWith('/cash-control/')
    );
  });

  readonly hasOpenShift = computed<boolean>(() => !!this.financeService?.hasOpenShift?.());
  readonly isShiftClosing = computed<boolean>(() => !!this.financeService?.isShiftClosing?.());
  readonly canSeeShiftIndicator = computed<boolean>(() => {
    if (!this.isShiftRelevantRoute()) {
      return false;
    }
    const user = this.authService.currentUser();
    if (!user || !this.financeService) {
      return false;
    }
    if (
      user.role === 'ADMIN_TENANT' ||
      user.role === 'BRANCH_MANAGER' ||
      user.role === 'SUPERADMIN'
    ) {
      return true;
    }
    return (
      typeof this.authService.hasPrivilege === 'function' &&
      this.authService.hasPrivilege(['pos:access', 'finance:shifts'])
    );
  });

  readonly topbarLabelVisibilityClass = computed<string>(() => {
    switch (this.topbarContext.densityTier()) {
      case 'none':
        return 'hidden md:inline';
      case 'moderate':
        return 'hidden xl:inline';
      case 'dense':
        return 'hidden 2xl:inline';
      case 'ultra':
        return 'hidden';
    }
  });

  readonly topbarActionButtonClasses = computed<string>(() => {
    switch (this.topbarContext.densityTier()) {
      case 'none':
        return 'w-9 h-9 md:w-auto md:px-3 justify-center';
      case 'moderate':
        return 'w-9 h-9 xl:w-auto xl:px-3 justify-center';
      case 'dense':
        return 'w-9 h-9 2xl:w-auto 2xl:px-3 justify-center';
      case 'ultra':
        return 'w-9 h-9 justify-center';
    }
  });

  /**
   * Indica si en pantallas Desktop (>= 1024px) el sidebar está en modo Mini-Rail (76px solo íconos).
   */
  readonly isMiniRailActive = computed<boolean>(
    () =>
      this.themeService.isDesktopSidebarCollapsed() &&
      this.themeService.sidebarCollapseMode() === 'mini-rail'
  );

  /**
   * Indica si en pantallas Desktop (>= 1024px) el sidebar está oculto por completo (0px).
   */
  readonly isFullHideActive = computed<boolean>(
    () =>
      this.themeService.isDesktopSidebarCollapsed() &&
      this.themeService.sidebarCollapseMode() === 'full-hide'
  );

  readonly sidebarClasses = computed<string>(() => {
    const base =
      'fixed inset-y-0 left-0 z-50 lg:relative lg:z-40 w-[270px] flex flex-col flex-shrink-0 sidebar-surface border-r transition-all duration-300 ease-in-out lg:translate-x-0';
    const mobileState = this.isSidebarOpen() ? 'translate-x-0' : '-translate-x-full';
    const desktopState = this.isMiniRailActive()
      ? 'lg:w-[76px]'
      : this.isFullHideActive()
        ? 'lg:w-0 lg:border-r-0 lg:overflow-hidden'
        : 'lg:w-[270px]';
    return `${base} ${mobileState} ${desktopState}`;
  });

  constructor() {
    this.topbarContext.registerHost(this.destroyRef);
    this.currentUrl.set(this.router.url || '');
    this.isFullscreenShell.set(this.resolveFullscreenShell());
    this.router.events
      .pipe(
        filter((e): e is NavigationEnd => e instanceof NavigationEnd),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe((event) => {
        this.currentUrl.set(event.urlAfterRedirects || event.url);
        this.isFullscreenShell.set(this.resolveFullscreenShell());
        this.closeSidebar();
      });

    effect(() => {
      const user = this.authService.currentUser();
      if (user && user.tenantId && user.tenantId !== this.lastLoadedVerticalTenantId) {
        this.lastLoadedVerticalTenantId = user.tenantId;
        this.verticalProfileService.loadProfile().subscribe({ error: () => undefined });
      } else if (!user) {
        this.lastLoadedVerticalTenantId = null;
      }
      if (user && user.tenantId && user.tenantId !== this.lastLoadedCompanyTenantId) {
        this.lastLoadedCompanyTenantId = user.tenantId;
        this.companyService?.getCompanyContext?.()?.subscribe?.({
          next: (ctx) => this.companyInfo.set(ctx),
          error: () => undefined,
        });
        this.configurationService?.loadTenantDefaultTheme?.()?.subscribe?.({
          next: (themeId) => {
            if (isValidThemeId(themeId)) {
              this.themeService.applyCompanyDefaults({ activeThemeId: themeId }, false);
            }
          },
          error: () => undefined,
        });
      } else if (!user) {
        this.lastLoadedCompanyTenantId = null;
        this.companyInfo.set(null);
        this.companyService?.clearCompany?.();
      }

      const activeBranchId =
        this.branchContextService.activeBranchId() || user?.branchId || null;
      const shiftKey = user && activeBranchId ? `${user.tenantId}:${activeBranchId}` : null;
      if (shiftKey && shiftKey !== this.lastLoadedShiftBranchKey && this.canSeeShiftIndicator()) {
        this.lastLoadedShiftBranchKey = shiftKey;
        this.financeService?.loadCurrentShift?.(activeBranchId!)?.subscribe?.({ error: () => undefined });
      } else if (!user) {
        this.lastLoadedShiftBranchKey = null;
      }
    });
  }

  ngOnInit(): void {
    this.platformBrandingService.loadBranding().subscribe();
    if (this.authService.isAuthenticated()) {
      this.branchContextService.loadBranches().subscribe();
      this.idleTimerService.startWatching();
    }
  }

  isAppRouteActive(app: AppLauncherItem): boolean {
    return this.activeRouteApp()?.id === app.id;
  }

  pinTemporaryApp(appId: string, event: Event): void {
    event.preventDefault();
    event.stopPropagation();
    this.navigationRegistry.togglePin(appId);
  }

  private resolveFullscreenShell(): boolean {
    let route: ActivatedRouteSnapshot | null | undefined =
      this.router.routerState?.snapshot?.root;
    while (route) {
      if (route.data?.['fullscreenShell'] === true) {
        return true;
      }
      route = route.firstChild;
    }
    return this.isPublicShellUrl(this.router.url || '');
  }

  private isPublicShellUrl(url: string): boolean {
    const clean = (url || '').split('?')[0].split('#')[0];
    return (
      clean === '/auth' ||
      clean.startsWith('/auth/') ||
      clean === '/login' ||
      clean === '/onboarding' ||
      clean.startsWith('/t/')
    );
  }

  toggleSidebar(): void {
    this.isSidebarOpen.update((open) => !open);
    this.themeService.toggleDesktopSidebar();
  }

  closeSidebar(): void {
    this.isSidebarOpen.set(false);
  }

  openSidebar(): void {
    this.isSidebarOpen.set(true);
  }

  @HostListener('window:keydown.escape')
  handleEscape(): void {
    if (this.isSidebarOpen()) {
      this.closeSidebar();
    }
    if (this.isBranchDropdownOpen()) {
      this.closeBranchDropdown();
    }
  }

  toggleBranchDropdown(): void {
    this.isBranchDropdownOpen.update((open) => !open);
  }

  closeBranchDropdown(): void {
    this.isBranchDropdownOpen.set(false);
  }

  selectBranch(branch: BranchDto): void {
    this.branchContextService.setActiveBranch(branch);
    this.isBranchDropdownOpen.set(false);
  }

  toggleTheme(): void {
    this.themeService.toggleTheme();
  }

  readonly canViewLiveAttendance = computed<boolean>(() => {
    const user = this.authService.currentUser();
    if (!user) {
      return false;
    }
    const hasAccessModule =
      this.verticalProfileService.hasProgram('ACCESS_RECEPTION') ||
      this.verticalProfileService.hasProgram('ACCESS_KIOSK');
    if (!hasAccessModule) {
      return false;
    }
    if (user.role === 'ADMIN_TENANT' || user.role === 'SUPERADMIN') {
      return true;
    }
    return this.authService.hasPrivilege(['access:live_feed', 'access:checkin']);
  });

  toggleLiveAttendance(): void {
    this.rightSidebarService.toggle('live-attendance');
    this.closeSidebar();
  }

  restartTour(): void {
    this.tourService.resetAndRestartTour();
    this.closeSidebar();
  }

  logout(): void {
    this.idleTimerService.stopWatching();
    this.branchContextService.clear();
    this.verticalProfileService.clear();
    this.authService.logout();
    this.closeSidebar();
  }

  getUserInitials(fullName?: string | null, username?: string): string {
    if (fullName && fullName.trim().length > 0) {
      const parts = fullName.trim().split(/\s+/).filter(Boolean);
      if (parts.length >= 2) {
        return (parts[0][0] + parts[1][0]).toUpperCase();
      }
      return parts[0].slice(0, 2).toUpperCase();
    }
    if (username && username.trim().length > 0) {
      return username.trim().slice(0, 2).toUpperCase();
    }
    return 'U';
  }
}
