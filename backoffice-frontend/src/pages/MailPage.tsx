import { useCallback, useEffect, useState } from 'react';
import {
  AlertTriangle,
  Ban,
  Eye,
  FileCode2,
  ListChecks,
  Mail,
  RefreshCw,
  RotateCcw,
  Save,
  Send,
  Settings2,
} from 'lucide-react';
import { AlertBanner } from '../components/AlertBanner';
import { Modal } from '../components/Modal';
import { StatusBadge } from '../components/StatusBadge';
import { useAuth } from '../context/authContext';
import { mailApi } from '../services/backofficeApi';
import { ApiError } from '../services/httpClient';
import type {
  MailConfigDto,
  MailMessageDetailDto,
  MailMessageStatus,
  MailMessageSummaryDto,
  MailProviderType,
  MailQueueStatsDto,
  MailTemplateDto,
  MailTemplatePreviewResponse,
  MailTestResultDto,
} from '../types/api';
import { formatInstantDateTime } from '../utils/formatters';

type MailTab = 'config' | 'templates' | 'monitor';

function mapStatusBadge(status: MailMessageStatus): { badge: string; label: string } {
  switch (status) {
    case 'SENT':
      return { badge: 'UP', label: 'Enviado' };
    case 'QUEUED':
      return { badge: 'TRIAL', label: 'En cola' };
    case 'SENDING':
      return { badge: 'TRIAL', label: 'Enviando' };
    case 'RETRY_SCHEDULED':
      return { badge: 'PENDING', label: 'Reintento' };
    case 'FAILED':
      return { badge: 'DOWN', label: 'Fallido' };
    case 'CANCELLED':
      return { badge: 'NONE', label: 'Cancelado' };
  }
}

