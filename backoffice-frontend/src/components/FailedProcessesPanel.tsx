import { useCallback, useEffect, useState } from 'react';
import { ChevronLeft, ChevronRight, RotateCw } from 'lucide-react';
import { operationsApi, tenantsApi } from '../services/backofficeApi';
import { ApiError } from '../services/httpClient';
import type { FailedProcessDto, FailedProcessStatus, PageResponse } from '../types/api';
import { formatInstantDateTime } from '../utils/formatters';
import { AlertBanner } from './AlertBanner';
import { Badge, type BadgeTone } from './Badge';
import { Card } from './Card';
import { EmptyState } from './EmptyState';

const MAX_RETRIES = 5;

const PROCESS_LABELS: Record<string, string> = {
  'inventory.sale-deduction': 'Descuento de stock',
  'inventory.sale-cancellation': 'Devolución de stock',
  'subscriptions.sale-activation': 'Activación de membresía',
  'subscriptions.sale-cancellation': 'Cancelación de membresía',
  'subscriptions.customer-onboarding': 'Alta de socio',
};

const STATUS: Record<FailedProcessStatus, { label: string; tone: BadgeTone }> = {
  RETRYING: { label: 'Reintentando', tone: 'warning' },
  NEEDS_ATTENTION: { label: 'Requiere atención', tone: 'danger' },
  RESOLVED: { label: 'Resuelto', tone: 'success' },
};

