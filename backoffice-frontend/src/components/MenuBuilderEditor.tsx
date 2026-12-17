import { useMemo, useState } from 'react';
import {
  ArrowDown,
  ArrowUp,
  CornerLeftUp,
  ExternalLink,
  Eye,
  EyeOff,
  LayoutGrid,
  Pin,
  PinOff,
  Plus,
  Search,
  Trash2,
} from 'lucide-react';
import type {
  SystemProgramDto,
  VerticalMenuChildDto,
  VerticalMenuItemDto,
  VerticalMenuSectionDto,
} from '../types/api';
import {
  ERP_SCREEN_PRESETS,
  collectAllMenuIds,
  demoteItemToGroup,
  deriveHubPreviewModel,
  generateUniqueMenuId,
  isTabModuleRoute,
  moveChildToAnotherGroup,
  moveChildWithinGroup,
  moveItemToAnotherSection,
  moveItemWithinSection,
  moveSectionInMenu,
  promoteChildToLevel1,
  type ErpScreenPreset,
} from '../utils/menuBuilder';
import { Modal } from './Modal';
import { SvgGlyph, SvgIconPicker } from './SvgIconPicker';

interface MenuBuilderEditorProps {
  sections: VerticalMenuSectionDto[];
  onChange: (updater: (prev: VerticalMenuSectionDto[]) => VerticalMenuSectionDto[]) => void;
  availablePrograms?: SystemProgramDto[];
  defaultPinnedApps?: string[];
  onTogglePinApp?: (appId: string) => void;
  readOnly?: boolean;
  searchAriaLabel?: string;
}

