import { useCallback, useEffect, useMemo, useState } from 'react';
import { ArrowDown, ArrowUp, Layers, Pin, RotateCcw, Save, Search, X } from 'lucide-react';
import { AlertBanner } from '../components/AlertBanner';
import { Card } from '../components/Card';
import { MenuBuilderEditor, MenuSidebarPreview } from '../components/MenuBuilderEditor';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/authContext';
import { programsApi, verticalsApi } from '../services/backofficeApi';
import { ApiError } from '../services/httpClient';
import type {
  SystemProgramDto,
  UpdateVerticalProfileRequest,
  VerticalCapabilitiesDto,
  VerticalMenuSectionDto,
  VerticalProfileDto,
} from '../types/api';
import { movePinnedAppId, togglePinnedAppId } from '../utils/menuBuilder';

interface VerticalDraft {
  displayName: string;
  description: string;
  enabled: boolean;
  comingSoon: boolean;
  defaultCancellationPolicy: string;
  capabilities: VerticalCapabilitiesDto;
  labels: Record<string, string>;
  menuSections: VerticalMenuSectionDto[];
  programCodes: string[];
  defaultPinnedApps: string[];
}

function cloneDraftFromProfile(profile: VerticalProfileDto): VerticalDraft {
  return {
    displayName: profile.displayName,
    description: profile.description,
    enabled: profile.enabled,
    comingSoon: profile.comingSoon,
    defaultCancellationPolicy: profile.defaultCancellationPolicy,
    capabilities: { ...profile.capabilities },
    labels: { ...(profile.labels ?? {}) },
    programCodes: [...(profile.effectiveProgramCodes ?? [])],
    defaultPinnedApps: [...(profile.defaultPinnedApps ?? [])],
    menuSections: (profile.menuSections ?? []).map((s) => ({
      ...s,
      visible: s.visible ?? true,
      items: (s.items ?? []).map((it) => ({
        ...it,
        visible: it.visible ?? true,
        defaultExpanded: it.defaultExpanded ?? false,
        children: (it.children ?? []).map((ch) => ({
          ...ch,
          visible: ch.visible ?? true,
        })),
      })),
    })),
  };
}

