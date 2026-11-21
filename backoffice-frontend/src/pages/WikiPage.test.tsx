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
      /Aprovisionamiento de Empresas y Perfiles Verticales/i,
    );

    await user.click(screen.getByTestId('bo-wiki-item-thermal-printing-security'));
    expect(screen.getByTestId('bo-wiki-reader')).toHaveTextContent(
      /reporting\.tcp_printing_enabled/i,
    );
  });

  it('filtra artículos en tiempo real mediante el buscador', async () => {
    const user = userEvent.setup();
    render(<WikiPage />);

    const searchInput = screen.getByTestId('bo-wiki-search');
    await user.type(searchInput, 'platform-backoffice');

    expect(screen.getByTestId('bo-wiki-list')).toHaveTextContent(
      /Segregación Control Plane/i,
    );
    expect(screen.queryByTestId('bo-wiki-item-plans-quotas')).not.toBeInTheDocument();
  });
});
