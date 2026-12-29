export interface WikiInlineSegment {
  kind: 'text' | 'bold' | 'code';
  text: string;
}

export type WikiBlock =
  | { kind: 'heading'; level: 1 | 2 | 3; segments: WikiInlineSegment[] }
  | { kind: 'paragraph'; segments: WikiInlineSegment[] }
  | { kind: 'list'; ordered: boolean; items: WikiInlineSegment[][] }
  | { kind: 'callout'; tone: 'info' | 'warning'; segments: WikiInlineSegment[] }
  | { kind: 'code'; language: string; code: string }
  | { kind: 'figure'; src: string; alt: string };

const SAFE_WIKI_DIAGRAM_SRC_REGEX = /^\/assets\/wiki-diagrams\/[a-z0-9_-]+\.svg$/;
const STANDALONE_IMAGE_REGEX = /^!\[([^\]]*)\]\(([^)\s]+)\)$/;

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

    // Imagen / diagrama local validado estrictamente (![alt](/assets/wiki-diagrams/slug.svg))
    const imageMatch = STANDALONE_IMAGE_REGEX.exec(trimmed);
    if (imageMatch) {
      const candidateSrc = imageMatch[2].trim();
      if (SAFE_WIKI_DIAGRAM_SRC_REGEX.test(candidateSrc)) {
        blocks.push({
          kind: 'figure',
          alt: imageMatch[1].trim() || 'Diagrama operativo Tecton',
          src: candidateSrc,
        });
        i++;
        continue;
      }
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

    // Callouts / blockquotes (> ...)
    if (trimmed.startsWith('>')) {
      const quoteLines: string[] = [];
      while (i < lines.length && lines[i].trim().startsWith('>')) {
        quoteLines.push(lines[i].trim().replace(/^>\s?/, ''));
        i++;
      }
      const joined = quoteLines.join(' ').trim();
      const isWarning =
        joined.startsWith('[!]') ||
        joined.toUpperCase().startsWith('IMPORTANTE:') ||
        joined.toUpperCase().startsWith('ATENCIÓN:');
      const cleanText = joined.replace(/^\[!\]\s*/, '');
      blocks.push({
        kind: 'callout',
        tone: isWarning ? 'warning' : 'info',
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
