import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { describe, expect, it } from 'vitest';
import { WikiPage } from './WikiPage';

describe('WikiPage (Backoffice SaaS)', () => {
  it('renderiza los manuales operativos y permite cambiar de artículo', async () => {
    const user = userEvent.setup();
    render(<WikiPage />);

    expect(screen.getByText(/Wiki y Manuales de Plataforma/i)).toBeInTheDocument();
    expect(screen.getByTestId('bo-wiki-reader')).toHaveTextContent(
      /Alta de Empresas y Selección de Rubro/i,
    );

    await user.click(screen.getByTestId('bo-wiki-item-thermal-printing-security'));
    expect(screen.getByTestId('bo-wiki-reader')).toHaveTextContent(
      /Soporte de Impresoras Térmicas y Estaciones de Ticket/i,
    );
    expect(screen.getByTestId('bo-wiki-reader')).toHaveTextContent(/impresión de prueba/i);
  });

  it('filtra artículos en tiempo real mediante el buscador y evita jerga técnica interna (TASK-917)', async () => {
    const user = userEvent.setup();
    render(<WikiPage />);

    const searchInput = screen.getByTestId('bo-wiki-search');
    await user.type(searchInput, 'auditoría');

    expect(screen.getByTestId('bo-wiki-list')).toHaveTextContent(
      /Control de Administradores, Seguridad y Auditoría/i,
    );
    expect(screen.queryByTestId('bo-wiki-item-plans-quotas')).not.toBeInTheDocument();

    const fullText = document.body.textContent || '';
    for (const forbidden of [
      'GET /api/',
      'mustChangePassword',
      'RFC1918',
      'platform-backoffice',
      'reporting.tcp_printing_enabled',
      'AppRoutes',
    ]) {
      expect(fullText).not.toContain(forbidden);
    }
  });
});