export function MailPage() {
  const { isSuperAdmin } = useAuth();
  const [activeTab, setActiveTab] = useState<MailTab>('config');
  const [error, setError] = useState<string | null>(null);
  const [feedback, setFeedback] = useState<string | null>(null);

  // --- Config state ---
  const [loadingConfig, setLoadingConfig] = useState(true);
  const [config, setConfig] = useState<MailConfigDto | null>(null);
  const [enabled, setEnabled] = useState(true);
  const [provider, setProvider] = useState<MailProviderType>('NOOP');
  const [fromAddress, setFromAddress] = useState('no-reply@tecton.work');
  const [fromName, setFromName] = useState('Tecton');
  const [replyTo, setReplyTo] = useState('');
  const [smtpHost, setSmtpHost] = useState('');
  const [smtpPort, setSmtpPort] = useState(587);
  const [smtpUsername, setSmtpUsername] = useState('');
  const [smtpPassword, setSmtpPassword] = useState('');
  const [clearPassword, setClearPassword] = useState(false);
  const [smtpAuth, setSmtpAuth] = useState(true);
  const [smtpStarttls, setSmtpStarttls] = useState(true);
  const [sandboxOverrideRecipient, setSandboxOverrideRecipient] = useState('');
  const [dailyQuotaLimit, setDailyQuotaLimit] = useState(300);
  const [retryMaxAttempts, setRetryMaxAttempts] = useState(4);
  const [retryInitialDelaySeconds, setRetryInitialDelaySeconds] = useState(60);
  const [retryBackoffMultiplier, setRetryBackoffMultiplier] = useState(3);
  const [retryMaxDelaySeconds, setRetryMaxDelaySeconds] = useState(3600);
  const [savingConfig, setSavingConfig] = useState(false);

  const [testRecipient, setTestRecipient] = useState('');
  const [testingSend, setTestingSend] = useState(false);
  const [testResult, setTestResult] = useState<MailTestResultDto | null>(null);

  // --- Templates state ---
  const [templates, setTemplates] = useState<MailTemplateDto[]>([]);
  const [selectedCode, setSelectedCode] = useState<string>('');
  const [tplName, setTplName] = useState('');
  const [tplDescription, setTplDescription] = useState('');
  const [tplSubject, setTplSubject] = useState('');
  const [tplHtml, setTplHtml] = useState('');
  const [tplText, setTplText] = useState('');
  const [tplActive, setTplActive] = useState(true);
  const [preview, setPreview] = useState<MailTemplatePreviewResponse | null>(null);
  const [savingTemplate, setSavingTemplate] = useState(false);
  const [previewingTemplate, setPreviewingTemplate] = useState(false);
  const [templateTestRecipient, setTemplateTestRecipient] = useState('');

  // --- Monitor state ---
  const [stats, setStats] = useState<MailQueueStatsDto | null>(null);
  const [messages, setMessages] = useState<MailMessageSummaryDto[]>([]);
  const [totalPages, setTotalPages] = useState(0);
  const [page, setPage] = useState(0);
  const [statusFilter, setStatusFilter] = useState<MailMessageStatus | ''>('');
  const [templateFilter, setTemplateFilter] = useState('');
  const [recipientFilter, setRecipientFilter] = useState('');
  const [loadingMonitor, setLoadingMonitor] = useState(false);
  const [selectedDetail, setSelectedDetail] = useState<MailMessageDetailDto | null>(null);
  const [actionBusy, setActionBusy] = useState(false);

  const applyConfigDto = useCallback((cfg: MailConfigDto) => {
    setConfig(cfg);
    setEnabled(cfg.enabled);
    setProvider(cfg.provider);
    setFromAddress(cfg.fromAddress);
    setFromName(cfg.fromName);
    setReplyTo(cfg.replyTo ?? '');
    setSmtpHost(cfg.smtpHost ?? '');
    setSmtpPort(cfg.smtpPort);
    setSmtpUsername(cfg.smtpUsername ?? '');
    setSmtpPassword('');
    setClearPassword(false);
    setSmtpAuth(cfg.smtpAuth);
    setSmtpStarttls(cfg.smtpStarttls);
    setSandboxOverrideRecipient(cfg.sandboxOverrideRecipient ?? '');
    setDailyQuotaLimit(cfg.dailyQuotaLimit);
    setRetryMaxAttempts(cfg.retryMaxAttempts);
    setRetryInitialDelaySeconds(cfg.retryInitialDelaySeconds);
    setRetryBackoffMultiplier(cfg.retryBackoffMultiplier);
    setRetryMaxDelaySeconds(cfg.retryMaxDelaySeconds);
  }, []);

  const selectTemplate = useCallback((tpl: MailTemplateDto) => {
    setSelectedCode(tpl.code);
    setTplName(tpl.name);
    setTplDescription(tpl.description ?? '');
    setTplSubject(tpl.subjectTemplate);
    setTplHtml(tpl.htmlBody);
    setTplText(tpl.textBody ?? '');
    setTplActive(tpl.active);
    setPreview(null);
  }, []);

  const loadConfigAndTemplates = useCallback(async () => {
    setLoadingConfig(true);
    setError(null);
    try {
      const [cfg, tplList] = await Promise.all([mailApi.getConfig(), mailApi.listTemplates()]);
      applyConfigDto(cfg);
      setTemplates(tplList);
      if (tplList.length > 0) {
        selectTemplate(tplList[0]);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo cargar la configuración de correo.');
    } finally {
      setLoadingConfig(false);
    }
  }, [applyConfigDto, selectTemplate]);

  const loadMonitor = useCallback(async () => {
    setLoadingMonitor(true);
    setError(null);
    try {
      const [qStats, msgPage] = await Promise.all([
        mailApi.getQueueStats(),
        mailApi.searchMessages({
          status: statusFilter,
          templateCode: templateFilter || undefined,
          recipient: recipientFilter || undefined,
          page,
          size: 15,
        }),
      ]);
      setStats(qStats);
      setMessages(msgPage.content);
      setTotalPages(msgPage.totalPages);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo cargar el monitor de envíos.');
    } finally {
      setLoadingMonitor(false);
    }
  }, [statusFilter, templateFilter, recipientFilter, page]);

  useEffect(() => {
    void loadConfigAndTemplates();
  }, [loadConfigAndTemplates]);

  useEffect(() => {
    if (activeTab === 'monitor') {
      void loadMonitor();
    }
  }, [activeTab, loadMonitor]);

  const handleSaveConfig = async (e: React.FormEvent) => {
    e.preventDefault();
    setSavingConfig(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await mailApi.updateConfig({
        enabled,
        provider,
        fromAddress,
        fromName,
        replyTo: replyTo.trim() || null,
        smtpHost: smtpHost.trim() || null,
        smtpPort: Number(smtpPort),
        smtpUsername: smtpUsername.trim() || null,
        smtpPassword: smtpPassword.trim() ? smtpPassword : null,
        clearPassword,
        smtpAuth,
        smtpStarttls,
        sandboxOverrideRecipient: sandboxOverrideRecipient.trim() || null,
        dailyQuotaLimit: Number(dailyQuotaLimit),
        retryMaxAttempts: Number(retryMaxAttempts),
        retryInitialDelaySeconds: Number(retryInitialDelaySeconds),
        retryBackoffMultiplier: Number(retryBackoffMultiplier),
        retryMaxDelaySeconds: Number(retryMaxDelaySeconds),
      });
      applyConfigDto(updated);
      setFeedback('Configuración del motor de correo guardada correctamente.');
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo guardar la configuración de correo.');
    } finally {
      setSavingConfig(false);
    }
  };

  const handleSendTest = async () => {
    setTestingSend(true);
    setError(null);
    setTestResult(null);
    try {
      const result = await mailApi.sendTestEmail(testRecipient);
      setTestResult(result);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'Falló el envío de correo de prueba.');
    } finally {
      setTestingSend(false);
    }
  };

  const handlePreviewTemplate = async () => {
    if (!selectedCode) return;
    setPreviewingTemplate(true);
    setError(null);
    try {
      const resp = await mailApi.previewTemplate(selectedCode, {
        subjectTemplate: tplSubject,
        htmlBody: tplHtml,
        textBody: tplText,
      });
      setPreview(resp);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo generar la vista previa.');
    } finally {
      setPreviewingTemplate(false);
    }
  };

  const handleSaveTemplate = async () => {
    if (!selectedCode) return;
    setSavingTemplate(true);
    setError(null);
    setFeedback(null);
    try {
      const updated = await mailApi.updateTemplate(selectedCode, {
        name: tplName,
        description: tplDescription.trim() || null,
        subjectTemplate: tplSubject,
        htmlBody: tplHtml,
        textBody: tplText.trim() || null,
        active: tplActive,
      });
      setTemplates((prev) => prev.map((t) => (t.code === updated.code ? updated : t)));
      selectTemplate(updated);
      setFeedback(`Plantilla "${updated.code}" actualizada.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo guardar la plantilla.');
    } finally {
      setSavingTemplate(false);
    }
  };

  const handleResetTemplate = async () => {
    if (!selectedCode) return;
    setSavingTemplate(true);
    setError(null);
    setFeedback(null);
    try {
      const reset = await mailApi.resetTemplate(selectedCode);
      setTemplates((prev) => prev.map((t) => (t.code === reset.code ? reset : t)));
      selectTemplate(reset);
      setFeedback(`Plantilla "${reset.code}" restaurada a su versión predeterminada.`);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo restaurar la plantilla.');
    } finally {
      setSavingTemplate(false);
    }
  };

  const handleSendTemplateTest = async () => {
    if (!selectedCode) return;
    setTestingSend(true);
    setError(null);
    setTestResult(null);
    try {
      const result = await mailApi.sendTemplateTestEmail(selectedCode, templateTestRecipient);
      setTestResult(result);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'Falló el envío de prueba de la plantilla.');
    } finally {
      setTestingSend(false);
    }
  };

  const handleOpenDetail = async (id: string) => {
    setError(null);
    try {
      const detail = await mailApi.getMessageDetail(id);
      setSelectedDetail(detail);
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo cargar el detalle del envío.');
    }
  };

  const handleRetryMessage = async (id: string) => {
    setActionBusy(true);
    setError(null);
    try {
      const updated = await mailApi.retryMessage(id);
      setSelectedDetail(updated);
      setFeedback('Correo reprogramado para reintento inmediato.');
      void loadMonitor();
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo reintentar el correo.');
    } finally {
      setActionBusy(false);
    }
  };

  const handleCancelMessage = async (id: string) => {
    setActionBusy(true);
    setError(null);
    try {
      const updated = await mailApi.cancelMessage(id);
      setSelectedDetail(updated);
      setFeedback('Envío cancelado.');
      void loadMonitor();
    } catch (err) {
      setError(err instanceof ApiError ? err.detail : 'No se pudo cancelar el envío.');
    } finally {
      setActionBusy(false);
    }
  };

  const currentTemplateMeta = templates.find((t) => t.code === selectedCode) ?? null;

  return (
    <div className="space-y-6">
      <div className="flex flex-wrap items-center justify-between gap-4">
        <div>
          <h1 className="text-2xl font-bold text-slate-900">Motor de Correo Transaccional</h1>
          <p className="text-sm text-slate-500 dark:text-slate-400 mt-1">
            Proveedor agnóstico asíncrono (SMTP / NOOP), plantillas seguras editables y monitor de entregas e intentos.
          </p>
        </div>

        <div className="flex items-center gap-2 rounded-xl bg-slate-100 dark:bg-slate-800 p-1">
          {[
            { id: 'config' as const, label: 'Configuración & Prueba', icon: Settings2 },
            { id: 'templates' as const, label: 'Plantillas', icon: FileCode2 },
            { id: 'monitor' as const, label: 'Monitor & Cola', icon: ListChecks },
          ].map((tab) => {
            const Icon = tab.icon;
            const active = activeTab === tab.id;
            return (
              <button
                key={tab.id}
                type="button"
                onClick={() => setActiveTab(tab.id)}
                className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg text-xs font-semibold transition-colors ${
                  active
                    ? 'bg-[#3b66e0] text-white shadow-sm'
                    : 'text-slate-600 hover:text-slate-900 dark:text-slate-300 dark:hover:text-white'
                }`}
              >
                <Icon className="h-3.5 w-3.5" />
                {tab.label}
              </button>
            );
          })}
        </div>
      </div>

      {error && <AlertBanner tone="error" message={error} />}
      {feedback && <AlertBanner tone="success" message={feedback} />}

      {testResult && (
        <div
          className={`card p-4 border-l-4 ${
            testResult.success ? 'border-l-success' : 'border-l-danger'
          } flex flex-wrap items-center justify-between gap-4`}
        >
          <div className="space-y-1 text-sm">
            <div className="flex items-center gap-2">
              <Mail className="h-4 w-4 text-primary" />
              <span className="font-bold text-slate-900">
                Prueba vía {testResult.provider} hacia {testResult.effectiveRecipientEmail}
              </span>
              <StatusBadge
                value={testResult.success ? 'UP' : 'DOWN'}
                customLabel={testResult.success ? 'Enviado' : 'Error'}
              />
            </div>
            <p className="text-slate-600 dark:text-slate-300">{testResult.detail}</p>
            <p className="text-xs font-mono text-slate-400">
              Duración: {testResult.durationMs} ms · ID: {testResult.providerMessageId ?? 'N/A'}
            </p>
          </div>
        </div>
      )}

      {loadingConfig ? (
        <div className="text-sm text-slate-500">Cargando motor de correo...</div>
      ) : activeTab === 'config' ? (
        <div className="grid grid-cols-1 xl:grid-cols-3 gap-6">
          <form onSubmit={handleSaveConfig} className="xl:col-span-2 card p-6 space-y-5">
            <div className="flex items-center justify-between">
              <h2 className="text-base font-bold text-slate-900">Proveedor, Identidad y Reintentos</h2>
              <label className="inline-flex items-center gap-2 text-sm font-medium text-slate-700 dark:text-slate-200">
                <input
                  type="checkbox"
                  checked={enabled}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setEnabled(e.target.checked)}
                  className="rounded border-slate-300"
                />
                Motor Habilitado
              </label>
            </div>

            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Proveedor Activo</label>
                <select
                  aria-label="Proveedor Activo"
                  value={provider}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setProvider(e.target.value as MailProviderType)}
                  className="input-field"
                >
                  <option value="NOOP">NOOP (Simulación Local / QA)</option>
                  <option value="SMTP">SMTP Universal (Brevo / SES / Resend / ZeptoMail)</option>
                </select>
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Cuota Diaria Referencial</label>
                <input
                  type="number"
                  min={1}
                  max={1000000}
                  value={dailyQuotaLimit}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setDailyQuotaLimit(Number(e.target.value))}
                  className="input-field"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Correo Remitente (From)</label>
                <input
                  type="email"
                  value={fromAddress}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setFromAddress(e.target.value)}
                  className="input-field"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Nombre Remitente</label>
                <input
                  type="text"
                  value={fromName}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setFromName(e.target.value)}
                  className="input-field"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">Reply-To (Opcional)</label>
                <input
                  type="email"
                  placeholder="soporte@tecton.work"
                  value={replyTo}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setReplyTo(e.target.value)}
                  className="input-field"
                />
              </div>
              <div>
                <label className="block text-xs font-semibold text-slate-600 mb-1">
                  Sandbox QA Override (Opcional)
                </label>
                <input
                  type="email"
                  placeholder="qa@tecton.work (redirige todo en Staging)"
                  value={sandboxOverrideRecipient}
                  disabled={!isSuperAdmin}
                  onChange={(e) => setSandboxOverrideRecipient(e.target.value)}
                  className="input-field"
                />
              </div>
            </div>

            {provider === 'SMTP' && (
              <div className="border-t border-slate-200 dark:border-slate-700 pt-4 space-y-4">
                <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100">Credenciales SMTP</h3>
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Host SMTP</label>
                    <input
                      type="text"
                      placeholder="smtp-relay.brevo.com"
                      value={smtpHost}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setSmtpHost(e.target.value)}
                      className="input-field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Puerto</label>
                    <input
                      type="number"
                      min={1}
                      max={65535}
                      value={smtpPort}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setSmtpPort(Number(e.target.value))}
                      className="input-field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Usuario SMTP</label>
                    <input
                      type="text"
                      value={smtpUsername}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setSmtpUsername(e.target.value)}
                      className="input-field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">
                      Clave SMTP {config?.hasPassword ? '(Configurada ••••••••)' : '(Sin clave en BD)'}
                    </label>
                    <input
                      type="password"
                      placeholder={config?.hasPassword ? 'Dejar vacío para conservar actual' : 'Pegar clave SMTP'}
                      value={smtpPassword}
                      disabled={!isSuperAdmin || clearPassword}
                      onChange={(e) => setSmtpPassword(e.target.value)}
                      className="input-field"
                    />
                  </div>
                </div>
                <div className="flex flex-wrap gap-4 text-xs text-slate-600 dark:text-slate-300">
                  <label className="inline-flex items-center gap-1.5">
                    <input
                      type="checkbox"
                      checked={smtpAuth}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setSmtpAuth(e.target.checked)}
                    />
                    Autenticación SMTP (AUTH)
                  </label>
                  <label className="inline-flex items-center gap-1.5">
                    <input
                      type="checkbox"
                      checked={smtpStarttls}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setSmtpStarttls(e.target.checked)}
                    />
                    Forzar STARTTLS (TLSv1.2+)
                  </label>
                  {config?.hasPassword && isSuperAdmin && (
                    <label className="inline-flex items-center gap-1.5 text-rose-600">
                      <input
                        type="checkbox"
                        checked={clearPassword}
                        onChange={(e) => setClearPassword(e.target.checked)}
                      />
                      Limpiar clave guardada
                    </label>
                  )}
                </div>
              </div>
            )}

            <div className="border-t border-slate-200 dark:border-slate-700 pt-4 space-y-3">
              <h3 className="text-sm font-bold text-slate-800 dark:text-slate-100">
                Política de Reintentos y Backoff Exponencial
              </h3>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Máx. Intentos (1–10)</label>
                  <input
                    type="number"
                    min={1}
                    max={10}
                    value={retryMaxAttempts}
                    disabled={!isSuperAdmin}
                    onChange={(e) => setRetryMaxAttempts(Number(e.target.value))}
                    className="input-field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Delay Inicial (s)</label>
                  <input
                    type="number"
                    min={15}
                    max={3600}
                    value={retryInitialDelaySeconds}
                    disabled={!isSuperAdmin}
                    onChange={(e) => setRetryInitialDelaySeconds(Number(e.target.value))}
                    className="input-field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Multiplicador (1–5)</label>
                  <input
                    type="number"
                    min={1}
                    max={5}
                    value={retryBackoffMultiplier}
                    disabled={!isSuperAdmin}
                    onChange={(e) => setRetryBackoffMultiplier(Number(e.target.value))}
                    className="input-field"
                  />
                </div>
                <div>
                  <label className="block text-xs font-semibold text-slate-600 mb-1">Techo Máx. (s)</label>
                  <input
                    type="number"
                    min={60}
                    max={86400}
                    value={retryMaxDelaySeconds}
                    disabled={!isSuperAdmin}
                    onChange={(e) => setRetryMaxDelaySeconds(Number(e.target.value))}
                    className="input-field"
                  />
                </div>
              </div>
            </div>

            {isSuperAdmin && (
              <div className="flex justify-end pt-2">
                <button type="submit" disabled={savingConfig} className="btn-primary">
                  <Save className="h-4 w-4" />
                  {savingConfig ? 'Guardando...' : 'Guardar Configuración'}
                </button>
              </div>
            )}
          </form>

          <div className="card p-6 space-y-4 h-fit">
            <h2 className="text-base font-bold text-slate-900">Prueba de Envío Inmediata</h2>
            <p className="text-xs text-slate-500 dark:text-slate-400">
              Ejecuta un envío síncrono con el proveedor activo para validar credenciales SMTP, SPF/DKIM y entregabilidad.
            </p>
            <div>
              <label className="block text-xs font-semibold text-slate-600 mb-1">Correo destino de prueba</label>
              <input
                type="email"
                placeholder="tu-correo@gmail.com"
                value={testRecipient}
                onChange={(e) => setTestRecipient(e.target.value)}
                className="input-field"
              />
            </div>
            <button
              type="button"
              disabled={testingSend || !testRecipient.trim()}
              onClick={handleSendTest}
              className="btn-primary w-full justify-center"
            >
              <Send className="h-4 w-4" />
              {testingSend ? 'Enviando prueba...' : 'Enviar Correo de Prueba'}
            </button>
          </div>
        </div>
      ) : activeTab === 'templates' ? (
        <div className="space-y-4">
          <div className="flex flex-wrap gap-2">
            {templates.map((tpl) => (
              <button
                key={tpl.code}
                type="button"
                onClick={() => selectTemplate(tpl)}
                className={`px-3 py-2 rounded-xl text-xs font-semibold border transition-colors ${
                  selectedCode === tpl.code
                    ? 'bg-[#3b66e0] text-white border-[#3b66e0]'
                    : 'bg-white dark:bg-slate-900 text-slate-700 dark:text-slate-200 border-slate-200 dark:border-slate-700'
                }`}
              >
                {tpl.name} ({tpl.code})
              </button>
            ))}
          </div>

          {currentTemplateMeta && (
            <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
              <div className="card p-5 space-y-4">
                <div className="flex items-center justify-between gap-2">
                  <div>
                    <h2 className="text-base font-bold text-slate-900">{currentTemplateMeta.code}</h2>
                    {currentTemplateMeta.redactBodyInLog && (
                      <p className="text-xs text-amber-600 font-medium mt-0.5">
                        Plantilla sensible: el cuerpo/enlace real se redacta en el historial tras enviarse.
                      </p>
                    )}
                  </div>
                  <label className="inline-flex items-center gap-1.5 text-xs font-medium">
                    <input
                      type="checkbox"
                      checked={tplActive}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setTplActive(e.target.checked)}
                    />
                    Activa
                  </label>
                </div>

                <div>
                  <p className="text-xs font-semibold text-slate-600 mb-1.5">Variables permitidas (clic para insertar):</p>
                  <div className="flex flex-wrap gap-1.5">
                    {currentTemplateMeta.variables.map((v) => (
                      <button
                        key={v.key}
                        type="button"
                        title={v.description}
                        disabled={!isSuperAdmin}
                        onClick={() => setTplHtml((prev) => `${prev} {{${v.key}}}`)}
                        className="px-2 py-1 rounded-md bg-slate-100 hover:bg-slate-200 dark:bg-slate-800 dark:hover:bg-slate-700 text-[11px] font-mono text-slate-700 dark:text-slate-200"
                      >
                        {`{{${v.key}}}`}
                      </button>
                    ))}
                  </div>
                </div>

                <div className="space-y-3">
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Nombre</label>
                    <input
                      type="text"
                      value={tplName}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setTplName(e.target.value)}
                      className="input-field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Asunto (Subject)</label>
                    <input
                      type="text"
                      value={tplSubject}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setTplSubject(e.target.value)}
                      className="input-field"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Cuerpo HTML (dentro del layout)</label>
                    <textarea
                      rows={8}
                      value={tplHtml}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setTplHtml(e.target.value)}
                      className="input-field font-mono text-xs"
                    />
                  </div>
                  <div>
                    <label className="block text-xs font-semibold text-slate-600 mb-1">Texto Plano (Opcional)</label>
                    <textarea
                      rows={3}
                      value={tplText}
                      disabled={!isSuperAdmin}
                      onChange={(e) => setTplText(e.target.value)}
                      className="input-field font-mono text-xs"
                    />
                  </div>
                </div>

                <div className="flex flex-wrap items-center justify-between gap-2 pt-2">
                  <button
                    type="button"
                    onClick={handlePreviewTemplate}
                    disabled={previewingTemplate}
                    className="btn-secondary text-xs"
                  >
                    <Eye className="h-3.5 w-3.5" />
                    {previewingTemplate ? 'Renderizando...' : 'Actualizar Vista Previa'}
                  </button>

                  {isSuperAdmin && (
                    <div className="flex items-center gap-2">
                      <button
                        type="button"
                        onClick={handleResetTemplate}
                        disabled={savingTemplate}
                        className="btn-secondary text-xs"
                      >
                        <RotateCcw className="h-3.5 w-3.5" />
                        Restaurar Default
                      </button>
                      <button
                        type="button"
                        onClick={handleSaveTemplate}
                        disabled={savingTemplate}
                        className="btn-primary text-xs"
                      >
                        <Save className="h-3.5 w-3.5" />
                        Guardar Plantilla
                      </button>
                    </div>
                  )}
                </div>
              </div>

              <div className="card p-5 space-y-4">
                <div className="flex items-center justify-between">
                  <h3 className="text-sm font-bold text-slate-900">Vista Previa Segura (Datos de Ejemplo)</h3>
                </div>

                {preview?.unknownVariables.length ? (
                  <AlertBanner
                    tone="error"
                    message={`Variables fuera de catálogo detectadas: ${preview.unknownVariables.join(', ')}`}
                  />
                ) : null}

                {preview ? (
                  <div className="space-y-3">
                    <div className="p-2.5 rounded-lg bg-slate-50 dark:bg-slate-800 text-xs">
                      <span className="font-semibold text-slate-500">Asunto: </span>
                      <span className="font-bold text-slate-900 dark:text-white">{preview.subject}</span>
                    </div>
                    <iframe
                      title="Vista previa de correo"
                      sandbox=""
                      srcDoc={preview.wrappedHtml}
                      className="w-full h-96 rounded-xl border border-slate-200 dark:border-slate-700 bg-white"
                    />
                  </div>
                ) : (
                  <div className="h-80 rounded-xl border border-dashed border-slate-300 dark:border-slate-700 flex items-center justify-center text-xs text-slate-500">
                    Pulsa "Actualizar Vista Previa" para renderizar la plantilla con datos de ejemplo.
                  </div>
                )}

                <div className="border-t border-slate-200 dark:border-slate-700 pt-3 flex items-center gap-2">
                  <input
                    type="email"
                    placeholder="Enviar prueba de esta plantilla a..."
                    value={templateTestRecipient}
                    onChange={(e) => setTemplateTestRecipient(e.target.value)}
                    className="input-field flex-1"
                  />
                  <button
                    type="button"
                    disabled={testingSend || !templateTestRecipient.trim()}
                    onClick={handleSendTemplateTest}
                    className="btn-primary text-xs shrink-0"
                  >
                    <Send className="h-3.5 w-3.5" />
                    Probar Plantilla
                  </button>
                </div>
              </div>
            </div>
          )}
        </div>
      ) : (
        <div className="space-y-5">
          {stats && (
            <div className="space-y-3">
              {stats.quotaPercent >= 80 && (
                <AlertBanner
                  tone="info"
                  title="Alerta de Cuota Diaria"
                  message={`Se alcanzó el ${stats.quotaPercent}% de la cuota diaria configurada (${stats.sentToday}/${stats.dailyQuotaLimit}).`}
                />
              )}
              <div className="grid grid-cols-1 sm:grid-cols-3 gap-4">
                <div className="card p-4">
                  <p className="text-xs font-semibold text-slate-500">Enviados Hoy (UTC)</p>
                  <p className="text-2xl font-bold text-slate-900 mt-1">
                    {stats.sentToday} / {stats.dailyQuotaLimit}
                  </p>
                  <p className="text-xs text-slate-500 mt-1">{stats.quotaPercent}% de cuota diaria</p>
                </div>
                <div className="card p-4">
                  <p className="text-xs font-semibold text-slate-500">En Cola / Reintento</p>
                  <p className="text-2xl font-bold text-slate-900 mt-1">{stats.queuedOrRetrying}</p>
                </div>
                <div className="card p-4">
                  <p className="text-xs font-semibold text-slate-500">Fallidos (Últimas 24h)</p>
                  <p className="text-2xl font-bold text-rose-600 mt-1">{stats.failedLast24h}</p>
                </div>
              </div>
            </div>
          )}

          <div className="card p-4 flex flex-wrap items-center gap-3">
            <select
              aria-label="Filtrar por estado"
              value={statusFilter}
              onChange={(e) => {
                setPage(0);
                setStatusFilter(e.target.value as MailMessageStatus | '');
              }}
              className="input-field w-44"
            >
              <option value="">Todos los estados</option>
              <option value="SENT">Enviados</option>
              <option value="QUEUED">En cola</option>
              <option value="RETRY_SCHEDULED">Reintento</option>
              <option value="FAILED">Fallidos</option>
              <option value="CANCELLED">Cancelados</option>
            </select>
            <input
              type="text"
              placeholder="Plantilla (ej. AUTH_PASSWORD_RESET)"
              value={templateFilter}
              onChange={(e) => {
                setPage(0);
                setTemplateFilter(e.target.value);
              }}
              className="input-field w-56"
            />
            <input
              type="search"
              placeholder="Buscar destinatario..."
              value={recipientFilter}
              onChange={(e) => {
                setPage(0);
                setRecipientFilter(e.target.value);
              }}
              className="input-field flex-1 min-w-48"
            />
            <button type="button" onClick={loadMonitor} className="btn-secondary text-xs">
              <RefreshCw className="h-3.5 w-3.5" />
              Actualizar
            </button>
          </div>

          <div className="card overflow-x-auto">
            {loadingMonitor ? (
              <div className="p-6 text-sm text-slate-500">Cargando cola de correos...</div>
            ) : messages.length === 0 ? (
              <div className="p-6 text-sm text-slate-500">No hay correos registrados con los filtros actuales.</div>
            ) : (
              <table className="w-full text-left text-xs">
                <thead className="bg-slate-50 dark:bg-slate-800/70 border-b border-slate-200 dark:border-slate-700 text-slate-600 dark:text-slate-300">
                  <tr>
                    <th className="px-4 py-3 font-semibold">Fecha</th>
                    <th className="px-4 py-3 font-semibold">Plantilla</th>
                    <th className="px-4 py-3 font-semibold">Destinatario</th>
                    <th className="px-4 py-3 font-semibold">Estado</th>
                    <th className="px-4 py-3 font-semibold">Intentos</th>
                    <th className="px-4 py-3 font-semibold text-right">Acciones</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-100 dark:divide-slate-800">
                  {messages.map((msg) => {
                    const mapped = mapStatusBadge(msg.status);
                    return (
                      <tr key={msg.id} className="hover:bg-slate-50/70 dark:hover:bg-slate-800/40">
                        <td className="px-4 py-3 whitespace-nowrap font-mono text-slate-500">
                          {formatInstantDateTime(msg.createdAt)}
                        </td>
                        <td className="px-4 py-3 font-semibold text-slate-800 dark:text-slate-100">
                          {msg.templateCode}
                        </td>
                        <td className="px-4 py-3 text-slate-600 dark:text-slate-300">
                          <div>{msg.recipientEmail}</div>
                          {msg.effectiveRecipientEmail !== msg.recipientEmail && (
                            <div className="text-[11px] text-amber-600">
                              Sandbox: {msg.effectiveRecipientEmail}
                            </div>
                          )}
                        </td>
                        <td className="px-4 py-3">
                          <StatusBadge value={mapped.badge} customLabel={mapped.label} />
                        </td>
                        <td className="px-4 py-3 font-mono">
                          {msg.attemptCount}/{msg.maxAttempts}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <button
                            type="button"
                            onClick={() => handleOpenDetail(msg.id)}
                            className="btn-secondary text-xs"
                          >
                            <Eye className="h-3.5 w-3.5" />
                            Ver Detalle
                          </button>
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            )}
          </div>

          {totalPages > 1 && (
            <div className="flex items-center justify-end gap-2 text-xs">
              <button
                type="button"
                disabled={page === 0}
                onClick={() => setPage((p) => Math.max(0, p - 1))}
                className="btn-secondary"
              >
                Anterior
              </button>
              <span className="text-slate-500">
                Página {page + 1} de {totalPages}
              </span>
              <button
                type="button"
                disabled={page + 1 >= totalPages}
                onClick={() => setPage((p) => p + 1)}
                className="btn-secondary"
              >
                Siguiente
              </button>
            </div>
          )}
        </div>
      )}

      {selectedDetail && (
        <Modal
          open
          onClose={() => setSelectedDetail(null)}
          title={`Detalle de Correo · ${selectedDetail.templateCode}`}
        >
          <div className="space-y-4 text-xs">
            <div className="grid grid-cols-2 gap-3 bg-slate-50 dark:bg-slate-800/60 p-3 rounded-xl">
              <div>
                <span className="text-slate-500 block">Destinatario</span>
                <span className="font-semibold text-slate-900 dark:text-white">{selectedDetail.recipientEmail}</span>
              </div>
              <div>
                <span className="text-slate-500 block">Estado</span>
                <StatusBadge
                  value={mapStatusBadge(selectedDetail.status).badge}
                  customLabel={mapStatusBadge(selectedDetail.status).label}
                />
              </div>
              <div>
                <span className="text-slate-500 block">Proveedor / ID</span>
                <span className="font-mono text-slate-700 dark:text-slate-300">
                  {selectedDetail.provider ?? 'N/A'} · {selectedDetail.providerMessageId ?? '—'}
                </span>
              </div>
              <div>
                <span className="text-slate-500 block">Intentos</span>
                <span className="font-mono">
                  {selectedDetail.attemptCount} / {selectedDetail.maxAttempts}
                </span>
              </div>
            </div>

            {selectedDetail.lastError && (
              <AlertBanner tone="error" title="Último error registrado" message={selectedDetail.lastError} />
            )}

            <div>
              <h4 className="font-bold text-slate-800 dark:text-slate-100 mb-2">Auditoría de Intentos</h4>
              {selectedDetail.attempts.length === 0 ? (
                <p className="text-slate-500">Sin intentos ejecutados aún.</p>
              ) : (
                <div className="space-y-2">
                  {selectedDetail.attempts.map((a) => (
                    <div
                      key={a.id}
                      className="p-2.5 rounded-lg border border-slate-200 dark:border-slate-700 flex flex-wrap justify-between gap-2"
                    >
                      <div>
                        <span className="font-bold">Intento #{a.attemptNumber}</span> ({a.provider}) ·{' '}
                        <span className="font-mono">{a.status}</span> · {a.durationMs} ms
                        {a.errorMessage && (
                          <p className="text-rose-600 mt-1 font-mono break-all">
                            {a.errorCode}: {a.errorMessage}
                          </p>
                        )}
                      </div>
                      <span className="font-mono text-slate-400">{formatInstantDateTime(a.attemptedAt)}</span>
                    </div>
                  ))}
                </div>
              )}
            </div>

            <div>
              <h4 className="font-bold text-slate-800 dark:text-slate-100 mb-2">Contenido</h4>
              {selectedDetail.containsSecret ? (
                <div className="p-3 rounded-lg bg-amber-50 dark:bg-amber-950/40 text-amber-800 dark:text-amber-300 flex items-center gap-2">
                  <AlertTriangle className="h-4 w-4 shrink-0" />
                  <span>
                    Contenido redactado por seguridad: este tipo de correo incluye enlaces o tokens temporales privados.
                  </span>
                </div>
              ) : (
                <iframe
                  title="Contenido enviado"
                  sandbox=""
                  srcDoc={selectedDetail.htmlBody ?? ''}
                  className="w-full h-56 rounded-lg border border-slate-200 dark:border-slate-700 bg-white"
                />
              )}
            </div>

            {isSuperAdmin && (
              <div className="flex justify-end gap-2 pt-2">
                {selectedDetail.retryAllowed && (
                  <button
                    type="button"
                    disabled={actionBusy}
                    onClick={() => handleRetryMessage(selectedDetail.id)}
                    className="btn-primary text-xs"
                  >
                    <RotateCcw className="h-3.5 w-3.5" />
                    Reintentar Envío
                  </button>
                )}
                {(selectedDetail.status === 'QUEUED' || selectedDetail.status === 'RETRY_SCHEDULED') && (
                  <button
                    type="button"
                    disabled={actionBusy}
                    onClick={() => handleCancelMessage(selectedDetail.id)}
                    className="btn-secondary text-xs"
                  >
                    <Ban className="h-3.5 w-3.5" />
                    Cancelar Cola
                  </button>
                )}
              </div>
            )}
          </div>
        </Modal>
      )}
    </div>
  );
}
