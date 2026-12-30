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

  it('debe parsear diagramas locales SVG y capturas WebP como figure y rechazar rutas externas, traversal o extensiones no permitidas', () => {
    const safeSvgLegacy = '![Flujo de Planes](/assets/wiki-diagrams/flujo_planes_pos.svg)';
    expect(parseWikiMarkdown(safeSvgLegacy)).toEqual([
      {
        kind: 'figure',
        mediaKind: 'diagram',
        alt: 'Flujo de Planes',
        src: '/assets/wiki-diagrams/flujo_planes_pos.svg',
      },
    ]);

    const safeSvgNew = '![Anulación con PIN](/assets/wiki/diagrams/anulacion_pin.svg)';
    expect(parseWikiMarkdown(safeSvgNew)).toEqual([
      {
        kind: 'figure',
        mediaKind: 'diagram',
        alt: 'Anulación con PIN',
        src: '/assets/wiki/diagrams/anulacion_pin.svg',
      },
    ]);

    const safeWebp = '![Pantalla POS](/assets/wiki/screenshots/pos_cobro.webp)';
    expect(parseWikiMarkdown(safeWebp)).toEqual([
      {
        kind: 'figure',
        mediaKind: 'screenshot',
        alt: 'Pantalla POS',
        src: '/assets/wiki/screenshots/pos_cobro.webp',
      },
    ]);

    const unsafeInputs = [
      '![Evil](https://attacker.tld/evil.svg)',
      '![XSS](javascript:alert(1))',
      '![Traversal](/assets/wiki-diagrams/../secrets.svg)',
      '![TraversalWebp](/assets/wiki/screenshots/../secret.webp)',
      '![Png](/assets/wiki-diagrams/foto.png)',
    ];
    for (const bad of unsafeInputs) {
      const blocks = parseWikiMarkdown(bad);
      expect(blocks.every((b) => b.kind !== 'figure')).toBe(true);
    }
  });

  it('debe parsear los 3 tonos semánticos de callout: warning, offline y tip', () => {
    const md = [
      '> ATENCIÓN: Las anulaciones quedan registradas.',
      '',
      '> [OFFLINE] Puedes cobrar aunque se corte internet.',
      '',
      '> SIN CONEXIÓN: Todo se sincroniza automáticamente.',
      '',
      '> [TIP] Revisa el monto antes de confirmar.',
      '',
      '> CONSEJO: Haz una impresión de prueba.',
      '',
      '> [!] Verifica la gaveta.',
      '',
      '> PRECAUCIÓN: No cierres la ventana mientras guarda.',
    ].join('\n');

    const blocks = parseWikiMarkdown(md);
    expect(blocks.length).toBe(7);
    expect(blocks[0]).toMatchObject({ kind: 'callout', tone: 'warning' });
    expect(blocks[1]).toMatchObject({ kind: 'callout', tone: 'offline' });
    expect(blocks[2]).toMatchObject({ kind: 'callout', tone: 'offline' });
    expect(blocks[3]).toMatchObject({ kind: 'callout', tone: 'tip' });
    expect(blocks[4]).toMatchObject({ kind: 'callout', tone: 'tip' });
    expect(blocks[5]).toMatchObject({ kind: 'callout', tone: 'warning' });
    expect(blocks[6]).toMatchObject({ kind: 'callout', tone: 'warning' });
  });

  it('debe parsear micro-clips locales MP4/WebM seguros y rechazar rutas externas o traversal', () => {
    const safeMp4 = '::video[Cobro rápido en POS](/assets/wiki/clips/cobro_pos.mp4)';
    expect(parseWikiMarkdown(safeMp4)).toEqual([
      {
        kind: 'video',
        title: 'Cobro rápido en POS',
        src: '/assets/wiki/clips/cobro_pos.mp4',
      },
    ]);

    const safeWebm = '::video[Check-in QR](/assets/wiki/clips/checkin_qr.webm)';
    expect(parseWikiMarkdown(safeWebm)).toEqual([
      {
        kind: 'video',
        title: 'Check-in QR',
        src: '/assets/wiki/clips/checkin_qr.webm',
      },
    ]);

    const unsafeVideos = [
      '::video[Evil](https://evil.tld/video.mp4)',
      '::video[Traversal](/assets/wiki/clips/../secret.mp4)',
      '::video[BadExt](/assets/wiki/clips/clip.avi)',
    ];
    for (const bad of unsafeVideos) {
      const blocks = parseWikiMarkdown(bad);
      expect(blocks.every((b) => b.kind !== 'video')).toBe(true);
    }
  });

  it('debe parsear bloques FAQ de acordeón con sintaxis ??? agrupados en un solo bloque faq', () => {
    const md = [
      '??? No veo el botón Anular',
      'Verifica que tu usuario tenga permiso o solicita **PIN de supervisor**.',
      '',
      '??? Anulé un ticket pero mi caja muestra diferencia',
      'Revisa en `Control de Caja` si el cobro fue en efectivo o QR.',
    ].join('\n');

    const blocks = parseWikiMarkdown(md);
    expect(blocks.length).toBe(1);
    expect(blocks[0].kind).toBe('faq');
    if (blocks[0].kind === 'faq') {
      expect(blocks[0].items.length).toBe(2);
      expect(blocks[0].items[0].question).toBe('No veo el botón Anular');
      expect(blocks[0].items[0].answer.some((s) => s.kind === 'bold' && s.text === 'PIN de supervisor')).toBe(true);
      expect(blocks[0].items[1].question).toBe('Anulé un ticket pero mi caja muestra diferencia');
      expect(blocks[0].items[1].answer.some((s) => s.kind === 'code' && s.text === 'Control de Caja')).toBe(true);
    }
  });
});
