import { useEffect, useRef, useState } from 'react';
import { Search } from 'lucide-react';
import { MENU_ICON_OPTIONS } from '../utils/menuBuilder';

/**
 * Vectores SVG homologados con SOLAR_ICON_REGISTRY del ERP (ADR-0014),
 * usados exclusivamente para ítems/grupos de Nivel 1 en el Backoffice.
 */
const SVG_PATH_MAP: Record<string, string> = {
  'pos-terminal':
    '<g fill="none" stroke="currentColor" stroke-width="1.6"><rect width="18" height="14" x="3" y="5" rx="3"/><path stroke-linecap="round" d="M3 10h18M7 15h3"/></g>',
  'wallet-money':
    '<g fill="none" stroke="currentColor" stroke-width="1.6"><rect width="18" height="14" x="3" y="6" rx="3"/><path stroke-linecap="round" d="M16 13h2"/><path d="M6 6V5a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v1"/></g>',
  'how-to-reg':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M16 21v-2a4 4 0 0 0-4-4H5a4 4 0 0 0-4 4v2"/><circle cx="8.5" cy="7" r="4"/><path d="m17 11l2 2l4-4"/></g>',
  'id-card':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="20" height="14" x="2" y="5" rx="2"/><circle cx="8" cy="11" r="2"/><path d="M5 16c.6-1.3 1.7-2 3-2s2.4.7 3 2m3-5h4m-4 4h3"/></g>',
  fitness:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M6.5 6.5v11M17.5 6.5v11M4 8.5v7M20 8.5v7M6.5 12h11M2 10.5v3M22 10.5v3"/></g>',
  'qr-code':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="7" height="7" x="3" y="3" rx="1"/><rect width="7" height="7" x="14" y="3" rx="1"/><rect width="7" height="7" x="3" y="14" rx="1"/><path d="M14 14h3v3h-3zm3 3h4v4h-4zm-3 4h1m6-7v1"/></g>',
  'chef-hat':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M6 17h12v3a1 1 0 0 1-1 1H7a1 1 0 0 1-1-1v-3Zm0 0V13a4 4 0 0 1-.8-7.9A5 5 0 0 1 12 3a5 5 0 0 1 6.8 2.1A4 4 0 0 1 18 13v4"/><path d="M9 17v-3m3 3v-4m3 4v-3"/></g>',
  store:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M3 9l1.5-5h15L21 9M3 9v10a2 2 0 0 0 2 2h14a2 2 0 0 0 2-2V9M3 9a3 3 0 0 0 6 0a3 3 0 0 0 6 0a3 3 0 0 0 6 0"/></g>',
  tag: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M20.59 13.41l-7.17 7.17a2 2 0 0 1-2.83 0L2 12V2h10l8.59 8.59a2 2 0 0 1 0 2.82Z"/><circle cx="7" cy="7" r="1.2" fill="currentColor"/></g>',
  'box-minimalistic':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="m12 3l8 4.5v9L12 21l-8-4.5v-9L12 3Z"/><path d="m12 12l8-4.5M12 12v9M12 12L4 7.5m12-2.25l-8 4.5"/></g>',
  'chart-square':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="18" height="18" x="3" y="3" rx="3"/><path d="M8 17v-4m4 4v-8m4 8v-5"/></g>',
  'buildings-2':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M3 21h18M5 21V6a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v15"/><path d="M15 10h2a2 2 0 0 1 2 2v9M9 8h2m-2 4h2m-2 4h2"/></g>',
  'users-group':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-width="1.6"><circle cx="9" cy="8" r="3.5"/><path d="M3 19.5c0-2.8 2.7-5 6-5s6 2.2 6 5"/><circle cx="17" cy="9" r="2.5"/><path d="M21 19.5c0-2-1.8-3.7-4-4"/></g>',
  'shield-user':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M12 3l7 3v5c0 5-3.5 8.5-7 10c-3.5-1.5-7-5-7-10V6l7-3Z"/><circle cx="12" cy="10" r="2"/><path d="M9 15.5c.8-1.2 1.8-1.8 3-1.8s2.2.6 3 1.8"/></g>',
  settings:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 0 0 .33 1.82l.06.06a2 2 0 1 1-2.83 2.83l-.06-.06a1.65 1.65 0 0 0-1.82-.33a1.65 1.65 0 0 0-1 1.51V21a2 2 0 1 1-4 0v-.09A1.65 1.65 0 0 0 9 19.4a1.65 1.65 0 0 0-1.82.33l-.06.06a2 2 0 1 1-2.83-2.83l.06-.06a1.65 1.65 0 0 0 .33-1.82a1.65 1.65 0 0 0-1.51-1H3a2 2 0 1 1 0-4h.09A1.65 1.65 0 0 0 4.6 9a1.65 1.65 0 0 0-.33-1.82l-.06-.06a2 2 0 1 1 2.83-2.83l.06.06a1.65 1.65 0 0 0 1.82.33H9a1.65 1.65 0 0 0 1-1.51V3a2 2 0 1 1 4 0v.09a1.65 1.65 0 0 0 1 1.51a1.65 1.65 0 0 0 1.82-.33l.06-.06a2 2 0 1 1 2.83 2.83l-.06.06a1.65 1.65 0 0 0-.33 1.82V9c.26.604.852.997 1.51 1H21a2 2 0 1 1 0 4h-.09a1.65 1.65 0 0 0-1.51 1Z"/></g>',
  'receipt-list':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M4 4v16l2.5-1.5L9 20l2.5-1.5L14 20l2.5-1.5L19 20V4a1 1 0 0 0-1-1H5a1 1 0 0 0-1 1Z"/><path d="M8 8h8m-8 4h8m-8 4h5"/></g>',
  'book-open':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M2 5.5A2.5 2.5 0 0 1 4.5 3H12v17H4.5A2.5 2.5 0 0 0 2 22V5.5Zm20 0A2.5 2.5 0 0 0 19.5 3H12v17h7.5A2.5 2.5 0 0 1 22 22V5.5Z"/></g>',
  calendar:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="18" height="18" x="3" y="4" rx="2"/><path d="M16 2v4M8 2v4M3 10h18"/></g>',
  grid: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="7" height="7" x="3" y="3" rx="1"/><rect width="7" height="7" x="14" y="3" rx="1"/><rect width="7" height="7" x="3" y="14" rx="1"/><rect width="7" height="7" x="14" y="14" rx="1"/></g>',
  list: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-width="1.6"><path d="M8 6h13M8 12h13M8 18h13M3 6h.01M3 12h.01M3 18h.01"/></g>',
  tune: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M4 21v-7m0-4V3m8 18v-9m0-4V3m8 18v-5m0-4V3M1 14h6m2-6h6m2 8h6"/></g>',
  bolt: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M13 2L3 14h9l-1 8l10-12h-9l1-8Z"/></g>',
  'credit-card':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="20" height="14" x="2" y="5" rx="2"/><path d="M2 10h20"/></g>',
  clock:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><circle cx="12" cy="12" r="9"/><path d="M12 7v5l3 2"/></g>',
  utensils:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M4 3v7a3 3 0 0 0 6 0V3M7 3v18M16 3v7a2 2 0 0 0 2 2h1v9m0-18v9"/></g>',
  'cup-hot':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M4 10h12v5a5 5 0 0 1-5 5H9a5 5 0 0 1-5-5v-5Zm12 1h2a2.5 2.5 0 0 1 0 5h-2M8 3v3m4-3v3"/></g>',
  'shopping-bag':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M6 7h12l1 13H5L6 7Z"/><path d="M9 7V6a3 3 0 0 1 6 0v1"/></g>',
  'shopping-cart':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><circle cx="9" cy="20" r="1.5"/><circle cx="18" cy="20" r="1.5"/><path d="M3 4h2l2.4 11h11.2l2-7H6.5"/></g>',
  truck:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M3 6h11v10H3zm11 4h4l3 3v3h-7z"/><circle cx="7" cy="18" r="2"/><circle cx="17" cy="18" r="2"/></g>',
  'clipboard-list':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="14" height="17" x="5" y="4" rx="2"/><path d="M9 4V3h6v1M9 10h6m-6 4h6m-6 4h4"/></g>',
  'pie-chart':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M21 12a9 9 0 1 1-9-9v9h9Z"/><path d="M15 3.5A9 9 0 0 1 20.5 9H15V3.5Z"/></g>',
  percent:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M19 5L5 19"/><circle cx="7" cy="7" r="2"/><circle cx="17" cy="17" r="2"/></g>',
  ticket:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M3 8a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v2a2 2 0 0 0 0 4v2a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-2a2 2 0 0 0 0-4V8Z"/><path d="M13 6v12"/></g>',
  bell: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M18 8a6 6 0 0 0-12 0c0 7-3 9-3 9h18s-3-2-3-9m-4.27 13a2 2 0 0 1-3.46 0"/></g>',
  star: '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="m12 3l2.9 5.88L21 9.8l-4.5 4.38L17.56 21L12 17.77L6.44 21L7.5 14.18L3 9.8l6.1-.92L12 3Z"/></g>',
  layers:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="m12 3l9 4.5l-9 4.5l-9-4.5L12 3Z"/><path d="m3 12l9 4.5l9-4.5M3 16.5L12 21l9-4.5"/></g>',
  banknote:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><rect width="20" height="12" x="2" y="6" rx="2"/><circle cx="12" cy="12" r="2.5"/><path d="M6 12h.01M18 12h.01"/></g>',
  'dollar-circle':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><circle cx="12" cy="12" r="9"/><path d="M14.5 9.5a2.5 2.5 0 0 0-5 0c0 2.5 5 1.5 5 4.5a2.5 2.5 0 0 1-5 0M12 6v12"/></g>',
  notes:
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M5 4h14a2 2 0 0 1 2 2v9l-5 5H5a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z"/><path d="M15 20v-4a1 1 0 0 1 1-1h4M8 9h8m-8 4h5"/></g>',
  'file-text':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M14 3H6a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2V9l-6-6Z"/><path d="M14 3v6h6M8 13h8m-8 4h6"/></g>',
  'chart-line':
    '<g fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" stroke-width="1.6"><path d="M3 3v18h18"/><path d="m7 14l4-4l3 3l5-6"/></g>',
};