/** Procesos que fallaron después de una venta en cualquier empresa (TASK-1138). */
export function FailedProcessesPanel({ refreshCount }: { refreshCount: number }) {
  const [tenants, setTenants] = useState<Array<{ id: string; name: string }>>([]);
  const [tenantId, setTenantId] = useState('');
  const [status, setStatus] = useState<FailedProcessStatus | ''>('');
  const [page, setPage] = useState(0);
  const [size, setSize] = useState(20);
  const [result, setResult] = useState<PageResponse<FailedProcessDto> | null>(null);
  const [retrying, setRetrying] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const load = useCallback(
    async (isCurrent: () => boolean = () => true) => {
      try {
        const next = await operationsApi.listFailedProcesses({
          tenantId: tenantId || undefined,
          status: status || undefined,
          page,
          size,
        });
        if (!isCurrent()) return;
        setResult(next);
        setError(null);
      } catch (err) {
        if (isCurrent()) setError(err instanceof ApiError ? err.detail : 'No se pudieron cargar los procesos fallidos.');
      }
    },
    [tenantId, status, page, size],
  );

  useEffect(() => {
    let current = true;
    void load(() => current);
    return () => {
      current = false;
    };
  }, [load, refreshCount]);

  useEffect(() => {
    tenantsApi
      .listTenants()
      .then((list) => setTenants(list.map((t) => ({ id: t.tenantId, name: t.legalName }))))
      .catch(() => setTenants([]));
  }, []);

  const retry = async (process: FailedProcessDto) => {
    setRetrying(process.id);
    setFeedback(null);
    try {
      await operationsApi.retryFailedProcess(process.id);
      setFeedback('Reintento enviado. Refresca en unos segundos para ver el resultado.');
      await load();
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo reintentar el proceso.');
    } finally {
      setRetrying(null);
    }
  };

  const total = result?.totalElements ?? 0;
  const totalPages = result?.totalPages ?? 0;

  return (
    <div className="space-y-4">
      {error && <AlertBanner tone="error" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      <Card padding="none">
        <div className="p-4 flex flex-wrap gap-3 border-b border-border">
          <div>
            <label htmlFor="failed-tenant" className="label-text">
              Empresa
            </label>
            <select
              id="failed-tenant"
              className="input-field w-auto"
              value={tenantId}
              onChange={(e) => {
                setTenantId(e.target.value);
                setPage(0);
              }}
            >
              <option value="">Todas</option>
              {tenants.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label htmlFor="failed-status" className="label-text">
              Estado
            </label>
            <select
              id="failed-status"
              className="input-field w-auto"
              value={status}
              onChange={(e) => {
                setStatus(e.target.value as FailedProcessStatus | '');
                setPage(0);
              }}
            >
              <option value="">Sin resolver</option>
              {Object.entries(STATUS).map(([value, { label }]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </div>
        </div>

        {result && result.content.length === 0 ? (
          <EmptyState message="No hay procesos fallidos con estos filtros." />
        ) : (
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-50 dark:bg-slate-800/90 border-b border-border text-xs uppercase text-slate-600 dark:text-slate-300">
                <tr>
                  <th className="py-3 px-4">Proceso</th>
                  <th className="py-3 px-4">Referencia</th>
                  <th className="py-3 px-4">Reintentos</th>
                  <th className="py-3 px-4">Último error</th>
                  <th className="py-3 px-4">Estado</th>
                  <th className="py-3 px-4">
                    <span className="sr-only">Acción</span>
                  </th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100 dark:divide-slate-800 text-slate-700 dark:text-slate-200">
                {result?.content.map((p) => (
                  <tr key={p.id} className="align-top">
                    <td className="py-3 px-4">
                      {PROCESS_LABELS[p.process] ?? p.process}
                      <div className="text-xs text-slate-500 dark:text-slate-400">{p.tenantName ?? '—'}</div>
                    </td>
                    <td className="py-3 px-4">
                      {p.label ?? '—'}
                      <div className="text-xs text-slate-500 dark:text-slate-400">
                        {[p.detail, formatInstantDateTime(p.occurredAt)].filter(Boolean).join(' · ')}
                      </div>
                    </td>
                    <td className="py-3 px-4 whitespace-nowrap">
                      {p.retries} de {MAX_RETRIES}
                    </td>
                    <td className="py-3 px-4 max-w-xs break-words">{p.lastError ?? '—'}</td>
                    <td className="py-3 px-4">
                      <Badge tone={STATUS[p.status].tone} className="whitespace-nowrap">
                        {STATUS[p.status].label}
                      </Badge>
                      {p.status === 'RETRYING' && p.nextAttemptAt && (
                        <div className="mt-1 text-xs text-slate-500 dark:text-slate-400">
                          Próximo: {formatInstantDateTime(p.nextAttemptAt)}
                        </div>
                      )}
                    </td>
                    <td className="py-3 px-4 text-right">
                      {p.status !== 'RESOLVED' && (
                        <button
                          type="button"
                          disabled={retrying !== null}
                          onClick={() => void retry(p)}
                          className="btn-secondary text-xs disabled:opacity-40"
                        >
                          <RotateCw className={`h-3.5 w-3.5 ${retrying === p.id ? 'animate-spin' : ''}`} />
                          Reintentar
                        </button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="px-4 py-3 bg-slate-50 dark:bg-slate-800/80 border-t border-border flex flex-wrap items-center justify-between gap-3 text-xs text-slate-600 dark:text-slate-300">
          <span className="flex items-center gap-3">
            {total === 0
              ? 'Mostrando 0 de 0'
              : `Mostrando ${page * size + 1}–${Math.min((page + 1) * size, total)} de ${total}`}
            <label className="flex items-center gap-2">
              Por página
              <select
                className="input-field w-auto py-1 text-xs"
                value={size}
                onChange={(e) => {
                  setSize(Number(e.target.value));
                  setPage(0);
                }}
              >
                {[20, 50, 100].map((s) => (
                  <option key={s} value={s}>
                    {s}
                  </option>
                ))}
              </select>
            </label>
          </span>
          <div className="flex items-center gap-2">
            <button
              type="button"
              disabled={page <= 0}
              onClick={() => setPage(page - 1)}
              className="btn-secondary text-xs py-1 px-2.5 disabled:opacity-40"
            >
              <ChevronLeft className="h-4 w-4" />
              Anterior
            </button>
            <button
              type="button"
              disabled={page + 1 >= totalPages}
              onClick={() => setPage(page + 1)}
              className="btn-secondary text-xs py-1 px-2.5 disabled:opacity-40"
            >
              Siguiente
              <ChevronRight className="h-4 w-4" />
            </button>
          </div>
        </div>
      </Card>
    </div>
  );
}
