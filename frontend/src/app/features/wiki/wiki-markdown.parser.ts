export interface WikiInlineSegment {
  kind: 'text' | 'bold' | 'code';
  text: string;
}

export interface WikiFaqItem {
  question: string;
  answer: WikiInlineSegment[];
}

export type WikiCalloutTone = 'warning' | 'offline' | 'tip';

export type WikiBlock =
  | { kind: 'heading'; level: 1 | 2 | 3; segments: WikiInlineSegment[] }
  | { kind: 'paragraph'; segments: WikiInlineSegment[] }
  | { kind: 'list'; ordered: boolean; items: WikiInlineSegment[][] }
  | { kind: 'callout'; tone: WikiCalloutTone; segments: WikiInlineSegment[] }
  | { kind: 'code'; language: string; code: string }
  | { kind: 'figure'; mediaKind: 'diagram' | 'screenshot'; src: string; alt: string }
  | { kind: 'video'; title: string; src: string }
  | { kind: 'faq'; items: WikiFaqItem[] };

const SAFE_WIKI_DIAGRAM_SRC_REGEX = /^\/assets\/(wiki-diagrams|wiki\/diagrams)\/[a-z0-9_-]+\.svg$/;
const SAFE_WIKI_SCREENSHOT_SRC_REGEX = /^\/assets\/wiki\/screenshots\/[a-z0-9_-]+\.webp$/;
const SAFE_WIKI_VIDEO_SRC_REGEX = /^\/assets\/wiki\/clips\/[a-z0-9_-]+\.(mp4|webm)$/;
const STANDALONE_IMAGE_REGEX = /^!\[([^\]]*)\]\(([^)\s]+)\)$/;
const STANDALONE_VIDEO_REGEX = /^::video\[([^\]]*)\]\(([^)\s]+)\)$/;
const FAQ_LINE_REGEX = /^\?{3}\s+(.+)$/;

/**
 * Parsea texto Markdown controlado en un AST tipado para renderizado seguro
 * mediante interpolación Angular {{ }} sin usar [innerHTML] (Cero riesgo XSS).
 */
