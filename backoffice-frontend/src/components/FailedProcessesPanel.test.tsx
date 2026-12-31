import { render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { operationsApi, tenantsApi } from '../services/backofficeApi';
import type { FailedProcessDto } from '../types/api';
import { FailedProcessesPanel } from './FailedProcessesPanel';

const STOCK: FailedProcessDto = {
  id: 'p-1',
  tenantId: 't-1',
  tenantName: 'Restaurante Casona',
  process: 'inventory.sale-deduction',
  label: 'T-0987',
  detail: '3 × Empanada',
  occurredAt: '2026-12-30T20:47:00Z',
  status: 'NEEDS_ATTENTION',
  retries: 5,
  nextAttemptAt: null,
  lastError: 'Stock insuficiente',
};

const pageOf = (content: FailedProcessDto[], totalElements = content.length) => ({
  content,
  totalElements,
  totalPages: Math.ceil(totalElements / 20),
  number: 0,
  size: 20,
});

describe('FailedProcessesPanel (TASK-1138)', () => {
  beforeEach(() => {
    vi.spyOn(tenantsApi, 'listTenants').mockResolvedValue([
      { tenantId: 't-1', legalName: 'Restaurante Casona' },
    ] as Awaited<ReturnType<typeof tenantsApi.listTenants>>);
  });

  afterEach(() => {
    vi.restoreAllMocks();
  });

  it('muestra qué falló, en qué empresa y permite reintentar', async () => {
    const list = vi
      .spyOn(operationsApi, 'listFailedProcesses')
      .mockResolvedValueOnce(pageOf([STOCK]))
      .mockResolvedValue(pageOf([]));
    const retry = vi.spyOn(operationsApi, 'retryFailedProcess').mockResolvedValue(undefined);
    render(<FailedProcessesPanel refreshCount={0} />);

    const row = (await screen.findByText('Descuento de stock')).closest('tr')!;
    for (const text of ['Restaurante Casona', 'T-0987', '5 de 5', 'Stock insuficiente', 'Requiere atención']) {
      expect(within(row).getByText(text)).toBeInTheDocument();
    }

    await userEvent.click(within(row).getByRole('button', { name: 'Reintentar' }));

    expect(retry).toHaveBeenCalledWith('p-1');
    expect(await screen.findByText(/Reintento enviado/)).toBeInTheDocument();
    expect(await screen.findByText('No hay procesos fallidos con estos filtros.')).toBeInTheDocument();
    expect(list).toHaveBeenCalledTimes(2);
  });

  it('filtra por empresa y estado volviendo a la primera página', async () => {
    const list = vi.spyOn(operationsApi, 'listFailedProcesses').mockResolvedValue(pageOf([STOCK], 45));
    render(<FailedProcessesPanel refreshCount={0} />);
    await userEvent.click(await screen.findByRole('button', { name: 'Siguiente' }));
    await waitFor(() => expect(list).toHaveBeenLastCalledWith(expect.objectContaining({ page: 1 })));
    expect(await screen.findByText(/Mostrando 21–40 de 45/)).toBeInTheDocument();

    await screen.findByRole('option', { name: 'Restaurante Casona' });
    await userEvent.selectOptions(screen.getByLabelText('Empresa'), 't-1');
    await userEvent.selectOptions(screen.getByLabelText('Estado'), 'RETRYING');

    await waitFor(() =>
      expect(list).toHaveBeenLastCalledWith({ tenantId: 't-1', status: 'RETRYING', page: 0, size: 20 }),
    );
  });

  it('no ofrece reintentar lo resuelto y avisa si no se pudo cargar', async () => {
    const list = vi
      .spyOn(operationsApi, 'listFailedProcesses')
      .mockResolvedValue(pageOf([{ ...STOCK, status: 'RESOLVED' }]));
    const { rerender } = render(<FailedProcessesPanel refreshCount={0} />);
    await screen.findByText('T-0987');
    expect(screen.queryByRole('button', { name: 'Reintentar' })).not.toBeInTheDocument();

    list.mockRejectedValue(new Error('sin red'));
    rerender(<FailedProcessesPanel refreshCount={1} />);
    expect(await screen.findByText('No se pudieron cargar los procesos fallidos.')).toBeInTheDocument();
  });
});
