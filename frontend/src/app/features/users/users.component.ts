import { Component, OnInit, inject, input, signal, computed } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { UserService } from '../../core/services/user.service';
import { CompanyService } from '../../core/services/company.service';
import { UserSummaryDto, CreateUserRequest, UpdateUserRequest } from '../../core/models/user.models';
import { BranchDto } from '../../core/models/company.models';
import { AuthService } from '../../core/services/auth.service';
import { VerticalProfileService } from '../../core/services/vertical-profile.service';
import {
  LifecycleAction,
  LifecycleExecutionRequest,
  LifecycleImpactDto,
} from '../../core/models/lifecycle.models';
import {
  BadgeComponent,
  ButtonComponent,
  DrawerComponent,
  LifecycleImpactModalComponent,
  PageWrapperComponent,
} from '../../shared/components/ui';

@Component({
  selector: 'app-users',
  standalone: true,
  imports: [
    CommonModule,
    ReactiveFormsModule,
    RouterLink,
    BadgeComponent,
    ButtonComponent,
    DrawerComponent,
    LifecycleImpactModalComponent,
    PageWrapperComponent,
  ],
  templateUrl: './users.component.html',
})
export class UsersComponent implements OnInit {
  private readonly fb = inject(FormBuilder);
  private readonly userService = inject(UserService);
  private readonly companyService = inject(CompanyService);
  readonly authService = inject(AuthService);
  private readonly verticalProfileService = inject(VerticalProfileService, { optional: true });
  readonly embedded = input<boolean>(false);

  readonly users = signal<UserSummaryDto[]>([]);
  readonly branches = signal<BranchDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly isSaving = signal<boolean>(false);
  readonly message = signal<{ type: 'success' | 'error'; text: string } | null>(null);

  readonly searchTerm = signal<string>('');
  readonly isModalOpen = signal<boolean>(false);
  readonly editingUser = signal<UserSummaryDto | null>(null);

  readonly isLifecycleModalOpen = signal<boolean>(false);
  readonly isLoadingLifecycleImpact = signal<boolean>(false);
  readonly isSubmittingLifecycle = signal<boolean>(false);
  readonly lifecycleImpact = signal<LifecycleImpactDto | null>(null);
  readonly pendingLifecycleUser = signal<UserSummaryDto | null>(null);
  readonly pendingLifecycleAction = signal<LifecycleAction>('DELETE');

  readonly availableRoles = computed(() => {
    const base = [
      { code: 'ADMIN_TENANT', label: 'Administrador de Empresa' },
      { code: 'BRANCH_MANAGER', label: 'Gerente de Sucursal' },
      { code: 'CASHIER', label: 'Cajero / Punto de Venta' },
    ];
    const isRestaurant = this.verticalProfileService?.profile()?.code === 'RESTAURANT';
    const hasKds = this.verticalProfileService?.hasProgram('POS_KDS') ?? false;
    if (isRestaurant || hasKds) {
      base.push({ code: 'KITCHEN', label: 'Personal de Cocina (KDS)' });
    }
    return base;
  });

