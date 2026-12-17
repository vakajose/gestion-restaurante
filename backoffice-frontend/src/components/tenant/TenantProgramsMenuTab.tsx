import { useCallback, useEffect, useMemo, useState } from 'react';
import { RotateCcw, Save, Search, ShieldCheck } from 'lucide-react';
import { tenantsApi } from '../../services/backofficeApi';
import { ApiError } from '../../services/httpClient';
import type {
  SystemProgramDto,
  TenantProgramsAndMenuDto,
  UpdateTenantProgramsRequest,
  VerticalMenuSectionDto,
} from '../../types/api';
import { Card } from '../Card';
import { MenuBuilderEditor, MenuSidebarPreview } from '../MenuBuilderEditor';

interface TenantProgramsMenuTabProps {
  tenantId: string;
  isSuperAdmin: boolean;
  onError: (message: string) => void;
  onSuccess: (message: string) => void;
}

export function TenantProgramsMenuTab({
  tenantId,
  isSuperAdmin,
  onError,
  onSuccess,
}: TenantProgramsMenuTabProps) {
  const [data, setData] = useState<TenantProgramsAndMenuDto | null>(null);
  const [loading, setLoading] = useState(true);
  const [programSearch, setProgramSearch] = useState('');
  const [selectedProgramCodes, setSelectedProgramCodes] = useState<string[]>([]);
  const [overrideReason, setOverrideReason] = useState('');
  const [draftMenu, setDraftMenu] = useState<VerticalMenuSectionDto[]>([]);
  const [savingPrograms, setSavingPrograms] = useState(false);
  const [savingMenu, setSavingMenu] = useState(false);
  const [resettingMenu, setResettingMenu] = useState(false);

  const loadData = useCallback(async () => {
    setLoading(true);
    try {
      const res = await tenantsApi.getProgramsAndMenu(tenantId);
      setData(res);
      setSelectedProgramCodes(res.effectiveProgramCodes ?? []);
      setDraftMenu(res.menuSections ?? []);
    } catch (err) {
      onError(err instanceof ApiError ? err.detail : 'No se pudieron cargar los programas del tenant.');
    } finally {
      setLoading(false);
    }
  }, [tenantId, onError]);

  useEffect(() => {
    void loadData();
  }, [loadData]);

  const inheritedSet = useMemo(
    () => new Set(data?.inheritedProgramCodes ?? []),
    [data?.inheritedProgramCodes],
  );
  const selectedSet = useMemo(() => new Set(selectedProgramCodes), [selectedProgramCodes]);

  const programsByModule = useMemo(() => {
    const map = new Map<string, SystemProgramDto[]>();
    const q = programSearch.trim().toLowerCase();
    for (const p of data?.availablePrograms ?? []) {
      if (
        q &&
        !p.defaultLabel.toLowerCase().includes(q) &&
        !p.code.toLowerCase().includes(q) &&
        !p.routePath.toLowerCase().includes(q) &&
        !p.module.toLowerCase().includes(q)
      ) {
        continue;
      }
      const list = map.get(p.module) ?? [];
      list.push(p);
      map.set(p.module, list);
    }
    return Array.from(map.entries());
  }, [data?.availablePrograms, programSearch]);

  const toggleProgram = (code: string) => {
    setSelectedProgramCodes((prev) =>
      prev.includes(code) ? prev.filter((c) => c !== code) : [...prev, code],
    );
  };

  const handleSavePrograms = async () => {
    if (!data) return;
    setSavingPrograms(true);
    try {
      const overrides: UpdateTenantProgramsRequest['overrides'] = [];
      const reason = overrideReason.trim() || undefined;
      for (const prog of data.availablePrograms) {
        const inherited = inheritedSet.has(prog.code);
        const enabledNow = selectedSet.has(prog.code);
        if (!inherited && enabledNow) {
          overrides.push({ programCode: prog.code, effect: 'GRANT', reason });
        } else if (inherited && !enabledNow) {
          overrides.push({ programCode: prog.code, effect: 'REVOKE', reason });
        }
      }
      const updated = await tenantsApi.updatePrograms(tenantId, { overrides });
      setData(updated);
      setSelectedProgramCodes(updated.effectiveProgramCodes);
      onSuccess(
        `Programas efectivos actualizados (${updated.effectiveProgramCodes.length} habilitados, ${updated.overrides.length} overrides).`,
      );
    } catch (err) {
      onError(err instanceof ApiError ? err.detail : 'Error guardando overrides de programas.');
    } finally {
      setSavingPrograms(false);
    }
  };

  const handleSaveMenu = async () => {
    setSavingMenu(true);
    try {
      const updated = await tenantsApi.updateMenu(tenantId, { menuSections: draftMenu });
      setData(updated);
      setDraftMenu(updated.menuSections);
      onSuccess('Menú personalizado (Copy-on-Write) guardado para esta empresa.');
    } catch (err) {
      onError(err instanceof ApiError ? err.detail : 'Error guardando el menú personalizado del tenant.');
    } finally {
      setSavingMenu(false);
    }
  };

  const handleResetMenu = async () => {
    setResettingMenu(true);
    try {
      const updated = await tenantsApi.resetMenu(tenantId);
      setData(updated);
      setDraftMenu(updated.menuSections);
      onSuccess('El tenant volvió a heredar el menú dinámico de su rubro base.');
    } catch (err) {
      onError(err instanceof ApiError ? err.detail : 'No se pudo revertir el menú al rubro base.');
    } finally {
      setResettingMenu(false);
    }
  };

  if (loading && !data) {
    return <div className="text-sm text-slate-500">Cargando programas y estructura de menú...</div>;
  }

  if (!data) {
    return null;
  }

  return (
    <div className="space-y-6">
      {/* 1. Matriz de Programas (Herencia + Overrides) */}
      <Card>
        <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
          <div>
            <h2 className="text-base font-bold text-slate-900 flex items-center gap-2">
              <ShieldCheck className="h-4 w-4 text-primary" />
              Programas y Alcance del Tenant · Rubro {data.businessVertical}
            </h2>
            <p className="text-xs text-slate-500 mt-0.5">
              Hereda {data.inheritedProgramCodes.length} programas base. Solo se almacenan deltas (+ Otorgado / − Revocado).
            </p>
          </div>
          {isSuperAdmin && (
            <button
              type="button"
              disabled={savingPrograms}
              onClick={() => void handleSavePrograms()}
              className="btn-primary text-xs"
            >
              <Save className="h-3.5 w-3.5" />
              {savingPrograms ? 'Guardando...' : 'Guardar Programas'}
            </button>
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3 mb-4">
          <div className="relative">
            <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
            <input
              type="search"
              aria-label="Buscar programa del tenant"
              placeholder="Buscar programa, módulo o ruta..."
              className="input-field pl-9 py-1.5 text-sm"
              value={programSearch}
              onChange={(e) => setProgramSearch(e.target.value)}
            />
          </div>
          {isSuperAdmin && (
            <input
              type="text"
              aria-label="Motivo del ajuste de programas"
              placeholder="Motivo del override (opcional, ej. Barra proteica / Sin kiosco)"
              className="input-field py-1.5 text-sm"
              value={overrideReason}
              onChange={(e) => setOverrideReason(e.target.value)}
            />
          )}
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-4">
          {programsByModule.map(([mod, programs]) => (
            <div
              key={mod}
              className="rounded-lg border border-slate-200 dark:border-slate-700 p-3 space-y-2"
            >
              <p className="text-[11px] font-bold uppercase tracking-wider text-slate-500">
                {mod}
              </p>
              <div className="space-y-1.5">
                {programs.map((prog) => {
                  const isInherited = inheritedSet.has(prog.code);
                  const isChecked = selectedSet.has(prog.code);
                  let badge = {
                    label: 'No incluido',
                    cls: 'bg-slate-100 text-slate-500 dark:bg-slate-800 dark:text-slate-400',
                  };
                  if (isInherited && isChecked) {
                    badge = {
                      label: 'Heredado',
                      cls: 'bg-slate-200 text-slate-700 dark:bg-slate-700 dark:text-slate-200',
                    };
                  } else if (!isInherited && isChecked) {
                    badge = {
                      label: '+ Otorgado',
                      cls: 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300',
                    };
                  } else if (isInherited && !isChecked) {
                    badge = {
                      label: '− Revocado',
                      cls: 'bg-rose-100 text-rose-700 dark:bg-rose-900/40 dark:text-rose-300',
                    };
                  }

                  return (
                    <label
                      key={prog.code}
                      className="flex items-start justify-between gap-2 rounded-md px-2 py-1.5 text-xs hover:bg-slate-50 dark:hover:bg-slate-800/60 cursor-pointer"
                    >
                      <span className="flex items-start gap-2 min-w-0">
                        <input
                          type="checkbox"
                          className="mt-0.5"
                          disabled={!isSuperAdmin}
                          checked={isChecked}
                          onChange={() => toggleProgram(prog.code)}
                        />
                        <span className="min-w-0">
                          <span className="font-semibold text-slate-800 dark:text-slate-100 block truncate">
                            {prog.defaultLabel}
                          </span>
                          <span className="font-mono text-[10px] text-slate-400 block truncate">
                            {prog.routePath} · {prog.code}
                          </span>
                        </span>
                      </span>
                      <span className={`text-[10px] font-semibold px-1.5 py-0.5 rounded shrink-0 ${badge.cls}`}>
                        {badge.label}
                      </span>
                    </label>
                  );
                })}
              </div>
            </div>
          ))}
        </div>
      </Card>

      {/* 2. Menú Copy-on-Write */}
      <div className="grid grid-cols-1 xl:grid-cols-12 gap-6 items-start">
        <div className="xl:col-span-4 space-y-4">
          <Card>
            <h3 className="text-sm font-bold text-slate-900 mb-2">
              Estado de Herencia del Menú
            </h3>
            <div
              className={`rounded-lg border p-3 text-xs ${
                data.hasCustomMenu
                  ? 'border-indigo-200 bg-indigo-50/70 text-indigo-800 dark:border-indigo-800 dark:bg-indigo-950/30 dark:text-indigo-200'
                  : 'border-emerald-200 bg-emerald-50/70 text-emerald-800 dark:border-emerald-800 dark:bg-emerald-950/30 dark:text-emerald-200'
              }`}
            >
              {data.hasCustomMenu
                ? 'Menú personalizado para esta empresa (Copy-on-Write activo).'
                : `Heredando menú del rubro base (${data.businessVertical}). Al guardar se creará una copia propia.`}
            </div>

            {isSuperAdmin && (
              <div className="flex flex-wrap gap-2 mt-3">
                <button
                  type="button"
                  disabled={savingMenu || resettingMenu}
                  onClick={() => void handleSaveMenu()}
                  className="btn-primary text-xs"
                >
                  <Save className="h-3.5 w-3.5" />
                  {savingMenu ? 'Guardando...' : 'Guardar Menú Personalizado'}
                </button>
                {data.hasCustomMenu && (
                  <button
                    type="button"
                    disabled={savingMenu || resettingMenu}
                    onClick={() => void handleResetMenu()}
                    className="btn-secondary text-xs"
                  >
                    <RotateCcw className="h-3.5 w-3.5" />
                    {resettingMenu ? 'Revirtiendo...' : 'Volver a heredar del rubro'}
                  </button>
                )}
              </div>
            )}
          </Card>

          <Card>
            <h3 className="text-sm font-bold text-slate-900 mb-3">Vista Previa ERP (/apps y Sidebar)</h3>
            <MenuSidebarPreview sections={draftMenu} />
          </Card>
        </div>

        <div className="xl:col-span-8">
          <Card>
            <MenuBuilderEditor
              sections={draftMenu}
              onChange={setDraftMenu}
              availablePrograms={data.availablePrograms}
              readOnly={!isSuperAdmin}
              searchAriaLabel="Buscar en el menú personalizado"
            />
          </Card>
        </div>
      </div>
    </div>
  );
}
