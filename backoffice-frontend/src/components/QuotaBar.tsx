import type { QuotaResource, ResourceQuotaUsage } from '../types/api';

const RESOURCE_LABELS: Record<QuotaResource, string> = {
  BRANCHES: 'Sucursales Activas',
  USERS: 'Usuarios Activos',
  DISHES: 'Productos / Servicios en Catálogo',
  INVENTORY_ITEMS: 'Artículos de Inventario',
  MONTHLY_ORDERS: 'Órdenes del Mes',
};

interface QuotaBarProps {
  resource: QuotaResource;
  usage: ResourceQuotaUsage;
}

export function QuotaBar({ resource, usage }: QuotaBarProps) {
  const limit = usage.limit;
  const pct = limit && limit > 0 ? Math.min(100, Math.round((usage.used / limit) * 100)) : 0;

  let barColor = 'bg-primary';
  if (usage.overQuota) {
    barColor = 'bg-danger';
  } else if (limit && usage.used >= limit * 0.85) {
    barColor = 'bg-warning';
  }

  return (
    <div className="space-y-1.5">
      <div className="flex items-center justify-between text-xs">
        <span className="font-semibold text-slate-700 dark:text-slate-200">{RESOURCE_LABELS[resource]}</span>
        <span className={usage.overQuota ? 'font-bold text-danger dark:text-rose-400' : 'text-slate-600 dark:text-slate-300'}>
          {usage.used} / {limit ?? 'Ilimitado'}
          {usage.overQuota ? ' (EXCEDIDO)' : ''}
        </span>
      </div>
      <div className="h-2 w-full overflow-hidden rounded-full bg-slate-200 dark:bg-slate-800">
        {limit !== null ? (
          <div className={`h-full rounded-full transition-all ${barColor}`} style={{ width: `${pct}%` }} />
        ) : (
          <div className="h-full w-1/4 rounded-full bg-emerald-400/70" />
        )}
      </div>
    </div>
  );
}