export function parseWikiMarkdown(markdown: string): WikiBlock[] {
  const source = (markdown ?? '').replace(/\r\n?/g, '\n');
  const lines = source.split('\n');
  const blocks: WikiBlock[] = [];

  let i = 0;
  while (i < lines.length) {
    const rawLine = lines[i];
    const trimmed = rawLine.trim();

    if (!trimmed) {
      i++;
      continue;
    }

    // Bloque de código cercado (```lang ... ```)
    if (trimmed.startsWith('```')) {
      const language = trimmed.slice(3).trim();
      const codeLines: string[] = [];
      i++;
      while (i < lines.length && !lines[i].trim().startsWith('```')) {
        codeLines.push(lines[i]);
        i++;
      }
      if (i < lines.length && lines[i].trim().startsWith('```')) {
        i++;
      }
      blocks.push({ kind: 'code', language, code: codeLines.join('\n') });
      continue;
    }

    // Micro-clip local seguro (::video[título](/assets/wiki/clips/slug.mp4|.webm))
    const videoMatch = STANDALONE_VIDEO_REGEX.exec(trimmed);
    if (videoMatch) {
      const candidateSrc = videoMatch[2].trim();
      if (SAFE_WIKI_VIDEO_SRC_REGEX.test(candidateSrc)) {
        blocks.push({
          kind: 'video',
          title: videoMatch[1].trim() || 'Video rápido',
          src: candidateSrc,
        });
      }
      i++;
      continue;
    }

    // Imagen / diagrama local validado estrictamente (.svg o .webp)
    const imageMatch = STANDALONE_IMAGE_REGEX.exec(trimmed);
    if (imageMatch) {
      const candidateSrc = imageMatch[2].trim();
      if (SAFE_WIKI_DIAGRAM_SRC_REGEX.test(candidateSrc)) {
        blocks.push({
          kind: 'figure',
          mediaKind: 'diagram',
          alt: imageMatch[1].trim() || 'Diagrama operativo Tecton',
          src: candidateSrc,
        });
        i++;
        continue;
      }
      if (SAFE_WIKI_SCREENSHOT_SRC_REGEX.test(candidateSrc)) {
        blocks.push({
          kind: 'figure',
          mediaKind: 'screenshot',
          alt: imageMatch[1].trim() || 'Captura de pantalla Tecton',
          src: candidateSrc,
        });
        i++;
        continue;
      }
      i++;
      continue;
    }

    // Acordeón FAQ (??? Pregunta ...)
    const faqMatch = FAQ_LINE_REGEX.exec(trimmed);
    if (faqMatch) {
      const items: WikiFaqItem[] = [];
      while (i < lines.length) {
        const currentTrimmed = lines[i].trim();
        const currentFaq = FAQ_LINE_REGEX.exec(currentTrimmed);
        if (!currentFaq) {
          break;
        }
        const question = currentFaq[1].trim();
        const answerLines: string[] = [];
        i++;
        while (i < lines.length) {
          const ansTrimmed = lines[i].trim();
          if (!ansTrimmed || FAQ_LINE_REGEX.test(ansTrimmed)) {
            break;
          }
          answerLines.push(ansTrimmed);
          i++;
        }
        items.push({
          question,
          answer: parseInlineSegments(answerLines.join(' ')),
        });
        while (i < lines.length && !lines[i].trim()) {
          // Solo consumir líneas en blanco si continúa otra pregunta ???
          let lookahead = i;
          while (lookahead < lines.length && !lines[lookahead].trim()) {
            lookahead++;
          }
          if (lookahead < lines.length && FAQ_LINE_REGEX.test(lines[lookahead].trim())) {
            i = lookahead;
          } else {
            break;
          }
        }
      }
      blocks.push({ kind: 'faq', items });
      continue;
    }

    // Encabezados (#, ##, ###)
    const headingMatch = /^(#{1,3})\s+(.+)$/.exec(trimmed);
    if (headingMatch) {
      const level = headingMatch[1].length as 1 | 2 | 3;
      blocks.push({
        kind: 'heading',
        level,
        segments: parseInlineSegments(headingMatch[2]),
      });
      i++;
      continue;
    }

    // Callouts / blockquotes (> ...) con 3 tonos semánticos: warning, offline, tip
    if (trimmed.startsWith('>')) {
      const quoteLines: string[] = [];
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        quoteLines.push(lines[i].trim().replace(/^>\s?/, ''));
        i++;
      }
      const joined = quoteLines.join(' ').trim();
      const upper = joined.toUpperCase();
      let tone: WikiCalloutTone = 'tip';
      if (
        upper.startsWith('[!]') ||
        upper.startsWith('IMPORTANTE:') ||
        upper.startsWith('ATENCIÓN:') ||
        upper.startsWith('ATENCION:') ||
        upper.startsWith('PRECAUCIÓN:') ||
        upper.startsWith('PRECAUCION:')
      ) {
        tone = 'warning';
      } else if (
        upper.startsWith('[OFFLINE]') ||
        upper.startsWith('SIN CONEXIÓN:') ||
        upper.startsWith('SIN CONEXION:')
      ) {
        tone = 'offline';
      }
      const cleanText = joined
        .replace(/^\[(?:!|OFFLINE|TIP)\]\s*/i, '')
        .trim();
      blocks.push({
        kind: 'callout',
        tone,
        segments: parseInlineSegments(cleanText),
      });
      continue;
    }

    // Listas desordenadas (- o *)
    if (/^[-*]\s+/.test(trimmed)) {
      const items: WikiInlineSegment[][] = [];
      while (i < lines.length && /^[-*]\s+/.test(lines[i].trim())) {
        const itemText = lines[i].trim().replace(/^[-*]\s+/, '');
        items.push(parseInlineSegments(itemText));
        i++;
      }
      blocks.push({ kind: 'list', ordered: false, items });
      continue;
    }

    // Listas ordenadas (1. )
    if (/^\d+\.\s+/.test(trimmed)) {
      const items: WikiInlineSegment[][] = [];
      while (i < lines.length && /^\d+\.\s+/.test(lines[i].trim())) {
        const itemText = lines[i].trim().replace(/^\d+\.\s+/, '');
        items.push(parseInlineSegments(itemText));
        i++;
      }
      blocks.push({ kind: 'list', ordered: true, items });
      continue;
    }

    // Párrafo continuo
    const paragraphLines: string[] = [trimmed];
    i++;
    while (
      i < lines.length &&
      lines[i].trim().length > 0 &&
      !lines[i].trim().startsWith('#') &&
      !lines[i].trim().startsWith('>') &&
      !lines[i].trim().startsWith('```') &&
      !STANDALONE_IMAGE_REGEX.test(lines[i].trim()) &&
      !STANDALONE_VIDEO_REGEX.test(lines[i].trim()) &&
      !FAQ_LINE_REGEX.test(lines[i].trim()) &&
      !/^[-*]\s+/.test(lines[i].trim()) &&
      !/^\d+\.\s+/.test(lines[i].trim())
    ) {
      paragraphLines.push(lines[i].trim());
      i++;
    }
    blocks.push({
      kind: 'paragraph',
      segments: parseInlineSegments(paragraphLines.join(' ')),
    });
  }

  return blocks;
}

export function parseInlineSegments(text: string): WikiInlineSegment[] {
  if (!text) {
    return [];
  }

  const segments: WikiInlineSegment[] = [];
  const tokenRegex = /(\*\*[^*]+\*\*|`[^`]+`)/g;
  let lastIndex = 0;

  let match = tokenRegex.exec(text);
  while (match !== null) {
    if (match.index > lastIndex) {
      segments.push({ kind: 'text', text: text.slice(lastIndex, match.index) });
    }
    const token = match[0];
    if (token.startsWith('**') && token.endsWith('**')) {
      segments.push({ kind: 'bold', text: token.slice(2, -2) });
    } else if (token.startsWith('`') && token.endsWith('`')) {
      segments.push({ kind: 'code', text: token.slice(1, -1) });
    }
    lastIndex = match.index + token.length;
    match = tokenRegex.exec(text);
  }

  if (lastIndex < text.length) {
    segments.push({ kind: 'text', text: text.slice(lastIndex) });
  }

  return segments;
}