  readonly userForm = this.fb.group({
    username: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(50)]],
    fullName: ['', [Validators.maxLength(100)]],
    phoneNumber: ['', [Validators.maxLength(30)]],
    email: ['', [Validators.email]],
    role: ['CASHIER', [Validators.required]],
    branchId: [''],
    password: [''],
    mustChangePassword: [true],
  });

  readonly filteredUsers = computed(() => {
    const term = this.searchTerm().toLowerCase().trim();
    const list = this.users();
    if (!term) {
      return list;
    }
    return list.filter(
      (u) =>
        u.username.toLowerCase().includes(term) ||
        (u.fullName && u.fullName.toLowerCase().includes(term)) ||
        (u.phoneNumber && u.phoneNumber.toLowerCase().includes(term)) ||
        (u.email && u.email.toLowerCase().includes(term)) ||
        u.role.toLowerCase().includes(term)
    );
  });

  ngOnInit(): void {
    this.loadData();
  }

  loadData(): void {
    this.isLoading.set(true);
    this.userService.getUsers().subscribe({
      next: (list) => {
        this.users.set(list);
        this.loadBranches();
      },
      error: () => {
        this.isLoading.set(false);
        this.message.set({ type: 'error', text: 'Error al cargar los usuarios del restaurante.' });
      },
    });
  }

  loadBranches(): void {
    this.companyService.getBranches().subscribe({
      next: (branchesList) => {
        this.branches.set(branchesList);
        this.isLoading.set(false);
      },
      error: () => {
        this.isLoading.set(false);
      },
    });
  }

  openCreateModal(): void {
    this.editingUser.set(null);
    this.message.set(null);
    const defaultBranchId = this.branches().length > 0 ? this.branches()[0].id : '';
    this.userForm.reset({
      username: '',
      fullName: '',
      phoneNumber: '',
      email: '',
      role: 'CASHIER',
      branchId: defaultBranchId,
      password: '',
      mustChangePassword: true,
    });
    this.userForm.controls.password.setValidators([Validators.required, Validators.minLength(6)]);
    this.userForm.controls.password.updateValueAndValidity();
    this.isModalOpen.set(true);
  }

  openEditModal(user: UserSummaryDto): void {
    this.editingUser.set(user);
    this.message.set(null);
    this.userForm.reset({
      username: user.username,
      fullName: user.fullName ?? '',
      phoneNumber: user.phoneNumber ?? '',
      email: user.email ?? '',
      role: user.role,
      branchId: user.branchId ?? '',
      password: '',
      mustChangePassword: Boolean(user.mustChangePassword),
    });
    this.userForm.controls.password.clearValidators();
    this.userForm.controls.password.updateValueAndValidity();
    this.isModalOpen.set(true);
  }

  onEditPasswordInput(): void {
    if (this.editingUser() && (this.userForm.controls.password.value ?? '').trim().length >= 6) {
      if (!this.userForm.controls.mustChangePassword.dirty) {
        this.userForm.controls.mustChangePassword.setValue(true);
      }
    }
  }

  closeModal(): void {
    this.isModalOpen.set(false);
    this.editingUser.set(null);
  }

  saveUser(): void {
    if (this.userForm.invalid || this.isSaving()) {
      this.userForm.markAllAsTouched();
      return;
    }

    this.isSaving.set(true);
    this.message.set(null);

    const formVal = this.userForm.getRawValue();
    const branchIdVal = formVal.branchId && formVal.branchId.trim().length > 0 ? formVal.branchId : null;
    const emailVal = formVal.email && formVal.email.trim().length > 0 ? formVal.email.trim() : undefined;
    const fullNameVal = formVal.fullName && formVal.fullName.trim().length > 0 ? formVal.fullName.trim() : undefined;
    const phoneNumberVal = formVal.phoneNumber && formVal.phoneNumber.trim().length > 0 ? formVal.phoneNumber.trim() : undefined;

    const editing = this.editingUser();
    if (editing) {
      const updateReq: UpdateUserRequest = {
        username: formVal.username ?? '',
        fullName: fullNameVal,
        phoneNumber: phoneNumberVal,
        email: emailVal,
        role: formVal.role ?? 'CASHIER',
        branchId: branchIdVal,
        newPassword: formVal.password && formVal.password.trim().length >= 6 ? formVal.password.trim() : undefined,
        mustChangePassword: Boolean(formVal.mustChangePassword),
      };

      this.userService.updateUser(editing.id, updateReq).subscribe({
        next: (updated) => {
          this.users.update((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
          this.isSaving.set(false);
          this.closeModal();
          this.message.set({ type: 'success', text: `Colaborador '${updated.fullName || updated.username}' actualizado exitosamente.` });
        },
        error: (err) => {
          this.isSaving.set(false);
          const detail = err.error?.detail || err.error?.message || 'Error al actualizar el colaborador.';
          this.message.set({ type: 'error', text: detail });
        },
      });
    } else {
      const createReq: CreateUserRequest = {
        username: formVal.username ?? '',
        fullName: fullNameVal,
        phoneNumber: phoneNumberVal,
        email: emailVal,
        password: formVal.password ?? '',
        role: formVal.role ?? 'CASHIER',
        branchId: branchIdVal,
        mustChangePassword: Boolean(formVal.mustChangePassword),
      };

      this.userService.createUser(createReq).subscribe({
        next: (created) => {
          this.users.update((prev) => [...prev, created]);
          this.isSaving.set(false);
          this.closeModal();
          this.message.set({ type: 'success', text: `Colaborador '${created.fullName || created.username}' creado exitosamente.` });
        },
        error: (err) => {
          this.isSaving.set(false);
          const detail = err.error?.detail || err.error?.message || 'Error al crear el colaborador.';
          this.message.set({ type: 'error', text: detail });
        },
      });
    }
  }

  toggleStatus(user: UserSummaryDto): void {
    const nextStatus = !user.isActive;
    if (nextStatus) {
      this.userService.toggleUserStatus(user.id, true).subscribe({
        next: (updated) => {
          this.users.update((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
          this.message.set({
            type: 'success',
            text: `Colaborador '${user.username}' activado correctamente.`,
          });
        },
        error: (err) => {
          const detail = err.error?.detail || err.error?.message || 'No se pudo activar el colaborador.';
          this.message.set({ type: 'error', text: detail });
        },
      });
      return;
    }

    this.openUserLifecycleModal(user, 'DISABLE');
  }

  openArchiveModal(user: UserSummaryDto): void {
    this.openUserLifecycleModal(user, 'DELETE');
  }

  private openUserLifecycleModal(user: UserSummaryDto, action: LifecycleAction): void {
    this.pendingLifecycleUser.set(user);
    this.pendingLifecycleAction.set(action);
    this.lifecycleImpact.set(null);
    this.isLifecycleModalOpen.set(true);
    this.isLoadingLifecycleImpact.set(true);

    this.userService.getUserLifecycleImpact(user.id, action).subscribe({
      next: (impact) => {
        this.lifecycleImpact.set(impact);
        this.isLoadingLifecycleImpact.set(false);
      },
      error: (err) => {
        this.isLoadingLifecycleImpact.set(false);
        this.closeUserLifecycleModal();
        const detail = err.error?.detail || err.error?.message || 'Error al analizar dependencias del usuario.';
        this.message.set({ type: 'error', text: detail });
      },
    });
  }

  confirmUserLifecycleExecution(execution: LifecycleExecutionRequest): void {
    const user = this.pendingLifecycleUser();
    const action = this.pendingLifecycleAction();
    if (!user) return;

    this.isSubmittingLifecycle.set(true);
    if (action === 'DELETE') {
      this.userService.archiveUser(user.id, execution).subscribe({
        next: () => {
          this.users.update((prev) => prev.filter((u) => u.id !== user.id));
          this.closeUserLifecycleModal();
          this.message.set({
            type: 'success',
            text: `Colaborador '${user.username}' archivado y sesiones revocadas.`,
          });
        },
        error: (err) => {
          this.isSubmittingLifecycle.set(false);
          const detail = err.error?.detail || err.error?.message || 'No se pudo archivar el colaborador.';
          this.message.set({ type: 'error', text: detail });
        },
      });
    } else {
      this.userService.toggleUserStatus(user.id, false).subscribe({
        next: (updated) => {
          this.users.update((prev) => prev.map((u) => (u.id === updated.id ? updated : u)));
          this.closeUserLifecycleModal();
          this.message.set({
            type: 'success',
            text: `Colaborador '${user.username}' desactivado y sesiones revocadas.`,
          });
        },
        error: (err) => {
          this.isSubmittingLifecycle.set(false);
          const detail = err.error?.detail || err.error?.message || 'No se pudo desactivar el colaborador.';
          this.message.set({ type: 'error', text: detail });
        },
      });
    }
  }

  closeUserLifecycleModal(): void {
    this.isLifecycleModalOpen.set(false);
    this.lifecycleImpact.set(null);
    this.pendingLifecycleUser.set(null);
    this.isSubmittingLifecycle.set(false);
  }

  getBranchName(branchId?: string | null): string {
    if (!branchId) {
      return 'Todas las sucursales';
    }
    const b = this.branches().find((item) => item.id === branchId);
    return b ? b.name : 'Sucursal asignada';
  }

  getRoleLabel(role: string): string {
    const found = this.availableRoles().find((r) => r.code === role);
    if (found) return found.label;
    return role === 'KITCHEN' ? 'Personal de Cocina (KDS)' : role;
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
