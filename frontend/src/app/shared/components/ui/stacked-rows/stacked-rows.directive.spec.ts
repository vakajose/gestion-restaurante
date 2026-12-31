import { Component } from '@angular/core';
import { TestBed } from '@angular/core/testing';
import { StackedCellDirective, StackedRowsDirective } from './stacked-rows.directive';

@Component({
  standalone: true,
  imports: [StackedRowsDirective, StackedCellDirective],
  template: `
    <table appStackedRows>
      <thead><tr><th>Cajero</th><th>Ventas</th></tr></thead>
      <tbody>
        <tr>
          <td appStackedCell="title">Ana</td>
          <td appStackedCell="value" stackedLabel="Ventas">10</td>
        </tr>
      </tbody>
    </table>
  `,
})
class HostComponent {}

describe('Filas apiladas para móvil (TASK-1135)', () => {
  function render(): HTMLElement {
    const fixture = TestBed.createComponent(HostComponent);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  it('coloca cada celda en su zona y conserva el nombre de la columna', () => {
    const root = render();
    const value = root.querySelector('td[data-stacked-cell="value"]');

    expect(root.querySelector('td[data-stacked-cell="title"]')?.textContent).toBe('Ana');
    expect(value?.getAttribute('data-stacked-label')).toBe('Ventas');
    expect(root.querySelector('td[data-stacked-cell="title"]')?.hasAttribute('data-stacked-label')).toBe(false);
  });

  it('sigue siendo una tabla para lectores de pantalla aunque cambie su aspecto', () => {
    const root = render();

    expect(root.querySelector('table.stacked-rows')?.getAttribute('role')).toBe('table');
    expect(root.querySelectorAll('td[role="cell"]').length).toBe(2);
  });
});
