import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { CommonModule, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { FormsModule } from '@angular/forms';
import {
  LifecycleEntityType,
  RecycleBinItemDto,
  RecycleBinModule,
} from '../../../core/models/lifecycle.models';
import { RecycleBinService } from '../../../core/services/recycle-bin.service';
import { BranchContextService } from '../../../core/services/branch-context.service';
import { NotificationService } from '../../../core/services/notification.service';
import { IconComponent } from '../../../shared/components/ui';

@Component({
  selector: 'app-company-recycle-bin',
  standalone: true,
  imports: [CommonModule, FormsModule, DatePipe, IconComponent],
  templateUrl: './company-recycle-bin.component.html',
})
export class CompanyRecycleBinComponent implements OnInit {
  private readonly recycleBinService = inject(RecycleBinService);
  private readonly branchContextService = inject(BranchContextService, { optional: true });
  private readonly notificationService = inject(NotificationService);

  readonly items = signal<RecycleBinItemDto[]>([]);
  readonly isLoading = signal<boolean>(false);
  readonly restoringId = signal<string | null>(null);
  readonly errorMessage = signal<string | null>(null);

  readonly moduleFilter = signal<RecycleBinModule | ''>('');
  readonly typeFilter = signal<LifecycleEntityType | ''>('');
  readonly searchQuery = signal<string>('');

  readonly branchTimezone = computed<string>(
    () => this.branchContextService?.activeBranch?.()?.timezone || 'America/La_Paz'
  );

  ngOnInit(): void {
    this.loadItems();
  }

  loadItems(): void {
    this.isLoading.set(true);
    this.errorMessage.set(null);
    this.recycleBinService
      .getItems({
        module: this.moduleFilter(),
        entityType: this.typeFilter(),
        q: this.searchQuery(),
      })
      .subscribe({
        next: (list) => {
          this.items.set(list ?? []);
          this.isLoading.set(false);
        },
        error: () => {
          this.items.set([]);
          this.isLoading.set(false);
          this.errorMessage.set('No se pudo cargar el archivo de registros eliminados.');
        },
      });
  }

  onModuleChange(value: string): void {
    this.moduleFilter.set((value || '') as RecycleBinModule | '');
    this.loadItems();
  }

  onTypeChange(value: string): void {
    this.typeFilter.set((value || '') as LifecycleEntityType | '');
    this.loadItems();
  }

  onSearchInput(event: Event): void {
    const value = (event.target as HTMLInputElement | null)?.value ?? '';
    this.searchQuery.set(value);
    this.loadItems();
  }

  restore(item: RecycleBinItemDto): void {
    if (!item.restorable || this.restoringId()) {
      return;
    }
    this.restoringId.set(item.id);
    this.errorMessage.set(null);

    this.recycleBinService.restoreItem(item.entityType, item.id).subscribe({
      next: (res) => {
        this.restoringId.set(null);
        this.items.update((list) => list.filter((entry) => entry.id !== item.id));
        this.notificationService.success(
          res?.message || `"${item.name}" restaurado en estado pausado.`
        );
      },
      error: (err: unknown) => {
        this.restoringId.set(null);
        let detail = `No se pudo restaurar "${item.name}".`;
        if (err instanceof HttpErrorResponse && err.error && typeof err.error === 'object') {
          const problem = err.error as { detail?: string; title?: string; message?: string };
          detail = problem.detail || problem.message || problem.title || detail;
        }
        this.errorMessage.set(detail);
        this.notificationService.error(detail);
      },
    });
  }
}