const ALL_ICON_OPTIONS = [
  ...MENU_ICON_OPTIONS,
  { value: 'shopping-cart', label: 'Carrito de Compras' },
  { value: 'shopping-bag', label: 'Bolsa de Compras' },
  { value: 'banknote', label: 'Dinero / Billete' },
  { value: 'dollar-circle', label: 'Dinero / Moneda' },
  { value: 'credit-card', label: 'Pagos / Tarjeta' },
  { value: 'notes', label: 'Notas / Libreta' },
  { value: 'clipboard-list', label: 'Notas / Lista' },
  { value: 'file-text', label: 'Documento / Nota' },
  { value: 'pie-chart', label: 'Gráfico Circular' },
  { value: 'chart-line', label: 'Gráfico Tendencia' },
  { value: 'utensils', label: 'Gastronomía / Cubiertos' },
  { value: 'cup-hot', label: 'Bebidas / Café' },
  { value: 'truck', label: 'Envíos / Despacho' },
  { value: 'percent', label: 'Descuentos / Porcentaje' },
  { value: 'ticket', label: 'Cupones / Tickets' },
  { value: 'bell', label: 'Alertas / Campana' },
  { value: 'star', label: 'Destacados' },
  { value: 'layers', label: 'Capas / Grupos' },
  { value: 'tune', label: 'Ajustes / Modificadores' },
  { value: 'bolt', label: 'Reglas / Automatización' },
  { value: 'clock', label: 'Horarios / Turnos' },
];

