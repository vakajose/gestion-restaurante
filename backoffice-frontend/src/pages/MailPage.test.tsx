import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { beforeEach, describe, expect, it, vi } from 'vitest';
import { MailPage } from './MailPage';

const mocks = vi.hoisted(() => ({
  getConfig: vi.fn(),
  updateConfig: vi.fn(),
  sendTestEmail: vi.fn(),
  listTemplates: vi.fn(),
  previewTemplate: vi.fn(),
  updateTemplate: vi.fn(),
  resetTemplate: vi.fn(),
  sendTemplateTestEmail: vi.fn(),
  getQueueStats: vi.fn(),
  searchMessages: vi.fn(),
  getMessageDetail: vi.fn(),
  retryMessage: vi.fn(),
  cancelMessage: vi.fn(),
}));

vi.mock('../context/authContext', () => ({
  useAuth: () => ({
    isSuperAdmin: true,
    admin: {
      adminId: 'admin-1',
      username: 'superadmin',
      email: 'ops@tecton.work',
      fullName: 'Superadmin',
      role: 'SUPERADMIN',
      mustChangePassword: false,
    },
  }),
}));

vi.mock('../services/backofficeApi', () => ({
  mailApi: mocks,
}));

describe('MailPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mocks.getConfig.mockResolvedValue({
      enabled: true,
      provider: 'SMTP',
      fromAddress: 'no-reply@tecton.work',
      fromName: 'Tecton',
      replyTo: null,
      smtpHost: 'smtp-relay.brevo.com',
      smtpPort: 587,
      smtpUsername: 'c7db6a001@smtp-brevo.com',
      hasPassword: true,
      smtpAuth: true,
      smtpStarttls: true,
      sandboxOverrideRecipient: null,
      dailyQuotaLimit: 300,
      retryMaxAttempts: 4,
      retryInitialDelaySeconds: 60,
      retryBackoffMultiplier: 3,
      retryMaxDelaySeconds: 3600,
      updatedAt: null,
      updatedBy: null,
    });
    mocks.listTemplates.mockResolvedValue([
      {
        code: 'ONBOARDING_WELCOME',
        name: 'Bienvenida',
        description: 'Bienvenida negocio',
        subjectTemplate: 'Bienvenido {{tenantName}}',
        htmlBody: '<p>Hola {{ownerName}}</p>',
        textBody: 'Hola {{ownerName}}',
        active: true,
        redactBodyInLog: false,
        variables: [
          {
            key: 'ownerName',
            label: 'Propietario',
            description: 'Nombre del dueño',
            sampleValue: 'Ana',
            urlVariable: false,
          },
        ],
        updatedAt: null,
        updatedBy: null,
      },
    ]);
    mocks.getQueueStats.mockResolvedValue({
      sentToday: 12,
      dailyQuotaLimit: 300,
      quotaPercent: 4,
      queuedOrRetrying: 1,
      failedLast24h: 0,
    });
    mocks.searchMessages.mockResolvedValue({
      content: [
        {
          id: 'msg-1',
          tenantId: null,
          templateCode: 'ONBOARDING_WELCOME',
          recipientEmail: 'cliente@tecton.work',
          effectiveRecipientEmail: 'cliente@tecton.work',
          subject: 'Bienvenido',
          containsSecret: false,
          status: 'SENT',
          provider: 'SMTP',
          providerMessageId: '<id-1@tecton.work>',
          attemptCount: 1,
          maxAttempts: 4,
          nextAttemptAt: null,
          sentAt: '2026-12-22T01:00:00Z',
          lastError: null,
          createdAt: '2026-12-22T01:00:00Z',
          updatedAt: '2026-12-22T01:00:00Z',
        },
      ],
      totalPages: 1,
      totalElements: 1,
      number: 0,
      size: 15,
    });
    mocks.getMessageDetail.mockResolvedValue({
      id: 'msg-1',
      tenantId: null,
      templateCode: 'ONBOARDING_WELCOME',
      recipientEmail: 'cliente@tecton.work',
      effectiveRecipientEmail: 'cliente@tecton.work',
      subject: 'Bienvenido',
      htmlBody: '<p>Hola Ana</p>',
      textBody: 'Hola Ana',
      containsSecret: false,
      retryAllowed: false,
      status: 'SENT',
      provider: 'SMTP',
      providerMessageId: '<id-1@tecton.work>',
      attemptCount: 1,
      maxAttempts: 4,
      nextAttemptAt: null,
      sentAt: '2026-12-22T01:00:00Z',
      lastError: null,
      createdAt: '2026-12-22T01:00:00Z',
      updatedAt: '2026-12-22T01:00:00Z',
      attempts: [
        {
          id: 'att-1',
          attemptNumber: 1,
          provider: 'SMTP',
          status: 'SUCCESS',
          providerMessageId: '<id-1@tecton.work>',
          errorCode: null,
          errorMessage: null,
          durationMs: 145,
          attemptedAt: '2026-12-22T01:00:00Z',
        },
      ],
    });
  });

  it('loads mail config, saves retry policy, previews templates and inspects queue detail', async () => {
    mocks.updateConfig.mockResolvedValueOnce({
      enabled: true,
      provider: 'SMTP',
      fromAddress: 'no-reply@tecton.work',
      fromName: 'Tecton',
      replyTo: null,
      smtpHost: 'smtp-relay.brevo.com',
      smtpPort: 587,
      smtpUsername: 'c7db6a001@smtp-brevo.com',
      hasPassword: true,
      smtpAuth: true,
      smtpStarttls: true,
      sandboxOverrideRecipient: null,
      dailyQuotaLimit: 300,
      retryMaxAttempts: 5,
      retryInitialDelaySeconds: 60,
      retryBackoffMultiplier: 3,
      retryMaxDelaySeconds: 3600,
      updatedAt: null,
      updatedBy: null,
    });
    mocks.previewTemplate.mockResolvedValueOnce({
      subject: 'Bienvenido Demo',
      wrappedHtml: '<html><body>Hola Ana</body></html>',
      textBody: 'Hola Ana',
      unknownVariables: [],
    });

    render(<MailPage />);

    await waitFor(() => {
      expect(screen.getByText('Proveedor, Identidad y Reintentos')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Guardar Configuración/i }));
    await waitFor(() => {
      expect(mocks.updateConfig).toHaveBeenCalled();
    });

    fireEvent.click(screen.getByRole('button', { name: /Plantillas/i }));
    fireEvent.click(screen.getByRole('button', { name: /Actualizar Vista Previa/i }));
    await waitFor(() => {
      expect(mocks.previewTemplate).toHaveBeenCalledWith('ONBOARDING_WELCOME', expect.any(Object));
      expect(screen.getByTitle('Vista previa de correo')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Monitor & Cola/i }));
    await waitFor(() => {
      expect(screen.getByText('cliente@tecton.work')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Ver Detalle/i }));
    await waitFor(() => {
      expect(screen.getByText(/Intento #1/)).toBeInTheDocument();
    });
  });
});
