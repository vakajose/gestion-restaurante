import { describe, expect, it } from 'vitest';
import {
  protectTemplateBlocksInTables,
  renderTemplate,
  repairFosterParentedLoops,
  restoreTemplateBlocksFromDom,
} from './template-engine';

describe('template-engine (AST sin eval, TASK-1020)', () => {
  it('reemplaza variables simples y anidadas escapando caracteres HTML peligrosos', () => {
    const tpl = '<div>{{company.legalName}} - NIT: {{company.nit}} - Cli: {{customerName}}</div>';
    const out = renderTemplate(tpl, {
      company: { legalName: 'PowerFit <Gym>', nit: '1020304050' },
      customerName: 'Ana "XSS" <script>alert(1)</script>',
    });

    expect(out).toContain('PowerFit &lt;Gym&gt; - NIT: 1020304050');
    expect(out).toContain('Ana &quot;XSS&quot; &lt;script&gt;alert(1)&lt;/script&gt;');
  });

  it('permite HTML crudo controlado exclusivamente con triple llave {{{...}}}', () => {
    const tpl = '<tbody>{{{itemsRows}}}</tbody>';
    const out = renderTemplate(tpl, {
      itemsRows: '<tr><td>Mensualidad</td></tr>',
    });

    expect(out).toBe('<tbody><tr><td>Mensualidad</td></tr></tbody>');
  });

  it('evalúa bloques {{#if}}...{{else}}...{{/if}} y {{#unless}} incluyendo anidamiento', () => {
    const tpl =
      '{{#if isReprint}}<span>COPIA #{{receiptPrintCount}}</span>{{else}}<span>ORIGINAL</span>{{/if}}' +
      '{{#unless company.nit}}<span>SIN NIT</span>{{/unless}}' +
      '{{#if company.logoUrl}}<img src="{{company.logoUrl}}"/>{{/if}}';

    const reprintOut = renderTemplate(tpl, {
      isReprint: true,
      receiptPrintCount: 3,
      company: { logoUrl: '/uploads/logo.png' },
    });
    expect(reprintOut).toContain('COPIA #3');
    expect(reprintOut).not.toContain('ORIGINAL');
    expect(reprintOut).toContain('SIN NIT');
    expect(reprintOut).toContain('<img src="/uploads/logo.png"/>');

    const origOut = renderTemplate(tpl, {
      isReprint: false,
      company: { nit: '998877' },
    });
    expect(origOut).toContain('ORIGINAL');
    expect(origOut).not.toContain('SIN NIT');
    expect(origOut).not.toContain('<img');
  });

  it('itera arreglos con {{#each}} accediendo a propiedades, {{this}}, {{@index}} y contexto padre', () => {
    const tpl =
      '<ul>{{#each items}}<li>{{@index}}: {{quantity}}x {{name}} = {{currency}} {{totalFormatted}}</li>{{/each}}</ul>' +
      '<table><tr>{{#each columns}}<th>{{this}}</th>{{/each}}</tr>' +
      '<tbody>{{#each rows}}<tr>{{#each this}}<td>{{this}}</td>{{/each}}</tr>{{/each}}</tbody></table>';

    const out = renderTemplate(tpl, {
      currency: 'Bs.',
      items: [
        { quantity: 1, name: 'Plan Full', totalFormatted: '250.00' },
        { quantity: 2, name: 'Agua', totalFormatted: '16.00' },
      ],
      columns: ['Socio', 'Estado'],
      rows: [
        ['Carlos', 'ACTIVO'],
        ['Lucía', 'ACTIVO'],
      ],
    });

    expect(out).toContain('0: 1x Plan Full = Bs. 250.00');
    expect(out).toContain('1: 2x Agua = Bs. 16.00');
    expect(out).toContain('<th>Socio</th><th>Estado</th>');
    expect(out).toContain('<td>Carlos</td><td>ACTIVO</td>');
  });

  it('preserva bloques {{#each}} dentro de <table> tras ida y vuelta por DOM innerHTML (WYSIWYG)', () => {
    const original =
      '<div class="receipt">' +
      '<table class="items-table"><thead><tr><th>Cant / Ítem</th><th>Total</th></tr></thead>' +
      '<tbody>{{#each items}}<tr><td>{{quantity}}x {{name}}</td><td class="right">{{totalFormatted}}</td></tr>{{/each}}</tbody></table>' +
      '<table class="totals-table"><tr><td>Subtotal:</td><td class="right">{{currency}} {{subtotalFormatted}}</td></tr>' +
      '{{#each discounts}}<tr><td>Desc. {{label}}:</td><td class="right">-{{currency}} {{amountFormatted}}</td></tr>{{/each}}' +
      '<tr><td class="bold">TOTAL:</td><td class="right bold">{{currency}} {{totalFormatted}}</td></tr></table>' +
      '</div>';

    const domSafe = protectTemplateBlocksInTables(original);
    const host = document.createElement('div');
    host.innerHTML = domSafe;
    const restored = restoreTemplateBlocksFromDom(host.innerHTML);

    const rendered = renderTemplate(restored, {
      currency: 'Bs.',
      subtotalFormatted: '60.00',
      totalFormatted: '60.00',
      items: [{ quantity: 2, name: 'Bife Chorizo', totalFormatted: '60.00' }],
      discounts: [],
    });

    expect(rendered).toContain('2x Bife Chorizo');
    expect(rendered).not.toContain('Desc. :');
    expect(rendered).not.toContain('-Bs.');
  });

  it('repara automáticamente plantillas ya corruptas por foster-parenting de HTML5 en <table>', () => {
    const corrupted =
      '<div class="receipt">{{#each items}}{{/each}}<table class="items-table"><thead><tr><th>Cant / Ítem</th><th>Total</th></tr></thead>' +
      '<tbody><tr><td>{{quantity}}x {{name}}</td><td class="right">{{totalFormatted}}</td></tr></tbody></table>' +
      '{{#each discounts}}{{/each}}<table class="totals-table"><tbody><tr><td>Subtotal:</td><td class="right">{{currency}} {{subtotalFormatted}}</td></tr>' +
      '<tr><td>Desc. {{label}}:</td><td class="right">-{{currency}} {{amountFormatted}}</td></tr>' +
      '<tr><td class="bold">TOTAL:</td><td class="right bold">{{currency}} {{totalFormatted}}</td></tr></tbody></table></div>';

    const healed = repairFosterParentedLoops(corrupted);
    const rendered = renderTemplate(healed, {
      currency: 'Bs.',
      subtotalFormatted: '105.00',
      totalFormatted: '105.00',
      items: [
        { quantity: 1, name: 'Bife Chorizo a la Carta', totalFormatted: '65.00' },
        { quantity: 1, name: 'Bife con huevo', totalFormatted: '20.00' },
        { quantity: 1, name: 'Chuleta de Res', totalFormatted: '20.00' },
      ],
      discounts: [],
    });

    expect(rendered).toContain('1x Bife Chorizo a la Carta');
    expect(rendered).toContain('1x Bife con huevo');
    expect(rendered).toContain('1x Chuleta de Res');
    expect(rendered).not.toContain('Desc. :');
  });
});