export function SvgGlyph({
  name,
  className = 'h-4 w-4 shrink-0',
}: {
  name: string;
  className?: string;
}) {
  const inner = SVG_PATH_MAP[name] ?? SVG_PATH_MAP['list'];
  return (
    <svg
      xmlns="http://www.w3.org/2000/svg"
      viewBox="0 0 24 24"
      className={className}
      aria-hidden="true"
      dangerouslySetInnerHTML={{ __html: inner }}
    />
  );
}

interface SvgIconPickerProps {
  value: string;
  onChange: (nextIcon: string) => void;
  disabled?: boolean;
  ariaLabel: string;
}

/**
 * Selector visual de iconos SVG del ERP para nodos de Nivel 1 en menús dinámicos.
 */
export function SvgIconPicker({ value, onChange, disabled, ariaLabel }: SvgIconPickerProps) {
  const [open, setOpen] = useState(false);
  const [search, setSearch] = useState('');
  const containerRef = useRef<HTMLDivElement | null>(null);

  useEffect(() => {
    if (!open) return;
    const onDocClick = (e: MouseEvent) => {
      if (containerRef.current && !containerRef.current.contains(e.target as Node)) {
        setOpen(false);
      }
    };
    document.addEventListener('mousedown', onDocClick);
    return () => document.removeEventListener('mousedown', onDocClick);
  }, [open]);

  const currentOption =
    ALL_ICON_OPTIONS.find((opt) => opt.value === value) ?? {
      value: value || 'list',
      label: value || 'list',
    };

  const filtered = ALL_ICON_OPTIONS.filter((opt) => {
    const q = search.trim().toLowerCase();
    if (!q) return true;
    return opt.label.toLowerCase().includes(q) || opt.value.toLowerCase().includes(q);
  });

  return (
    <div ref={containerRef} className="relative inline-flex items-center gap-1.5">
      <button
        type="button"
        aria-label={`Selector visual ${ariaLabel}`}
        aria-expanded={open}
        disabled={disabled}
        title="Elegir del catálogo local"
        onClick={() => setOpen((v) => !v)}
        className="inline-flex items-center justify-center h-7 w-7 rounded border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 hover:bg-slate-100 dark:hover:bg-slate-800 shrink-0 transition-colors"
      >
        <SvgGlyph name={currentOption.value} className="h-4 w-4 text-primary shrink-0" />
      </button>
      <input
        type="text"
        aria-label={ariaLabel}
        placeholder="ej. chef-hat"
        title="Nombre del icono (SOLAR_ICON_REGISTRY)"
        className="input-field py-1 px-2 text-xs font-mono w-36"
        disabled={disabled}
        value={value}
        onChange={(e) => onChange(e.target.value)}
      />

      {open && !disabled && (
        <div
          role="listbox"
          aria-label={`${ariaLabel} opciones`}
          className="absolute right-0 z-30 mt-1 w-72 rounded-xl border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 shadow-xl p-2.5 space-y-2"
        >
          <div className="relative">
            <Search className="h-3.5 w-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="search"
              aria-label="Buscar icono SVG"
              placeholder="Buscar icono..."
              className="input-field pl-8 py-1 text-xs"
              value={search}
              onChange={(e) => setSearch(e.target.value)}
            />
          </div>

          <div className="grid grid-cols-4 gap-1.5 max-h-56 overflow-y-auto p-0.5">
            {filtered.map((opt) => {
              const selected = opt.value === value;
              return (
                <button
                  key={opt.value}
                  type="button"
                  role="option"
                  aria-selected={selected}
                  title={`${opt.label} (${opt.value})`}
                  onClick={() => {
                    onChange(opt.value);
                    setOpen(false);
                    setSearch('');
                  }}
                  className={`flex flex-col items-center gap-1 rounded-lg border p-2 text-[10px] transition-colors ${
                    selected
                      ? 'border-primary bg-primary/10 text-primary font-semibold'
                      : 'border-slate-200 dark:border-slate-700 text-slate-700 dark:text-slate-200 hover:bg-slate-100 dark:hover:bg-slate-800'
                  }`}
                >
                  <SvgGlyph name={opt.value} className="h-5 w-5" />
                  <span className="truncate w-full text-center">{opt.value}</span>
                </button>
              );
            })}
          </div>
        </div>
      )}
    </div>
  );
}
