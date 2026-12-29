import { parseWikiMarkdown } from './wiki-markdown.parser';

describe('parseWikiMarkdown (XSS-safe AST)', () => {
  it('debe parsear encabezados, listas, callouts, negritas y código en bloques tipados', () => {
    const md = [
      '# Título Principal',
      '',
      'Usa **Ctrl+D** para guardar tu enlace `/t/mi-local`.',
      '',
      '- Paso **uno**',
      '- Paso `dos`',
      '',
      '> IMPORTANTE: Verifica tu turno abierto antes de cobrar.',
      '',
      '```bash',
      'echo "ok"',
      '```',
    ].join('\n');

    const blocks = parseWikiMarkdown(md);
    expect(blocks.length).toBe(5);
    expect(blocks[0].kind).toBe('heading');
    expect(blocks[1].kind).toBe('paragraph');
    expect(blocks[2].kind).toBe('list');
    expect(blocks[3].kind).toBe('callout');
    expect(blocks[4].kind).toBe('code');
    if (blocks[3].kind === 'callout') {
      expect(blocks[3].tone).toBe('warning');
    }
  });

  it('debe conservar payloads HTML/script como texto plano inocuo sin ejecutar ni interpretar HTML', () => {
    const xssPayload = 'Texto <script>alert("xss")</script> y <img src=x onerror=alert(1)>';
    const blocks = parseWikiMarkdown(xssPayload);

    expect(blocks.length).toBe(1);
    expect(blocks[0].kind).toBe('paragraph');
    if (blocks[0].kind === 'paragraph') {
      expect(blocks[0].segments[0]).toEqual({
        kind: 'text',
        text: xssPayload,
      });
    }
  });

  it('debe parsear diagramas locales SVG bajo /assets/wiki-diagrams/ como figure y rechazar rutas externas o traversal', () => {
    const safeMd = '![Flujo de Planes](/assets/wiki-diagrams/flujo_planes_pos.svg)';
    const safeBlocks = parseWikiMarkdown(safeMd);
    expect(safeBlocks).toEqual([
      {
        kind: 'figure',
        alt: 'Flujo de Planes',
        src: '/assets/wiki-diagrams/flujo_planes_pos.svg',
      },
    ]);

    const unsafeInputs = [
      '![Evil](https://attacker.tld/evil.svg)',
      '![XSS](javascript:alert(1))',
      '![Traversal](/assets/wiki-diagrams/../secrets.svg)',
      '![Png](/assets/wiki-diagrams/foto.png)',
    ];
    for (const bad of unsafeInputs) {
      const blocks = parseWikiMarkdown(bad);
      expect(blocks.every((b) => b.kind !== 'figure')).toBe(true);
    }
  });
});
