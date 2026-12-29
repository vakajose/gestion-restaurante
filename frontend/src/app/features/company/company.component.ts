import { Component, DestroyRef, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { CompanyService } from '../../core/services/company.service';
import { BranchContextService } from '../../core/services/branch-context.service';
import { AuthService } from '../../core/services/auth.service';
import { NavigationRegistryService } from '../../core/services/navigation-registry.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import { TenantDto, BranchDto } from '../../core/models/company.models';
import { ThemeService } from '../../core/services/theme.service';
import { TenantBindingService } from '../auth/tenant-binding.service';
import { TenantAccessCardComponent } from '../auth/tenant-access-card/tenant-access-card.component';
import { CompanyRecycleBinComponent } from './recycle-bin/company-recycle-bin.component';
import { UsersComponent } from '../users/users.component';
import { RolesComponent } from '../users/roles/roles.component';
import {
  LifecycleImpactModalComponent,
  ModuleContextChipsComponent,
  ModuleContextTab,
  SolarIconName,
} from '../../shared/components/ui';
import { LifecycleImpactDto } from '../../core/models/lifecycle.models';

export type CompanyTab = 'company' | 'branches' | 'users' | 'roles' | 'trash';

export interface CompanyTabDescriptor {
  tabKey: CompanyTab;
  label: string;
  icon: SolarIconName;
  testId: string;
}

const COMPANY_TAB_ORDER: CompanyTab[] = ['company', 'branches', 'users', 'roles', 'trash'];

const COMPANY_TAB_META: Record<CompanyTab, { defaultLabel: string; icon: SolarIconName }> = {
  company: { defaultLabel: 'Empresa', icon: 'buildings-2' },
  branches: { defaultLabel: 'Sucursales', icon: 'store' },
  users: { defaultLabel: 'Usuarios', icon: 'users-group' },
  roles: { defaultLabel: 'Roles y Privilegios', icon: 'shield-user' },
  trash: { defaultLabel: 'Papelera', icon: 'trash-bin' },
};

@Component({
  selector: 'app-company',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    TenantAccessCardComponent,
    CompanyRecycleBinComponent,
    UsersComponent,
    RolesComponent,
    LifecycleImpactModalComponent,
    ModuleContextChipsComponent,
  ],
  templateUrl: './company.component.html',
})
export class CompanyComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly companyService = inject(CompanyService);
  private readonly branchContextService = inject(BranchContextService);
  private readonly tenantBindingService = inject(TenantBindingService);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly destroyRef = inject(DestroyRef);
  readonly authService = inject(AuthService);
  private readonly navigationRegistry = inject(NavigationRegistryService, { optional: true });
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  readonly themeService = inject(ThemeService);

  readonly activeTab = signal<CompanyTab>('company');
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly message = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  readonly company = signal<TenantDto | null>(null);
  readonly branches = signal<BranchDto[]>([]);

  readonly isBranchLifecycleModalOpen = signal<boolean>(false);
  readonly isLoadingBranchImpact = signal<boolean>(false);
  readonly isSubmittingBranchLifecycle = signal<boolean>(false);
  readonly branchLifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingDisableBranch = signal<BranchDto | null>(null);
  readonly companyLogoUrl = computed(
    () => (this.company() as (TenantDto & { logoUrl?: string | null }) | null)?.logoUrl ?? null
  );

  readonly contextTabs = computed<ModuleContextTab[]>(() =>
    this.visibleTabs().map((t) => ({
      key: t.tabKey,
      label: t.label,
      icon: t.icon,
      testId: t.testId,
    }))
  );

  onContextTabChange(key: string): void {
    this.selectTab(key as CompanyTab);
  }

  readonly visibleTabs = computed<CompanyTabDescriptor[]>(() => {
    const user = this.authService.currentUser();
    const configuredTabs = this.navigationRegistry?.getModuleTabs('/company') ?? [];
    const configuredByKey = new Map(configuredTabs.map((t) => [t.tabKey as CompanyTab, t]));

    const orderedKeys: CompanyTab[] = [];
    for (const tab of configuredTabs) {
      const key = tab.tabKey as CompanyTab;
      if (key in COMPANY_TAB_META && !orderedKeys.includes(key)) {
        orderedKeys.push(key);
      }
    }
    for (const fallbackKey of COMPANY_TAB_ORDER) {
      if (!orderedKeys.includes(fallbackKey)) {
        orderedKeys.push(fallbackKey);
      }
    }

    return orderedKeys
      .filter((key) => this.isTabAllowed(key, user !== null))
      .map((key) => {
        const meta = COMPANY_TAB_META[key];
        const cfg = configuredByKey.get(key);
        const label =
          key === 'branches'
            ? `${cfg?.label || meta.defaultLabel} (${this.branches().length})`
            : cfg?.label || meta.defaultLabel;
        return {
          tabKey: key,
          label,
          icon: meta.icon,
          testId: `company-tab-${key}`,
        };
      });
  });

  // Modal sucursal
  readonly isBranchModalOpen = signal<boolean>(false);
  readonly editingBranch = signal<BranchDto | null>(null);

  readonly companyForm = this.fb.group({
    legalName: ['', [Validators.required, Validators.maxLength(150)]],
    nitOrTaxId: ['', [Validators.required, Validators.maxLength(50)]],
    slug: ['', [Validators.required, Validators.maxLength(60)]],
  });

  readonly branchForm = this.fb.group({
    name: ['', [Validators.required, Validators.maxLength(100)]],
    address: [''],
    phone: ['', [Validators.maxLength(30)]],
    timezone: ['America/La_Paz', [Validators.required]],
  });

  ngOnInit(): void {
    this.route.queryParamMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      const requested = (params.get('tab') || '').trim() as CompanyTab;
      const allowed = this.visibleTabs();
      if (requested && allowed.some((t) => t.tabKey === requested)) {
        this.activeTab.set(requested);
      } else if (allowed.length > 0 && !allowed.some((t) => t.tabKey === this.activeTab())) {
        this.activeTab.set(allowed[0].tabKey);
      }
    });

    if (!this.authService.currentUser() || this.authService.hasPermission('company:read')) {
      this.loadData();
    }
  }

  selectTab(tab: CompanyTab): void {
    this.activeTab.set(tab);
    void this.router.navigate([], {
      relativeTo: this.route,
      queryParams: { tab },
      queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  private isTabAllowed(tab: CompanyTab, hasAuthenticatedUser: boolean): boolean {
    if (!hasAuthenticatedUser) {
      return tab === 'company' || tab === 'branches';
    }
    switch (tab) {
      case 'company':
      case 'branches':
        return this.authService.hasPermission('company:read');
      case 'users':
        return this.authService.hasPermission('users:read');
      case 'roles':
        return (
          this.authService.hasPrivilege(['users:read', 'roles:manage']) ||
          this.authService.hasAnyRole(['ADMIN_TENANT', 'SUPERADMIN'])
        );
      case 'trash': {
        const effective = this.verticalProfileService?.effectiveProgramCodes?.() ?? [];
        if (effective.length > 0 && !effective.includes('COMPANY_RECYCLE_BIN')) {
          return false;
        }
        return (
          this.authService.hasPermission('company:recycle_bin') ||
          this.authService.hasAnyRole(['ADMIN_TENANT', 'SUPERADMIN'])
        );
      }
    }
  }

  loadData(): void {
    this.isLoading.set(true);
    this.companyService.getCompany().subscribe({
      next: (comp) => {
        this.company.set(comp);
        this.companyForm.patchValue({
          legalName: comp.legalName,
          nitOrTaxId: comp.nitOrTaxId,
          slug: comp.slug,
        });
        this.loadBranches();
      },
      error: () => {
        this.isLoading.set(false);
        this.message.set({ type: 'error', text: 'Error al cargar la información de la empresa.' });
      },
    });
  }

  loadBranches(): void {
    this.companyService.getBranches().subscribe({
      next: (list) => {
        this.branches.set(list);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
        this.message.set({ type: 'error', text: 'Error al cargar las sucursales.' });
      },
    });
  }

  saveCompany(): void {
    if (this.companyForm.invalid || this.isSaving()) {
      this.companyForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.message.set(null);

    const val = this.companyForm.getRawValue();
    const previousSlug = this.company()?.slug;
    this.companyService
      .updateCompany({
        legalName: val.legalName ?? '',
        nitOrTaxId: val.nitOrTaxId ?? '',
        slug: val.slug ?? '',
      })
      .subscribe({
        next: (updated) => {
          this.company.set(updated);
          const bound = this.tenantBindingService.getBoundTenant();
          if (bound && (bound.slug === previousSlug || bound.slug === updated.slug)) {
            this.tenantBindingService.saveBoundTenant({
              slug: updated.slug,
              commercialName: updated.legalName,
              logoUrl: (updated as TenantDto & { logoUrl?: string | null }).logoUrl ?? bound.logoUrl ?? null,
            });
          }
          this.isSaving.set(false);
          this.message.set({ type: 'success', text: 'Datos de la empresa actualizados exitosamente.' });
        },
        error: (err) => {
          this.isSaving.set(false);
          const detail = err.error?.detail || err.error?.title || 'No se pudo actualizar la empresa.';
          this.message.set({ type: 'error', text: detail });
        },
      });
  }

  openCreateBranchModal(): void {
    this.editingBranch.set(null);
    this.branchForm.reset({
      name: '',
      address: '',
      phone: '',
      timezone: 'America/La_Paz',
    });
    this.isBranchModalOpen.set(true);
  }

  openEditBranchModal(branch: BranchDto): void {
    this.editingBranch.set(branch);
    this.branchForm.patchValue({
      name: branch.name,
      address: branch.address ?? '',
      phone: branch.phone ?? '',
      timezone: branch.timezone,
    });
    this.isBranchModalOpen.set(true);
  }

  closeBranchModal(): void {
    this.isBranchModalOpen.set(false);
    this.editingBranch.set(null);
  }

  saveBranch(): void {
    if (this.branchForm.invalid || this.isSaving()) {
      this.branchForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.message.set(null);

    const val = this.branchForm.getRawValue();
    const editing = this.editingBranch();

    if (editing) {
      this.companyService
        .updateBranch(editing.id, {
          name: val.name ?? '',
          address: val.address ?? '',
          phone: val.phone ?? '',
          timezone: val.timezone ?? 'America/La_Paz',
          isActive: editing.isActive,
        })
        .subscribe({
          next: () => {
            this.isSaving.set(false);
            this.closeBranchModal();
            this.message.set({ type: 'success', text: 'Sucursal actualizada exitosamente.' });
            this.loadBranches();
            this.branchContextService.loadBranches().subscribe();
          },
          error: (err) => {
            this.isSaving.set(false);
            const detail = err.error?.detail || err.error?.title || 'Error al actualizar la sucursal.';
            this.message.set({ type: 'error', text: detail });
          },
        });
    } else {
      this.companyService
        .createBranch({
          name: val.name ?? '',
          address: val.address ?? '',
          phone: val.phone ?? '',
          timezone: val.timezone ?? 'America/La_Paz',
        })
        .subscribe({
          next: () => {
            this.isSaving.set(false);
            this.closeBranchModal();
            this.message.set({ type: 'success', text: 'Sucursal creada exitosamente.' });
            this.loadBranches();
            this.branchContextService.loadBranches().subscribe();
          },
          error: (err) => {
            this.isSaving.set(false);
            const detail = err.error?.detail || err.error?.title || 'Error al crear la sucursal.';
            this.message.set({ type: 'error', text: detail });
          },
        });
    }
  }

  toggleBranchStatus(branch: BranchDto): void {
    const nextStatus = !branch.isActive;
    if (nextStatus) {
      this.executeBranchStatusChange(branch, true);
      return;
    }
    this.pendingDisableBranch.set(branch);
    this.branchLifecycleImpact.set(null);
    this.isBranchLifecycleModalOpen.set(true);
    this.isLoadingBranchImpact.set(true);

    this.companyService.getBranchLifecycleImpact(branch.id).subscribe({
      next: (impact) => {
        this.branchLifecycleImpact.set(impact);
        this.isLoadingBranchImpact.set(false);
      },
      error: (err) => {
        this.isLoadingBranchImpact.set(false);
        this.isBranchLifecycleModalOpen.set(false);
        this.pendingDisableBranch.set(null);
        const detail = err.error?.detail || err.error?.message || 'Error al analizar dependencias de la sucursal.';
        this.message.set({ type: 'error', text: detail });
      },
    });
  }

  confirmBranchDisable(): void {
    const branch = this.pendingDisableBranch();
    if (!branch) return;
    this.isSubmittingBranchLifecycle.set(true);
    this.executeBranchStatusChange(branch, false, () => {
      this.isSubmittingBranchLifecycle.set(false);
      this.closeBranchLifecycleModal();
    });
  }

  closeBranchLifecycleModal(): void {
    this.isBranchLifecycleModalOpen.set(false);
    this.branchLifecycleImpact.set(null);
    this.pendingDisableBranch.set(null);
    this.isSubmittingBranchLifecycle.set(false);
  }

  private executeBranchStatusChange(branch: BranchDto, nextStatus: boolean, onSettled?: () => void): void {
    this.companyService.toggleBranchStatus(branch.id, nextStatus).subscribe({
      next: (updated) => {
        this.branches.update((list) =>
          list.map((b) => (b.id === updated.id ? updated : b))
        );
        this.branchContextService.loadBranches().subscribe();
        this.message.set({
          type: 'success',
          text: `Sucursal "${updated.name}" ahora está ${updated.isActive ? 'Activa' : 'Inactiva'}.`,
        });
        onSettled?.();
      },
      error: (err) => {
        onSettled?.();
        const detail = err.error?.detail || err.error?.message || 'Error al cambiar estado de la sucursal.';
        this.message.set({ type: 'error', text: detail });
      },
    });
  }

  clearMessage(): void {
    this.message.set(null);
  }
}
