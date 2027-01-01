import { DatePipe } from '@angular/common';
import { Component, input } from '@angular/core';
import { CounterExtractionDto } from '../../../../core/models/counter.models';
import { BadgeComponent } from '../badge/badge.component';

const STATUS: Record<string, { label: string; color: 'success' | 'error' | 'warning' }> = {
  APPROVED: { label: 'Aprobada', color: 'success' },
  REJECTED: { label: 'Rechazada', color: 'error' },
  PENDING: { label: 'Pendiente', color: 'warning' },
};

/** Extracciones de almacén del turno, tal como las ven el cajero y quien revisa (especificación §5). */
@Component({
  selector: 'app-extraction-list',
  standalone: true,
  imports: [DatePipe, BadgeComponent],
  host: { class: 'block' },
  template: `
    @if (extractions().length) {
      <div class="rounded-md border border-border bg-surface text-xs text-link" data-testid="extraction-list">
        <h3 class="px-3 py-2 border-b border-border font-bold">Extracciones de almacén</h3>
        <ul class="divide-y divide-border">
          @for (extraction of extractions(); track extraction.id) {
            <li class="p-3 space-y-1" data-testid="extraction-item">
              <div class="flex flex-wrap items-center justify-between gap-2">
                <span class="text-bodytext">
                  {{ extraction.createdAt | date: 'dd/MM/yyyy HH:mm' }} · {{ extraction.requestedByName || 'Cajero' }}
                </span>
                <app-badge [color]="status(extraction.status).color" size="sm">{{ status(extraction.status).label }}</app-badge>
              </div>
              <p>
                @for (line of extraction.lines; track line.itemId; let last = $last) {
                  <span><span class="font-semibold">{{ line.quantity }} {{ line.unit }}</span> {{ line.name }}{{ last ? '' : ', ' }}</span>
                }
              </p>
              @if (extraction.decidedByName) {
                <p class="text-bodytext">Decidió: {{ extraction.decidedByName }}</p>
              }
            </li>
          }
        </ul>
      </div>
    }
  `,
})
export class ExtractionListComponent {
  readonly extractions = input.required<CounterExtractionDto[]>();

  status(code: string) {
    return STATUS[code] ?? STATUS['PENDING'];
  }
}
