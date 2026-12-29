import { useCallback, useEffect, useMemo, useState } from 'react';
import { Cloud, HardDrive, PlugZap, Save, Search, X } from 'lucide-react';
import { AlertBanner } from '../components/AlertBanner';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/authContext';
import { useBranding } from '../context/brandingContext';
import { operationsApi } from '../services/backofficeApi';
import { ApiError } from '../services/httpClient';
import type { PlatformSettingDto, StorageConnectionTestResult } from '../types/api';
import { formatBytes, formatInstantDateTime } from '../utils/formatters';

export function PlatformSettingsPage() {
  const { isSuperAdmin } = useAuth();
  const { setBrandName, refreshBranding } = useBranding();
  const [settings, setSettings] = useState<PlatformSettingDto[]>([]);
  const [draftValues, setDraftValues] = useState<Record<string, string>>({});
  const [loading, setLoading] = useState(true);
  const [savingKey, setSavingKey] = useState<string | null>(null);
  const [testingConn, setTestingConn] = useState(false);
  const [testResult, setTestResult] = useState<StorageConnectionTestResult | null>(null);
  const [searchQuery, setSearchQuery] = useState('');
  const [categoryFilter, setCategoryFilter] = useState<'ALL' | 'STORAGE' | 'SECURITY' | 'HOUSEKEEPING' | 'PLATFORM'>('ALL');
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  const filteredSettings = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return settings.filter((setting) => {
      if (categoryFilter === 'STORAGE' && !setting.key.startsWith('storage.')) {
        return false;
      }
      if (categoryFilter === 'SECURITY' && !setting.key.startsWith('security.')) {
        return false;
      }
      if (categoryFilter === 'HOUSEKEEPING' && !setting.key.startsWith('housekeeping.')) {
        return false;
      }
      if (
        categoryFilter === 'PLATFORM' &&
        (setting.key.startsWith('storage.') ||
          setting.key.startsWith('security.') ||
          setting.key.startsWith('housekeeping.'))
      ) {
        return false;
      }
      if (!q) {
        return true;
      }
      const keyMatch = setting.key.toLowerCase().includes(q);
      const descMatch = (setting.description ?? '').toLowerCase().includes(q);
      return keyMatch || descMatch;
    });
  }, [settings, searchQuery, categoryFilter]);

  const loadSettings = useCallback(async () => {
    if (!isSuperAdmin) {
      setLoading(false);
      return;
    }
    setLoading(true);
    setError(null);
    try {
      const data = await operationsApi.listSettings();
      setSettings(data);
      const nextDraft: Record<string, string> = {};
      for (const s of data) {
        nextDraft[s.key] = s.value;
      }
      setDraftValues(nextDraft);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo cargar platform_settings.');
    } finally {
      setLoading(false);
    }
  }, [isSuperAdmin]);

  useEffect(() => {
    void loadSettings();
  }, [loadSettings]);

  const handleSaveSetting = async (key: string) => {
    setError(null);
    setFeedback(null);
    setSavingKey(key);
    try {
      const updated = await operationsApi.updateSetting(key, draftValues[key] ?? '');
      setSettings((prev) => prev.map((item) => (item.key === key ? updated : item)));
      setDraftValues((prev) => ({ ...prev, [key]: updated.value }));
      if (key === 'platform.brand_name') {
        setBrandName(updated.value);
        void refreshBranding();
      }
      setFeedback(`Parámetro "${key}" actualizado e invalidado en caché.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : `No se pudo guardar ${key}.`);
    } finally {
      setSavingKey(null);
    }
  };

  const handleTestConnection = async () => {
    setError(null);
    setTestingConn(true);
    try {
      const result = await operationsApi.testActiveStorageConnection();
      setTestResult(result);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'Falló la prueba de conectividad de Storage.');
    } finally {
      setTestingConn(false);
    }
  };

  const maxFileBytes = Number(draftValues['storage.max_file_size_bytes'] ?? 1048576);

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Storage & Configuración de Plataforma</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
            Control dinámico de branding, políticas de seguridad y motor `core.storage` (Local / OCI Object Storage S3) sin reiniciar.
          </p>
        </div>

        <button
          type="button"
          onClick={handleTestConnection}
          disabled={testingConn}
          className="btn-primary"
        >
          <PlugZap className="h-4 w-4" />
          {testingConn ? 'Probando proveedor activo...' : 'Probar Conexión (Proveedor Activo)'}
        </button>
      </div>

      {error && <AlertBanner tone="error" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {testResult && (
        <div
          className={`card p-4 border-l-4 ${
            testResult.reachable ? 'border-l-success' : 'border-l-danger'
          } flex flex-wrap items-center justify-between gap-4`}
        >
          <div className="flex items-start gap-3">
            {testResult.provider === 'S3' ? (
              <Cloud className="h-5 w-5 text-primary mt-0.5" />
            ) : (
              <HardDrive className="h-5 w-5 text-primary mt-0.5" />
            )}
            <div className="text-sm">
              <div className="flex items-center gap-2">
                <span className="font-bold text-slate-900">Proveedor Activo: {testResult.provider}</span>
                <StatusBadge
                  value={testResult.reachable ? 'UP' : 'DOWN'}
                  customLabel={testResult.reachable ? 'Conectado' : 'Sin Conexión'}
                />
              </div>
              <p className="text-slate-600 mt-0.5">{testResult.message}</p>
              <p className="text-xs font-mono text-slate-400 mt-0.5">
                Destino: {testResult.targetDescription} · Verificado: {formatInstantDateTime(testResult.checkedAt)}
              </p>
            </div>
          </div>
        </div>
      )}

      {!isSuperAdmin ? (
        <AlertBanner
          tone="info"
          title="Vista restringida para PLATFORM_OPERATOR"
          message="Puedes ejecutar pruebas de conectividad del proveedor de almacenamiento activo. Solo SUPERADMIN puede modificar los parámetros globales."
        />
      ) : loading ? (
        <div className="text-sm text-slate-500">Cargando parámetros de `platform_settings`...</div>
      ) : (
        <div className="space-y-4">
          <div className="card p-4 flex flex-col sm:flex-row sm:items-center justify-between gap-3">
            <div className="relative flex-1">
              <Search className="h-4 w-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2 pointer-events-none" />
              <input
                type="search"
                aria-label="Buscar parámetro de plataforma"
                placeholder="Buscar parámetro por clave o descripción (ej. storage, rate_limit, brand)..."
                className="input-field pl-9 pr-8"
                value={searchQuery}
                onChange={(e) => setSearchQuery(e.target.value)}
              />
              {searchQuery && (
                <button
                  type="button"
                  aria-label="Limpiar búsqueda"
                  onClick={() => setSearchQuery('')}
                  className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-600"
                >
                  <X className="h-4 w-4" />
                </button>
              )}
            </div>

            <div className="flex flex-wrap items-center gap-1.5">
              {(
                [
                  { id: 'ALL', label: 'Todos' },
                  { id: 'STORAGE', label: 'Storage' },
                  { id: 'SECURITY', label: 'Seguridad' },
                  { id: 'HOUSEKEEPING', label: 'Housekeeping' },
                  { id: 'PLATFORM', label: 'Plataforma' },
                ] as const
              ).map((cat) => (
                <button
                  key={cat.id}
                  type="button"
                  onClick={() => setCategoryFilter(cat.id)}
                  className={`px-2.5 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                    categoryFilter === cat.id
                      ? 'bg-[#3b66e0] text-white'
                      : 'bg-slate-100 text-slate-600 hover:bg-slate-200 dark:bg-slate-800 dark:text-slate-300 dark:hover:bg-slate-700'
                  }`}
                >
                  {cat.label}
                </button>
              ))}
            </div>
          </div>

          {filteredSettings.length === 0 ? (
            <div className="card p-6 text-center space-y-2">
              <p className="text-sm text-slate-500">
                No se encontraron parámetros para "{searchQuery || categoryFilter}".
              </p>
              <button
                type="button"
                onClick={() => {
                  setSearchQuery('');
                  setCategoryFilter('ALL');
                }}
                className="btn-secondary text-xs"
              >
                Limpiar filtros
              </button>
            </div>
          ) : (
            filteredSettings.map((setting) => {
            const val = draftValues[setting.key] ?? '';
            const isProvider = setting.key === 'storage.active_provider';
            const isMaxSize = setting.key === 'storage.max_file_size_bytes';
            const isMinPass = setting.key === 'security.platform_password_min_length';
            const isBrandName = setting.key === 'platform.brand_name';
            const isRateLimitKey = setting.key.startsWith('security.rate_limit.');
            const isNumber = setting.valueType === 'NUMBER';
            const isBoolean = setting.valueType === 'BOOLEAN';

            return (
              <div key={setting.key} className="card p-5 space-y-3">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <h2 className="font-mono text-sm font-bold text-slate-900">{setting.key}</h2>
                    {setting.description && (
                      <p className="text-xs text-slate-500 dark:text-slate-400 mt-0.5">{setting.description}</p>
                    )}
                  </div>
                  <span className="text-xs text-slate-500 dark:text-slate-400">
                    Actualizado: {formatInstantDateTime(setting.updatedAt)}
                  </span>
                </div>

                <div className="flex flex-col sm:flex-row gap-3 items-stretch sm:items-end">
                  <div className="flex-1 space-y-2">
                    {isProvider ? (
                      <select
                        aria-label={setting.key}
                        className="input-field"
                        value={val}
                        onChange={(e) =>
                          setDraftValues((prev) => ({ ...prev, [setting.key]: e.target.value }))
                        }
                      >
                        <option value="LOCAL">LOCAL (Sistema de archivos local)</option>
                        <option value="S3">S3 (OCI Object Storage / S3-Compatible)</option>
                      </select>
                    ) : isBoolean ? (
                      <select
                        aria-label={setting.key}
                        className="input-field"
                        value={val.toLowerCase() === 'true' ? 'true' : 'false'}
                        onChange={(e) =>
                          setDraftValues((prev) => ({ ...prev, [setting.key]: e.target.value }))
                        }
                      >
                        <option value="false">Desactivado (false)</option>
                        <option value="true">Activado (true)</option>
                      </select>
                    ) : (
                      <input
                        aria-label={setting.key}
                        type={isMinPass || isRateLimitKey || isNumber ? 'number' : 'text'}
                        min={isMinPass ? 6 : isRateLimitKey ? 1 : undefined}
                        max={isMinPass ? 64 : undefined}
                        maxLength={isBrandName ? 80 : undefined}
                        placeholder={isBrandName ? 'Tecton' : undefined}
                        className={`input-field ${isBrandName ? '' : 'font-mono'}`}
                        value={val}
                        onChange={(e) =>
                          setDraftValues((prev) => ({ ...prev, [setting.key]: e.target.value }))
                        }
                      />
                    )}

                    {isRateLimitKey && (
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        Se aplica en caliente sin reiniciar el backend (caché Caffeine). La cubeta de login usa clave compuesta (IP + tenant/cuenta) para proteger fuerza bruta sin bloquear sucursales tras NAT.
                      </p>
                    )}

                    {isBrandName && (
                      <p className="text-xs text-slate-500 dark:text-slate-400">
                        Se aplica en tiempo real en títulos del navegador, sidebar y pantalla de acceso del Backoffice y ERP (fallback: Tecton).
                      </p>
                    )}

                    {isMinPass && (
                      <div className="flex flex-wrap items-center gap-2 text-xs text-slate-500 dark:text-slate-400">
                        <span>Rango permitido: 6 a 64 caracteres</span>
                        {['6', '8', '10', '12'].map((len) => (
                          <button
                            key={len}
                            type="button"
                            onClick={() =>
                              setDraftValues((prev) => ({ ...prev, [setting.key]: len }))
                            }
                            className="rounded border border-slate-300 bg-white px-2 py-0.5 text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700 transition-colors"
                          >
                            {len} chars
                          </button>
                        ))}
                      </div>
                    )}

                    {isMaxSize && (
                      <div className="flex flex-wrap items-center gap-3 text-xs text-slate-500 dark:text-slate-400">
                        <span>Equivalente actual: {formatBytes(maxFileBytes)}</span>
                        <span>· Rango permitido: 100 KB (102400) a 10 MB (10485760)</span>
                        <div className="flex gap-1.5">
                          {[
                            { label: '512 KB', bytes: '524288' },
                            { label: '1 MB', bytes: '1048576' },
                            { label: '2 MB', bytes: '2097152' },
                            { label: '5 MB', bytes: '5242880' },
                          ].map((preset) => (
                            <button
                              key={preset.bytes}
                              type="button"
                              onClick={() =>
                                setDraftValues((prev) => ({ ...prev, [setting.key]: preset.bytes }))
                              }
                              className="rounded border border-slate-300 bg-white px-2 py-0.5 text-slate-700 hover:bg-slate-100 dark:border-slate-700 dark:bg-slate-800 dark:text-slate-200 dark:hover:bg-slate-700 transition-colors"
                            >
                              {preset.label}
                            </button>
                          ))}
                        </div>
                      </div>
                    )}
                  </div>

                  <button
                    type="button"
                    onClick={() => handleSaveSetting(setting.key)}
                    disabled={savingKey === setting.key}
                    className="btn-secondary shrink-0"
                  >
                    <Save className="h-4 w-4" />
                    {savingKey === setting.key ? 'Guardando...' : 'Guardar Cambio'}
                  </button>
                </div>
              </div>
            );
          })
          )}
        </div>
      )}
    </div>
  );
}