export function MenuSidebarPreview({
  sections,
  defaultPinnedApps,
}: {
  sections: VerticalMenuSectionDto[];
  defaultPinnedApps?: string[];
}) {
  const { pinnedApps, hubSections } = deriveHubPreviewModel(sections, defaultPinnedApps);

  return (
    <div className="space-y-3 text-xs">
      {/* Sidebar 1 Nivel */}
      <div className="rounded-lg bg-slate-900 text-slate-200 p-3 space-y-2.5">
        <div className="flex items-center justify-between text-[10px] uppercase tracking-wider font-bold text-slate-400">
          <span>Sidebar Fijado (1 Nivel)</span>
          <span className="font-mono text-indigo-300">{pinnedApps.length} fijados</span>
        </div>

        <div className="flex items-center gap-2 rounded-md bg-primary/25 border border-primary/40 px-2.5 py-1.5 text-white font-semibold">
          <LayoutGrid className="h-3.5 w-3.5 shrink-0" />
          <span>⊞ Aplicaciones</span>
        </div>

        <div className="rounded border border-dashed border-slate-700 px-2 py-1 text-[10px] text-slate-400">
          En uso ahora · <span className="text-slate-300 italic">(app temporal abierta)</span>
        </div>

        <div className="space-y-1 pt-1">
          <p className="text-[10px] uppercase tracking-wider font-bold text-slate-400 px-1">
            Accesos Fijados
          </p>
          {pinnedApps.length === 0 ? (
            <p className="text-[11px] italic text-slate-500 px-1">
              Sin accesos fijados por defecto (se mostrarán desde /apps).
            </p>
          ) : (
            pinnedApps.map((app) => (
              <div
                key={app.id}
                className="flex items-center justify-between gap-2 rounded px-2 py-1.5 bg-slate-800/80"
              >
                <span className="inline-flex items-center gap-1.5 font-medium truncate">
                  <SvgGlyph name={app.icon} className="h-3.5 w-3.5 text-slate-300 shrink-0" />
                  <span className="truncate">{app.label}</span>
                </span>
                <Pin className="h-3 w-3 text-amber-400 shrink-0" />
              </div>
            ))
          )}
        </div>
      </div>

      {/* Hub Aplicaciones (/apps) */}
      <div className="rounded-lg border border-slate-200 dark:border-slate-700 bg-slate-50 dark:bg-slate-900/50 p-3 space-y-2.5">
        <div className="flex items-center justify-between text-[10px] uppercase tracking-wider font-bold text-slate-500">
          <span>Hub Aplicaciones (/apps)</span>
          <span className="font-mono">{hubSections.length} categorías</span>
        </div>

        {hubSections.map((sec) => (
          <div key={sec.id} className="space-y-1.5">
            <p className="text-[10px] font-bold uppercase tracking-wider text-slate-400">
              {sec.caption}
            </p>
            <div className="grid grid-cols-2 gap-1.5">
              {sec.items.map((app) => (
                <div
                  key={app.id}
                  className="rounded border border-slate-200 dark:border-slate-700 bg-white dark:bg-slate-900 p-1.5 flex items-center justify-between gap-1.5"
                >
                  <span className="inline-flex items-center gap-1.5 min-w-0">
                    <SvgGlyph name={app.icon} className="h-3.5 w-3.5 text-primary shrink-0" />
                    <span className="truncate font-medium text-slate-800 dark:text-slate-100 text-[11px]">
                      {app.label}
                    </span>
                  </span>
                  <span className="inline-flex items-center gap-1 shrink-0">
                    {app.tabsCount > 0 && (
                      <span className="text-[9px] font-mono px-1 py-0.5 rounded bg-indigo-50 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300">
                        {app.tabsCount}p
                      </span>
                    )}
                    {app.isPinned && <Pin className="h-2.5 w-2.5 text-amber-500" />}
                  </span>
                </div>
              ))}
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

export function MenuBuilderEditor({
  sections,
  onChange,
  availablePrograms,
  defaultPinnedApps,
  onTogglePinApp,
  readOnly = false,
  searchAriaLabel = 'Buscar en el menú del rubro',
}: MenuBuilderEditorProps) {
  const canEdit = !readOnly;
  const [pickerTarget, setPickerTarget] = useState<{
    sectionIndex: number;
    itemIndex?: number;
  } | null>(null);
  const [menuSearch, setMenuSearch] = useState('');
  const [screenSearch, setScreenSearch] = useState('');
  const [customLabel, setCustomLabel] = useState('');
  const [customRoute, setCustomRoute] = useState('');
  const [customProgramCode, setCustomProgramCode] = useState('');

  const allGroups = useMemo(() => {
    const groups: Array<{ sectionIndex: number; itemIndex: number; id: string; label: string }> = [];
    sections.forEach((sec, sIdx) => {
      sec.items.forEach((it, iIdx) => {
        if (isTabModuleRoute(it.route) || !it.route || (it.children && it.children.length > 0)) {
          groups.push({ sectionIndex: sIdx, itemIndex: iIdx, id: it.id, label: it.label });
        }
      });
    });
    return groups;
  }, [sections]);

  const pickerPresets: ErpScreenPreset[] = useMemo(() => {
    if (availablePrograms && availablePrograms.length > 0) {
      return availablePrograms
        .filter((p) => p.active)
        .map((p) => ({
          id: p.code.toLowerCase().replace(/_/g, '-'),
          label: p.defaultLabel,
          shortLabel: p.defaultShortLabel,
          icon: p.defaultIcon || 'list',
          route: p.routePath,
          queryParams: p.queryParams ?? {},
          testId: p.testId || `nav-${p.code.toLowerCase().replace(/_/g, '-')}`,
          exactRoute: p.exactRoute,
          permissions: p.permissions ?? [],
          programCode: p.code,
        }));
    }
    return ERP_SCREEN_PRESETS;
  }, [availablePrograms]);

  const handleAddSection = () => {
    onChange((prev) => {
      const ids = collectAllMenuIds(prev);
      const id = generateUniqueMenuId('section', ids);
      return [
        ...prev,
        {
          id,
          caption: 'Nueva Categoría',
          visible: true,
          items: [],
        },
      ];
    });
  };

  const handleInsertScreenPreset = (preset: ErpScreenPreset) => {
    if (!pickerTarget) return;
    const { sectionIndex, itemIndex } = pickerTarget;

    onChange((prev) => {
      const ids = collectAllMenuIds(prev);
      const id = ids.has(preset.id) ? generateUniqueMenuId(preset.id, ids) : preset.id;

      if (itemIndex === undefined) {
        const newItem: VerticalMenuItemDto = {
          id,
          label: preset.label,
          shortLabel: preset.shortLabel,
          icon: preset.icon,
          route: preset.route,
          queryParams: preset.queryParams ?? {},
          testId: preset.testId,
          exactRoute: preset.exactRoute ?? false,
          defaultExpanded: false,
          visible: true,
          requiredCapability: preset.requiredCapability ?? null,
          permissions: preset.permissions ?? [],
          anyPermissions: preset.anyPermissions ?? [],
          roles: preset.roles ?? [],
          programCode: preset.programCode ?? null,
          children: [],
        };
        return prev.map((sec, sIdx) =>
          sIdx === sectionIndex ? { ...sec, items: [...sec.items, newItem] } : sec,
        );
      }

      const newChild: VerticalMenuChildDto = {
        id,
        label: preset.label,
        route: preset.route,
        queryParams: preset.queryParams ?? {},
        testId: preset.testId,
        exactRoute: preset.exactRoute ?? false,
        visible: true,
        requiredCapability: preset.requiredCapability ?? null,
        permissions: preset.permissions ?? [],
        anyPermissions: preset.anyPermissions ?? [],
        roles: preset.roles ?? [],
        programCode: preset.programCode ?? null,
      };
      return prev.map((sec, sIdx) =>
        sIdx === sectionIndex
          ? {
              ...sec,
              items: sec.items.map((it, iIdx) =>
                iIdx === itemIndex ? { ...it, children: [...(it.children ?? []), newChild] } : it,
              ),
            }
          : sec,
      );
    });

    setPickerTarget(null);
    setScreenSearch('');
  };

  const handleInsertCustomRoute = () => {
    const cleanLabel = customLabel.trim();
    const cleanRoute = customRoute.trim();
    if (!cleanLabel || !cleanRoute.startsWith('/')) return;

    const slug = cleanLabel
      .toLowerCase()
      .replace(/[^a-z0-9]+/g, '-')
      .replace(/^-|-$/g, '') || 'custom';

    handleInsertScreenPreset({
      id: slug,
      label: cleanLabel,
      shortLabel: cleanLabel.split(/\s+/)[0].slice(0, 14),
      icon: 'list',
      route: cleanRoute,
      testId: `nav-${slug}`,
      programCode: customProgramCode || undefined,
    });
    setCustomLabel('');
    setCustomRoute('');
    setCustomProgramCode('');
  };

  return (
    <div>
      <div className="flex flex-wrap items-center justify-between gap-3 mb-4">
        <div>
          <h2 className="text-base font-bold text-slate-900">
            Estructura del Hub Aplicaciones y Pestañas de Módulos
          </h2>
          <p className="text-xs text-slate-500 mt-0.5">
            Categorías de /apps → Aplicaciones (Nivel 1) → Pestañas internas (?tab= en Catálogo, Inventario y Empresa).
          </p>
        </div>
        {canEdit && (
          <button type="button" onClick={handleAddSection} className="btn-secondary text-xs">
            <Plus className="h-3.5 w-3.5" />
            Nueva Categoría
          </button>
        )}
      </div>

      <div className="relative mb-4">
        <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
        <input
          type="search"
          aria-label={searchAriaLabel}
          placeholder="Buscar sección, grupo, sub-ítem o ruta (ej. clientes, pos, /catalog)..."
          className="input-field pl-9"
          value={menuSearch}
          onChange={(e) => setMenuSearch(e.target.value)}
        />
      </div>

      <div className="space-y-5">
        {sections.map((section, sIdx) => {
          const q = menuSearch.trim().toLowerCase();
          const sectionCaptionMatches = !q || section.caption.toLowerCase().includes(q);
          const matchingItems = section.items.filter((it) => {
            if (!q) return true;
            if (it.label.toLowerCase().includes(q)) return true;
            if (it.route && it.route.toLowerCase().includes(q)) return true;
            if (it.programCode && it.programCode.toLowerCase().includes(q)) return true;
            return (it.children ?? []).some(
              (c) =>
                c.label.toLowerCase().includes(q) ||
                c.route.toLowerCase().includes(q) ||
                (c.programCode && c.programCode.toLowerCase().includes(q)),
            );
          });

          if (q && !sectionCaptionMatches && matchingItems.length === 0) {
            return null;
          }

          return (
            <div
              key={section.id}
              data-testid={`menu-section-${section.id}`}
              className={`rounded-xl border p-4 space-y-3 ${
                section.visible === false
                  ? 'border-dashed border-slate-300 bg-slate-50/70 opacity-75 dark:border-slate-700 dark:bg-slate-900/40'
                  : 'border-slate-200 dark:border-slate-700'
              }`}
            >
              {/* Encabezado de Sección */}
              <div className="flex flex-wrap items-center justify-between gap-2 pb-2 border-b border-slate-200 dark:border-slate-700">
                <div className="flex items-center gap-2 flex-1 min-w-[200px]">
                  <span className="text-[11px] font-mono uppercase font-bold px-2 py-0.5 rounded bg-slate-200/80 text-slate-700 dark:bg-slate-800 dark:text-slate-300">
                    Sección
                  </span>
                  <input
                    aria-label={`Título de sección ${section.id}`}
                    className="input-field py-1.5 text-sm font-semibold max-w-xs"
                    disabled={!canEdit}
                    value={section.caption}
                    onChange={(e) =>
                      onChange((prev) =>
                        prev.map((s, idx) =>
                          idx === sIdx ? { ...s, caption: e.target.value } : s,
                        ),
                      )
                    }
                  />
                </div>

                {canEdit && (
                  <div className="flex flex-wrap items-center gap-1.5">
                    <button
                      type="button"
                      title="Subir sección"
                      aria-label={`Subir sección ${section.caption}`}
                      disabled={sIdx === 0}
                      onClick={() => onChange((prev) => moveSectionInMenu(prev, sIdx, -1))}
                      className="btn-secondary px-2 py-1.5 text-xs"
                    >
                      <ArrowUp className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      title="Bajar sección"
                      aria-label={`Bajar sección ${section.caption}`}
                      disabled={sIdx === sections.length - 1}
                      onClick={() => onChange((prev) => moveSectionInMenu(prev, sIdx, 1))}
                      className="btn-secondary px-2 py-1.5 text-xs"
                    >
                      <ArrowDown className="h-3.5 w-3.5" />
                    </button>
                    <button
                      type="button"
                      title={section.visible === false ? 'Mostrar sección' : 'Ocultar sección'}
                      aria-label={`Visibilidad de sección ${section.caption}`}
                      onClick={() =>
                        onChange((prev) =>
                          prev.map((s, idx) =>
                            idx === sIdx ? { ...s, visible: s.visible === false } : s,
                          ),
                        )
                      }
                      className="btn-secondary px-2 py-1.5 text-xs"
                    >
                      {section.visible === false ? (
                        <EyeOff className="h-3.5 w-3.5 text-amber-500" />
                      ) : (
                        <Eye className="h-3.5 w-3.5 text-emerald-600" />
                      )}
                    </button>
                    <button
                      type="button"
                      onClick={() => setPickerTarget({ sectionIndex: sIdx })}
                      className="btn-secondary px-2.5 py-1.5 text-xs"
                    >
                      <Plus className="h-3.5 w-3.5" />
                      Aplicación
                    </button>
                    {section.items.length === 0 && sections.length > 1 && (
                      <button
                        type="button"
                        title="Eliminar sección vacía"
                        aria-label={`Eliminar sección ${section.caption}`}
                        onClick={() => onChange((prev) => prev.filter((_, idx) => idx !== sIdx))}
                        className="btn-secondary px-2 py-1.5 text-xs text-rose-600"
                      >
                        <Trash2 className="h-3.5 w-3.5" />
                      </button>
                    )}
                  </div>
                )}
              </div>

              {/* Ítems / Grupos Nivel 1 */}
              <div className="space-y-3">
                {section.items.length === 0 && (
                  <p className="text-xs italic text-slate-400 py-2">
                    Sin grupos ni accesos en esta sección. Agrega un grupo o pantalla.
                  </p>
                )}

                {section.items.map((item, iIdx) => {
                  if (q && !sectionCaptionMatches && !matchingItems.some((m) => m.id === item.id)) {
                    return null;
                  }
                  const children = item.children ?? [];
                  const isContainerGroup = isTabModuleRoute(item.route) || !item.route || children.length > 0;
                  const isPinned = Boolean(defaultPinnedApps?.includes(item.id));
                  const targetGroupsForDemote = allGroups.filter(
                    (g) => !(g.sectionIndex === sIdx && g.itemIndex === iIdx),
                  );

                  return (
                    <div
                      key={item.id}
                      data-testid={`menu-item-${item.id}`}
                      className={`rounded-lg border p-3 space-y-2.5 ${
                        item.visible === false
                          ? 'border-dashed border-slate-300 bg-slate-100/60 opacity-75 dark:border-slate-700 dark:bg-slate-800/40'
                          : 'border-slate-200 bg-slate-50/70 dark:border-slate-700 dark:bg-slate-800/40'
                      }`}
                    >
                      <div className="flex flex-wrap items-center gap-2">
                        <span
                          className={`text-[10px] font-bold uppercase px-2 py-0.5 rounded ${
                            isContainerGroup
                              ? 'bg-indigo-100 text-indigo-700 dark:bg-indigo-900/40 dark:text-indigo-300'
                              : 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300'
                          }`}
                        >
                          {isContainerGroup ? 'Módulo (Pestañas)' : 'Aplicación'}
                        </span>

                        <input
                          aria-label={`Título de grupo ${item.id}`}
                          className="input-field py-1 text-sm font-medium flex-1 min-w-[160px]"
                          disabled={!canEdit}
                          value={item.label}
                          onChange={(e) =>
                            onChange((prev) =>
                              prev.map((sec, s2) =>
                                s2 === sIdx
                                  ? {
                                      ...sec,
                                      items: sec.items.map((it, i2) =>
                                        i2 === iIdx ? { ...it, label: e.target.value } : it,
                                      ),
                                    }
                                  : sec,
                              ),
                            )
                          }
                        />

                        <input
                          aria-label={`Etiqueta Mini-Rail ${item.id}`}
                          placeholder="Mini-Rail"
                          title="Etiqueta corta cuando el menú lateral está colapsado"
                          className="input-field py-1 text-xs w-28"
                          disabled={!canEdit}
                          value={item.shortLabel ?? ''}
                          onChange={(e) =>
                            onChange((prev) =>
                              prev.map((sec, s2) =>
                                s2 === sIdx
                                  ? {
                                      ...sec,
                                      items: sec.items.map((it, i2) =>
                                        i2 === iIdx ? { ...it, shortLabel: e.target.value } : it,
                                      ),
                                    }
                                  : sec,
                              ),
                            )
                          }
                        />

                        {/* Input de texto libre + selector visual local para icono SVG exclusivamente para Nivel 1 */}
                        <div className="inline-flex items-center gap-1.5">
                          <SvgIconPicker
                            ariaLabel={`Icono de ${item.id}`}
                            value={item.icon}
                            disabled={!canEdit}
                            onChange={(nextIcon) =>
                              onChange((prev) =>
                                prev.map((sec, s2) =>
                                  s2 === sIdx
                                    ? {
                                        ...sec,
                                        items: sec.items.map((it, i2) =>
                                          i2 === iIdx ? { ...it, icon: nextIcon } : it,
                                        ),
                                      }
                                    : sec,
                                ),
                              )
                            }
                          />
                          <a
                            href="https://icon-sets.iconify.design/solar/"
                            target="_blank"
                            rel="noopener noreferrer"
                            title="Ver catálogo Solar Icons en Iconify"
                            className="inline-flex items-center gap-1 px-2 py-1 rounded border border-slate-200 dark:border-slate-700 text-[11px] font-medium text-slate-600 dark:text-slate-300 hover:bg-slate-100 dark:hover:bg-slate-800 transition-colors shrink-0"
                          >
                            <ExternalLink className="h-3 w-3" />
                            Iconos
                          </a>
                        </div>
                      </div>

                      {/* Fila de controles Nivel 1 */}
                      <div className="flex flex-wrap items-center justify-between gap-2 text-xs">
                        <div className="flex flex-wrap items-center gap-2 text-slate-500">
                          {item.route && (
                            <span className="font-mono bg-white dark:bg-slate-900 border border-slate-200 dark:border-slate-700 px-2 py-0.5 rounded">
                              {item.route}
                            </span>
                          )}
                          {item.programCode && (
                            <span className="font-mono text-[11px] bg-indigo-50 text-indigo-700 dark:bg-indigo-900/30 dark:text-indigo-300 px-1.5 py-0.5 rounded">
                              Prog: {item.programCode}
                            </span>
                          )}
                          {isPinned && (
                            <span className="inline-flex items-center gap-1 text-[11px] font-semibold bg-amber-100 text-amber-800 dark:bg-amber-900/40 dark:text-amber-200 px-2 py-0.5 rounded">
                              <Pin className="h-3 w-3" />
                              Fijada en Sidebar
                            </span>
                          )}
                        </div>

                        {canEdit && (
                          <div className="flex flex-wrap items-center gap-1.5">
                            {onTogglePinApp && item.route && (
                              <button
                                type="button"
                                title={isPinned ? 'Quitar de accesos fijados' : 'Fijar en sidebar por defecto'}
                                aria-label={isPinned ? `Desfijar ${item.id}` : `Fijar ${item.id}`}
                                onClick={() => onTogglePinApp(item.id)}
                                className={`btn-secondary px-2 py-1 text-xs ${
                                  isPinned ? 'border-amber-400 bg-amber-50 text-amber-800 dark:bg-amber-950/30 dark:text-amber-200' : ''
                                }`}
                              >
                                {isPinned ? <PinOff className="h-3 w-3" /> : <Pin className="h-3 w-3" />}
                              </button>
                            )}
                            <button
                              type="button"
                              title="Subir ítem"
                              aria-label={`Subir ${item.label}`}
                              disabled={iIdx === 0}
                              onClick={() =>
                                onChange((prev) => moveItemWithinSection(prev, sIdx, iIdx, -1))
                              }
                              className="btn-secondary px-2 py-1 text-xs"
                            >
                              <ArrowUp className="h-3 w-3" />
                            </button>
                            <button
                              type="button"
                              title="Bajar ítem"
                              aria-label={`Bajar ${item.label}`}
                              disabled={iIdx === section.items.length - 1}
                              onClick={() =>
                                onChange((prev) => moveItemWithinSection(prev, sIdx, iIdx, 1))
                              }
                              className="btn-secondary px-2 py-1 text-xs"
                            >
                              <ArrowDown className="h-3 w-3" />
                            </button>

                            <select
                              aria-label={`Mover ${item.id} a sección`}
                              className="input-field py-1 text-xs w-40"
                              value={String(sIdx)}
                              onChange={(e) =>
                                onChange((prev) =>
                                  moveItemToAnotherSection(prev, sIdx, iIdx, Number(e.target.value)),
                                )
                              }
                            >
                              {sections.map((targetSec, tIdx) => (
                                <option key={targetSec.id} value={String(tIdx)}>
                                  Sección: {targetSec.caption}
                                </option>
                              ))}
                            </select>

                            {!isContainerGroup && targetGroupsForDemote.length > 0 && (
                              <select
                                aria-label={`Meter ${item.id} dentro de grupo`}
                                className="input-field py-1 text-xs w-40"
                                value=""
                                onChange={(e) => {
                                  if (!e.target.value) return;
                                  const [gSIdx, gIIdx] = e.target.value.split(':').map(Number);
                                  onChange((prev) =>
                                    demoteItemToGroup(prev, sIdx, iIdx, gSIdx, gIIdx),
                                  );
                                }}
                              >
                                <option value="">Meter en grupo (N2)...</option>
                                {targetGroupsForDemote.map((g) => (
                                  <option
                                    key={`${g.sectionIndex}:${g.itemIndex}`}
                                    value={`${g.sectionIndex}:${g.itemIndex}`}
                                  >
                                    {g.label}
                                  </option>
                                ))}
                              </select>
                            )}

                            <button
                              type="button"
                              title={item.visible === false ? 'Mostrar ítem' : 'Ocultar ítem'}
                              aria-label={`Visibilidad de ${item.label}`}
                              onClick={() =>
                                onChange((prev) =>
                                  prev.map((sec, s2) =>
                                    s2 === sIdx
                                      ? {
                                          ...sec,
                                          items: sec.items.map((it, i2) =>
                                            i2 === iIdx ? { ...it, visible: it.visible === false } : it,
                                          ),
                                        }
                                      : sec,
                                  ),
                                )
                              }
                              className="btn-secondary px-2 py-1 text-xs"
                            >
                              {item.visible === false ? (
                                <EyeOff className="h-3 w-3 text-amber-500" />
                              ) : (
                                <Eye className="h-3 w-3 text-emerald-600" />
                              )}
                            </button>

                            {isContainerGroup && (
                              <button
                                type="button"
                                onClick={() =>
                                  setPickerTarget({ sectionIndex: sIdx, itemIndex: iIdx })
                                }
                                className="btn-secondary px-2 py-1 text-xs"
                              >
                                <Plus className="h-3 w-3" />
                                Pestaña
                              </button>
                            )}

                            {children.length === 0 && (
                              <button
                                type="button"
                                title="Quitar ítem del menú"
                                aria-label={`Quitar ${item.label}`}
                                onClick={() =>
                                  onChange((prev) =>
                                    prev.map((sec, s2) =>
                                      s2 === sIdx
                                        ? {
                                            ...sec,
                                            items: sec.items.filter((_, i2) => i2 !== iIdx),
                                          }
                                        : sec,
                                    ),
                                  )
                                }
                                className="btn-secondary px-2 py-1 text-xs text-rose-600"
                              >
                                <Trash2 className="h-3 w-3" />
                              </button>
                            )}
                          </div>
                        )}
                      </div>

                      {/* Sub-ítems Nivel 2 (sin selector de icono por diseño) */}
                      {children.length > 0 && (
                        <div className="ml-4 pl-3 border-l-2 border-indigo-200 dark:border-indigo-800 space-y-2 pt-1">
                          {children.map((child, cIdx) => {
                            const otherGroups = allGroups.filter(
                              (g) => !(g.sectionIndex === sIdx && g.itemIndex === iIdx),
                            );
                            return (
                              <div
                                key={child.id}
                                data-testid={`menu-child-${child.id}`}
                                className={`flex flex-wrap items-center justify-between gap-2 rounded-md border px-2.5 py-2 ${
                                  child.visible === false
                                    ? 'border-dashed border-slate-300 bg-slate-100/80 opacity-75 dark:border-slate-700 dark:bg-slate-900/40'
                                    : 'border-slate-200 bg-white dark:border-slate-700 dark:bg-slate-900'
                                }`}
                              >
                                <div className="flex flex-wrap items-center gap-2 flex-1 min-w-[200px]">
                                  <span className="text-[10px] font-bold uppercase px-1.5 py-0.5 rounded bg-slate-100 text-slate-600 dark:bg-slate-800 dark:text-slate-300">
                                    N2
                                  </span>
                                  <input
                                    aria-label={`Título sub-ítem ${child.id}`}
                                    className="input-field py-1 text-xs font-medium flex-1 min-w-[150px]"
                                    disabled={!canEdit}
                                    value={child.label}
                                    onChange={(e) =>
                                      onChange((prev) =>
                                        prev.map((sec, s2) =>
                                          s2 === sIdx
                                            ? {
                                                ...sec,
                                                items: sec.items.map((it, i2) =>
                                                  i2 === iIdx
                                                    ? {
                                                        ...it,
                                                        children: (it.children ?? []).map((ch, c2) =>
                                                          c2 === cIdx
                                                            ? { ...ch, label: e.target.value }
                                                            : ch,
                                                        ),
                                                      }
                                                    : it,
                                                ),
                                              }
                                            : sec,
                                        ),
                                      )
                                    }
                                  />
                                  <span className="text-[11px] font-mono text-slate-400">
                                    {child.route}
                                    {child.queryParams && Object.keys(child.queryParams).length > 0
                                      ? `?${new URLSearchParams(child.queryParams).toString()}`
                                      : ''}
                                  </span>
                                  {child.programCode && (
                                    <span className="font-mono text-[10px] bg-indigo-50 text-indigo-700 dark:bg-indigo-900/30 dark:text-indigo-300 px-1.5 py-0.5 rounded">
                                      {child.programCode}
                                    </span>
                                  )}
                                </div>

                                {canEdit && (
                                  <div className="flex flex-wrap items-center gap-1">
                                    <button
                                      type="button"
                                      title="Subir sub-ítem"
                                      aria-label={`Subir sub-ítem ${child.label}`}
                                      disabled={cIdx === 0}
                                      onClick={() =>
                                        onChange((prev) =>
                                          moveChildWithinGroup(prev, sIdx, iIdx, cIdx, -1),
                                        )
                                      }
                                      className="btn-secondary px-1.5 py-1 text-xs"
                                    >
                                      <ArrowUp className="h-3 w-3" />
                                    </button>
                                    <button
                                      type="button"
                                      title="Bajar sub-ítem"
                                      aria-label={`Bajar sub-ítem ${child.label}`}
                                      disabled={cIdx === children.length - 1}
                                      onClick={() =>
                                        onChange((prev) =>
                                          moveChildWithinGroup(prev, sIdx, iIdx, cIdx, 1),
                                        )
                                      }
                                      className="btn-secondary px-1.5 py-1 text-xs"
                                    >
                                      <ArrowDown className="h-3 w-3" />
                                    </button>
                                    <button
                                      type="button"
                                      title="Sacar a Nivel 1"
                                      aria-label={`Promover ${child.label} a Nivel 1`}
                                      onClick={() =>
                                        onChange((prev) =>
                                          promoteChildToLevel1(prev, sIdx, iIdx, cIdx),
                                        )
                                      }
                                      className="btn-secondary px-1.5 py-1 text-xs"
                                    >
                                      <CornerLeftUp className="h-3 w-3" />
                                    </button>

                                    {otherGroups.length > 0 && (
                                      <select
                                        aria-label={`Mover ${child.id} a otro grupo`}
                                        className="input-field py-0.5 text-[11px] w-32"
                                        value=""
                                        onChange={(e) => {
                                          if (!e.target.value) return;
                                          const [tSIdx, tIIdx] = e.target.value.split(':').map(Number);
                                          onChange((prev) =>
                                            moveChildToAnotherGroup(
                                              prev,
                                              sIdx,
                                              iIdx,
                                              cIdx,
                                              tSIdx,
                                              tIIdx,
                                            ),
                                          );
                                        }}
                                      >
                                        <option value="">Mover a grupo...</option>
                                        {otherGroups.map((g) => (
                                          <option
                                            key={`${g.sectionIndex}:${g.itemIndex}`}
                                            value={`${g.sectionIndex}:${g.itemIndex}`}
                                          >
                                            {g.label}
                                          </option>
                                        ))}
                                      </select>
                                    )}

                                    <button
                                      type="button"
                                      title={
                                        child.visible === false ? 'Mostrar sub-ítem' : 'Ocultar sub-ítem'
                                      }
                                      aria-label={`Visibilidad sub-ítem ${child.label}`}
                                      onClick={() =>
                                        onChange((prev) =>
                                          prev.map((sec, s2) =>
                                            s2 === sIdx
                                              ? {
                                                  ...sec,
                                                  items: sec.items.map((it, i2) =>
                                                    i2 === iIdx
                                                      ? {
                                                          ...it,
                                                          children: (it.children ?? []).map(
                                                            (ch, c2) =>
                                                              c2 === cIdx
                                                                ? { ...ch, visible: ch.visible === false }
                                                                : ch,
                                                          ),
                                                        }
                                                      : it,
                                                  ),
                                                }
                                              : sec,
                                          ),
                                        )
                                      }
                                      className="btn-secondary px-1.5 py-1 text-xs"
                                    >
                                      {child.visible === false ? (
                                        <EyeOff className="h-3 w-3 text-amber-500" />
                                      ) : (
                                        <Eye className="h-3 w-3 text-emerald-600" />
                                      )}
                                    </button>

                                    <button
                                      type="button"
                                      title="Quitar sub-ítem"
                                      aria-label={`Quitar sub-ítem ${child.label}`}
                                      onClick={() =>
                                        onChange((prev) =>
                                          prev.map((sec, s2) =>
                                            s2 === sIdx
                                              ? {
                                                  ...sec,
                                                  items: sec.items.map((it, i2) =>
                                                    i2 === iIdx
                                                      ? {
                                                          ...it,
                                                          children: (it.children ?? []).filter(
                                                            (_, c2) => c2 !== cIdx,
                                                          ),
                                                        }
                                                      : it,
                                                  ),
                                                }
                                              : sec,
                                          ),
                                        )
                                      }
                                      className="btn-secondary px-1.5 py-1 text-xs text-rose-600"
                                    >
                                      <Trash2 className="h-3 w-3" />
                                    </button>
                                  </div>
                                )}
                              </div>
                            );
                          })}
                        </div>
                      )}
                    </div>
                  );
                })}
              </div>
            </div>
          );
        })}
      </div>

      {/* Modal selector de programa / ruta ERP */}
      <Modal
        open={pickerTarget !== null}
        title="Agregar Pantalla / Programa del Sistema al Menú"
        onClose={() => {
          setPickerTarget(null);
          setScreenSearch('');
        }}
        maxWidth="2xl"
      >
        <div className="relative mb-3">
          <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
          <input
            type="search"
            aria-label="Buscar pantalla ERP"
            placeholder="Buscar programa, título o ruta (ej. clientes, /catalog, pos)..."
            className="input-field pl-9"
            value={screenSearch}
            onChange={(e) => setScreenSearch(e.target.value)}
          />
        </div>
        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 max-h-[45vh] overflow-y-auto p-1">
          {pickerPresets
            .filter((preset) => {
              const sq = screenSearch.trim().toLowerCase();
              if (!sq) return true;
              return (
                preset.label.toLowerCase().includes(sq) ||
                preset.route.toLowerCase().includes(sq) ||
                preset.id.toLowerCase().includes(sq) ||
                (preset.programCode && preset.programCode.toLowerCase().includes(sq))
              );
            })
            .map((preset) => (
              <button
                key={preset.programCode ?? preset.id}
                type="button"
                onClick={() => handleInsertScreenPreset(preset)}
                className="text-left rounded-lg border border-slate-200 dark:border-slate-700 p-3 hover:border-primary hover:bg-slate-50 dark:hover:bg-slate-800 transition-colors flex items-start gap-2.5"
              >
                <SvgGlyph name={preset.icon} className="h-4 w-4 text-primary mt-0.5 shrink-0" />
                <div className="min-w-0">
                  <p className="text-sm font-semibold text-slate-900 truncate">{preset.label}</p>
                  <p className="text-xs font-mono text-slate-400 mt-0.5 truncate">
                    {preset.route}
                    {preset.queryParams && Object.keys(preset.queryParams).length > 0
                      ? `?${new URLSearchParams(preset.queryParams).toString()}`
                      : ''}
                  </p>
                  {preset.programCode && (
                    <span className="inline-block mt-1 text-[10px] font-mono text-indigo-600 dark:text-indigo-300">
                      {preset.programCode}
                    </span>
                  )}
                </div>
              </button>
            ))}
        </div>

        {/* Enlace personalizado rápido */}
        <div className="mt-4 pt-3 border-t border-slate-200 dark:border-slate-700 space-y-2">
          <p className="text-xs font-bold uppercase tracking-wider text-slate-500">
            O agregar ruta personalizada
          </p>
          <div className="grid grid-cols-1 sm:grid-cols-3 gap-2">
            <input
              type="text"
              placeholder="Título visible"
              aria-label="Título ruta personalizada"
              className="input-field py-1.5 text-xs"
              value={customLabel}
              onChange={(e) => setCustomLabel(e.target.value)}
            />
            <input
              type="text"
              placeholder="/mi-ruta"
              aria-label="Ruta personalizada"
              className="input-field py-1.5 text-xs font-mono"
              value={customRoute}
              onChange={(e) => setCustomRoute(e.target.value)}
            />
            <div className="flex gap-1.5">
              <input
                type="text"
                placeholder="Programa (opcional)"
                aria-label="Código programa ruta personalizada"
                className="input-field py-1.5 text-xs font-mono"
                value={customProgramCode}
                onChange={(e) => setCustomProgramCode(e.target.value.toUpperCase())}
              />
              <button
                type="button"
                disabled={!customLabel.trim() || !customRoute.trim().startsWith('/')}
                onClick={handleInsertCustomRoute}
                className="btn-secondary text-xs shrink-0"
              >
                Agregar
              </button>
            </div>
          </div>
        </div>
      </Modal>
    </div>
  );
}