export function VerticalsPage() {
  const { isSuperAdmin } = useAuth();
  const [verticals, setVerticals] = useState<VerticalProfileDto[]>([]);
  const [programsCatalog, setProgramsCatalog] = useState<SystemProgramDto[]>([]);
  const [selectedCode, setSelectedCode] = useState<string>('RESTAURANT');
  const [draft, setDraft] = useState<VerticalDraft | null>(null);
  const [programSearch, setProgramSearch] = useState('');
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [resetting, setResetting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const loadVerticals = useCallback(async (keepCode?: string) => {
    setLoading(true);
    setError(null);
    try {
      const [list, programs] = await Promise.all([
        verticalsApi.listAll(),
        programsApi.listAll().catch(() => [] as SystemProgramDto[]),
      ]);
      setVerticals(list);
      setProgramsCatalog(programs);
      const target =
        list.find((v) => v.code === (keepCode ?? selectedCode)) ?? list[0] ?? null;
      if (target) {
        setSelectedCode(target.code);
        setDraft(cloneDraftFromProfile(target));
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudieron cargar los rubros de negocio.');
    } finally {
      setLoading(false);
    }
  }, [selectedCode]);

  useEffect(() => {
    void loadVerticals();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  const selectedProfile = useMemo(
    () => verticals.find((v) => v.code === selectedCode) ?? null,
    [verticals, selectedCode],
  );

  const programsByModule = useMemo(() => {
    const q = programSearch.trim().toLowerCase();
    const map = new Map<string, SystemProgramDto[]>();
    for (const p of programsCatalog) {
      if (
        q &&
        !p.defaultLabel.toLowerCase().includes(q) &&
        !p.code.toLowerCase().includes(q) &&
        !p.module.toLowerCase().includes(q)
      ) {
        continue;
      }
      const list = map.get(p.module) ?? [];
      list.push(p);
      map.set(p.module, list);
    }
    return Array.from(map.entries());
  }, [programsCatalog, programSearch]);

  const handleSelectVertical = (profile: VerticalProfileDto) => {
    setSelectedCode(profile.code);
    setDraft(cloneDraftFromProfile(profile));
    setError(null);
    setFeedback(null);
  };

  const updateMenuSections = (updater: (prev: VerticalMenuSectionDto[]) => VerticalMenuSectionDto[]) => {
    setDraft((prev) => (prev ? { ...prev, menuSections: updater(prev.menuSections) } : prev));
  };

  const toggleProgram = (code: string) => {
    setDraft((prev) => {
      if (!prev) return prev;
      const exists = prev.programCodes.includes(code);
      return {
        ...prev,
        programCodes: exists
          ? prev.programCodes.filter((c) => c !== code)
          : [...prev.programCodes, code],
      };
    });
  };

  const handleTogglePinApp = (appId: string) => {
    setDraft((prev) =>
      prev ? { ...prev, defaultPinnedApps: togglePinnedAppId(prev.defaultPinnedApps, appId) } : prev,
    );
  };

  const handleMovePinApp = (index: number, delta: -1 | 1) => {
    setDraft((prev) =>
      prev
        ? { ...prev, defaultPinnedApps: movePinnedAppId(prev.defaultPinnedApps, index, delta) }
        : prev,
    );
  };

  const routedAppsById = useMemo(() => {
    const map = new Map<string, { id: string; label: string }>();
    if (!draft) return map;
    for (const sec of draft.menuSections) {
      for (const it of sec.items) {
        if (it.route) {
          map.set(it.id, { id: it.id, label: it.label });
        } else {
          for (const ch of it.children ?? []) {
            if (ch.route) {
              map.set(ch.id, { id: ch.id, label: ch.label });
            }
          }
        }
      }
    }
    return map;
  }, [draft]);

  const handleSave = async () => {
    if (!draft || !selectedProfile) return;
    setSaving(true);
    setError(null);
    setFeedback(null);
    try {
      const savedPrograms = await verticalsApi.updatePrograms(
        selectedProfile.code,
        draft.programCodes,
      );
      const payload: UpdateVerticalProfileRequest = {
        displayName: draft.displayName.trim(),
        description: draft.description.trim(),
        enabled: draft.enabled,
        comingSoon: draft.comingSoon,
        defaultCancellationPolicy: draft.defaultCancellationPolicy,
        capabilities: draft.capabilities,
        labels: draft.labels,
        menuSections: draft.menuSections,
        defaultPinnedApps: draft.defaultPinnedApps,
      };
      const updated = await verticalsApi.update(selectedProfile.code, payload);
      const merged: VerticalProfileDto = {
        ...updated,
        effectiveProgramCodes: savedPrograms.length > 0 ? savedPrograms : updated.effectiveProgramCodes,
      };
      setVerticals((prev) => prev.map((v) => (v.code === merged.code ? merged : v)));
      setDraft(cloneDraftFromProfile(merged));
      setFeedback(`Plantilla de programas y menú dinámico de "${merged.displayName}" guardados correctamente.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo guardar la configuración del rubro.');
    } finally {
      setSaving(false);
    }
  };

  const handleResetMenu = async () => {
    if (!selectedProfile) return;
    setResetting(true);
    setError(null);
    setFeedback(null);
    try {
      const reset = await verticalsApi.resetMenu(selectedProfile.code);
      setVerticals((prev) => prev.map((v) => (v.code === reset.code ? reset : v)));
      setDraft(cloneDraftFromProfile(reset));
      setFeedback(`Menú por defecto restaurado para "${reset.displayName}".`);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo restaurar el menú por defecto.');
    } finally {
      setResetting(false);
    }
  };

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Gestión de Rubros, Hub Aplicaciones y Navegación</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
            Personaliza la plantilla de programas, categorías de /apps, pestañas de módulos y accesos fijados por defecto en el sidebar.
          </p>
        </div>

        {draft && selectedProfile && isSuperAdmin && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={handleResetMenu}
              disabled={resetting || saving}
              className="btn-secondary"
            >
              <RotateCcw className="h-4 w-4" />
              {resetting ? 'Restaurando...' : 'Restaurar Menú por Defecto'}
            </button>
            <button
              type="button"
              onClick={handleSave}
              disabled={saving || resetting}
              className="btn-primary"
            >
              <Save className="h-4 w-4" />
              {saving ? 'Guardando...' : 'Guardar Cambios'}
            </button>
          </div>
        )}
      </div>

      {!isSuperAdmin && (
        <AlertBanner
          tone="info"
          title="Modo solo lectura (PLATFORM_OPERATOR)"
          message="Puedes inspeccionar la configuración, programas y estructura de menús por rubro. Solo SUPERADMIN puede guardar modificaciones."
        />
      )}

      {error && <AlertBanner tone="error" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {loading ? (
        <div className="text-sm text-slate-500">Cargando rubros de negocio...</div>
      ) : (
        <>
          {/* Selector de Rubros */}
          <div className="grid grid-cols-1 md:grid-cols-3 gap-4">
            {verticals.map((v) => {
              const active = v.code === selectedCode;
              const badgeValue = v.comingSoon ? 'COMING_SOON' : v.enabled ? 'ACTIVE' : 'SUSPENDED';
              const badgeLabel = v.comingSoon ? 'Próximamente' : v.enabled ? 'Activo' : 'Deshabilitado';
              return (
                <button
                  key={v.code}
                  type="button"
                  onClick={() => handleSelectVertical(v)}
                  className={`text-left card p-4 transition-all border-2 ${
                    active
                      ? 'border-primary ring-2 ring-primary/20'
                      : 'border-transparent hover:border-slate-300 dark:hover:border-slate-700'
                  }`}
                >
                  <div className="flex items-center justify-between gap-2">
                    <span className="inline-flex items-center gap-1.5 text-xs font-mono font-bold text-primary dark:text-indigo-300">
                      <Layers className="h-3.5 w-3.5" />
                      {v.code}
                    </span>
                    <StatusBadge value={badgeValue} customLabel={badgeLabel} />
                  </div>
                  <p className="text-base font-bold text-slate-900 mt-2">{v.displayName}</p>
                  <p className="text-xs text-slate-500 mt-1 line-clamp-2">{v.description}</p>
                </button>
              );
            })}
          </div>

          {draft && selectedProfile && (
            <div className="grid grid-cols-1 xl:grid-cols-12 gap-6 items-start">
              {/* Columna Izquierda: Metadatos, Programas de Plantilla y Vista Previa */}
              <div className="xl:col-span-4 space-y-5">
                <Card>
                  <h2 className="text-base font-bold text-slate-900 mb-4">
                    Perfil del Rubro · {selectedProfile.code}
                  </h2>
                  <div className="space-y-4">
                    <div>
                      <label htmlFor="vert-display-name" className="label-text">
                        Nombre Visible
                      </label>
                      <input
                        id="vert-display-name"
                        className="input-field"
                        disabled={!isSuperAdmin}
                        value={draft.displayName}
                        onChange={(e) =>
                          setDraft((prev) => (prev ? { ...prev, displayName: e.target.value } : prev))
                        }
                      />
                    </div>

                    <div>
                      <label htmlFor="vert-description" className="label-text">
                        Descripción Pública (Onboarding)
                      </label>
                      <textarea
                        id="vert-description"
                        rows={3}
                        className="input-field"
                        disabled={!isSuperAdmin}
                        value={draft.description}
                        onChange={(e) =>
                          setDraft((prev) => (prev ? { ...prev, description: e.target.value } : prev))
                        }
                      />
                    </div>

                    <div className="grid grid-cols-2 gap-3">
                      <label className="flex items-center gap-2 text-xs font-semibold text-slate-700 dark:text-slate-200 cursor-pointer">
                        <input
                          type="checkbox"
                          disabled={!isSuperAdmin}
                          checked={draft.enabled}
                          onChange={(e) =>
                            setDraft((prev) =>
                              prev
                                ? {
                                    ...prev,
                                    enabled: e.target.checked,
                                    comingSoon: e.target.checked ? false : prev.comingSoon,
                                  }
                                : prev,
                            )
                          }
                        />
                        Habilitado en Onboarding
                      </label>

                      <label className="flex items-center gap-2 text-xs font-semibold text-slate-700 dark:text-slate-200 cursor-pointer">
                        <input
                          type="checkbox"
                          disabled={!isSuperAdmin}
                          checked={draft.comingSoon}
                          onChange={(e) =>
                            setDraft((prev) =>
                              prev
                                ? {
                                    ...prev,
                                    comingSoon: e.target.checked,
                                    enabled: e.target.checked ? false : prev.enabled,
                                  }
                                : prev,
                            )
                          }
                        />
                        Marcar Próximamente
                      </label>
                    </div>

                    <div>
                      <label htmlFor="vert-cancel-policy" className="label-text">
                        Política de Anulación POS por Defecto
                      </label>
                      <select
                        id="vert-cancel-policy"
                        className="input-field"
                        disabled={!isSuperAdmin}
                        value={draft.defaultCancellationPolicy}
                        onChange={(e) =>
                          setDraft((prev) =>
                            prev ? { ...prev, defaultCancellationPolicy: e.target.value } : prev,
                          )
                        }
                      >
                        <option value="KITCHEN_PREP_CHECK">KITCHEN_PREP_CHECK (Preparación / Elaborados)</option>
                        <option value="RESTOCK_OR_DAMAGE">RESTOCK_OR_DAMAGE (Devolución/Stock)</option>
                        <option value="NO_PHYSICAL_IMPACT">NO_PHYSICAL_IMPACT (Servicios/Planes)</option>
                      </select>
                    </div>

                    <div className="pt-2 border-t border-slate-200 dark:border-slate-700 space-y-2.5">
                      <div className="flex items-center justify-between gap-2">
                        <p className="text-xs font-bold uppercase tracking-wider text-slate-500">
                          Programas Incluidos en la Plantilla
                        </p>
                        <span className="text-[11px] font-mono text-slate-400">
                          {draft.programCodes.length} activos
                        </span>
                      </div>

                      <div className="relative">
                        <Search className="h-3.5 w-3.5 text-slate-400 absolute left-2.5 top-1/2 -translate-y-1/2 pointer-events-none" />
                        <input
                          type="search"
                          aria-label="Buscar programa en la plantilla"
                          placeholder="Filtrar programas..."
                          className="input-field pl-8 py-1 text-xs"
                          value={programSearch}
                          onChange={(e) => setProgramSearch(e.target.value)}
                        />
                      </div>

                      <div className="max-h-72 overflow-y-auto space-y-3 pr-1">
                        {programsByModule.map(([mod, progs]) => (
                          <div key={mod} className="space-y-1">
                            <p className="text-[10px] font-bold uppercase tracking-wider text-slate-400 px-1">
                              {mod}
                            </p>
                            {progs.map((prog) => (
                              <label
                                key={prog.code}
                                className="flex items-center justify-between gap-2 text-xs text-slate-700 dark:text-slate-200 py-1 px-2 rounded hover:bg-slate-50 dark:hover:bg-slate-800/60 cursor-pointer"
                              >
                                <span className="truncate">{prog.defaultLabel}</span>
                                <input
                                  type="checkbox"
                                  aria-label={`Programa ${prog.code}`}
                                  disabled={!isSuperAdmin}
                                  checked={draft.programCodes.includes(prog.code)}
                                  onChange={() => toggleProgram(prog.code)}
                                />
                              </label>
                            ))}
                          </div>
                        ))}
                      </div>
                    </div>
                  </div>
                </Card>

                {/* Accesos Fijados por Defecto */}
                <Card>
                  <div className="flex items-center justify-between gap-2 mb-3">
                    <h2 className="text-base font-bold text-slate-900 inline-flex items-center gap-1.5">
                      <Pin className="h-4 w-4 text-amber-500" />
                      Accesos Fijados por Defecto
                    </h2>
                    <span className="text-[11px] font-mono text-slate-400">
                      {draft.defaultPinnedApps.length} / 12
                    </span>
                  </div>
                  <p className="text-xs text-slate-500 mb-3">
                    Apps que aparecen fijas en el sidebar cuando un usuario aún no personaliza su barra.
                  </p>
                  <div className="space-y-1.5">
                    {draft.defaultPinnedApps.length === 0 ? (
                      <p className="text-xs italic text-slate-400">
                        Sin accesos fijados por defecto. Usa el botón de chincheta en las apps del constructor.
                      </p>
                    ) : (
                      draft.defaultPinnedApps.map((appId, idx) => {
                        const info = routedAppsById.get(appId);
                        return (
                          <div
                            key={appId}
                            className="flex items-center justify-between gap-2 rounded border border-slate-200 dark:border-slate-700 px-2.5 py-1.5 text-xs"
                          >
                            <span className="truncate font-medium text-slate-800 dark:text-slate-100">
                              {info?.label ?? appId}
                              <span className="ml-1.5 font-mono text-[10px] text-slate-400">{appId}</span>
                            </span>
                            {isSuperAdmin && (
                              <div className="flex items-center gap-1 shrink-0">
                                <button
                                  type="button"
                                  aria-label={`Subir acceso fijado ${appId}`}
                                  disabled={idx === 0}
                                  onClick={() => handleMovePinApp(idx, -1)}
                                  className="btn-secondary px-1.5 py-1"
                                >
                                  <ArrowUp className="h-3 w-3" />
                                </button>
                                <button
                                  type="button"
                                  aria-label={`Bajar acceso fijado ${appId}`}
                                  disabled={idx === draft.defaultPinnedApps.length - 1}
                                  onClick={() => handleMovePinApp(idx, 1)}
                                  className="btn-secondary px-1.5 py-1"
                                >
                                  <ArrowDown className="h-3 w-3" />
                                </button>
                                <button
                                  type="button"
                                  aria-label={`Quitar acceso fijado ${appId}`}
                                  onClick={() => handleTogglePinApp(appId)}
                                  className="btn-secondary px-1.5 py-1 text-rose-600"
                                >
                                  <X className="h-3 w-3" />
                                </button>
                              </div>
                            )}
                          </div>
                        );
                      })
                    )}
                  </div>
                </Card>

                {/* Vista Previa Hub + Sidebar ERP */}
                <Card>
                  <h2 className="text-base font-bold text-slate-900 mb-3">Vista Previa ERP (/apps y Sidebar)</h2>
                  <MenuSidebarPreview
                    sections={draft.menuSections}
                    defaultPinnedApps={draft.defaultPinnedApps}
                  />
                </Card>
              </div>

              {/* Columna Derecha: Constructor Hub /apps + Pestañas */}
              <div className="xl:col-span-8 space-y-4">
                <Card>
                  <MenuBuilderEditor
                    sections={draft.menuSections}
                    onChange={updateMenuSections}
                    availablePrograms={programsCatalog}
                    defaultPinnedApps={draft.defaultPinnedApps}
                    onTogglePinApp={isSuperAdmin ? handleTogglePinApp : undefined}
                    readOnly={!isSuperAdmin}
                    searchAriaLabel="Buscar en el menú del rubro"
                  />
                </Card>
              </div>
            </div>
          )}
        </>
      )}
    </div>
  );
}
