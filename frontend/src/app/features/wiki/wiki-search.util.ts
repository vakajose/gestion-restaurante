import { WikiArticle } from './wiki-articles.data';

/**
 * Normaliza texto para búsqueda offline tolerante a tildes y mayúsculas.
 */
export function normalizeWikiText(value: string): string {
  return (value ?? '')
    .toLowerCase()
    .normalize('NFD')
    .replace(/[\u0300-\u036f]/g, '')
    .trim();
}

/**
 * Diccionario de sinónimos cotidianos (lenguaje de mostrador -> términos de la Wiki).
 */
const WIKI_SYNONYMS: Record<string, string[]> = {
  'devolver plata': ['anulacion', 'anular', 'reembolso'],
  devolucion: ['anulacion', 'anular', 'reembolso'],
  reembolso: ['anulacion', 'anular'],
  deshacer: ['anulacion', 'anular'],
  recibo: ['ticket', 'comprobante', 'impresion'],
  boleta: ['ticket', 'comprobante', 'impresion'],
  factura: ['comprobante', 'compras'],
  menu: ['lista de ventas', 'listas de venta', 'catalogo'],
  internet: ['sin conexion', 'offline', 'sincronizar'],
  red: ['sin conexion', 'impresora', 'wifi'],
  wifi: ['impresora', 'red', 'sin conexion'],
  offline: ['sin conexion', 'sincronizar'],
  socio: ['cliente', 'miembro', 'qr', 'recepcion'],
  miembro: ['socio', 'cliente', 'qr'],
  carnet: ['documento', 'qr', 'kiosco', 'recepcion'],
  impresora: ['impresion', 'termica', 'escpos'],
  termica: ['impresion', 'termica', 'escpos', 'impresora'],
  termicas: ['impresion', 'termica', 'escpos', 'impresora'],
  gaveta: ['caja', 'arqueo', 'turno'],
  cierre: ['arqueo', 'jornada', 'turno'],
  clave: ['pin', 'supervisor', 'seguridad', 'contrasena'],
  sueldo: ['compensaciones', 'liquidaciones', 'pagos', 'personal'],
  coach: ['personal', 'colaboradores', 'horarios'],
  entrenador: ['personal', 'colaboradores', 'horarios'],
};

function expandSynonymTerms(normalizedQuery: string): string[] {
  const expanded = new Set<string>();

  for (const [phrase, targets] of Object.entries(WIKI_SYNONYMS)) {
    const normPhrase = normalizeWikiText(phrase);
    if (normalizedQuery.includes(normPhrase)) {
      for (const t of targets) {
        expanded.add(normalizeWikiText(t));
      }
    }
  }

  const words = normalizedQuery.split(/\s+/).filter((w) => w.length >= 2);
  for (const word of words) {
    const targets = WIKI_SYNONYMS[word];
    if (targets) {
      for (const t of targets) {
        expanded.add(normalizeWikiText(t));
      }
    }
  }

  expanded.delete(normalizedQuery);
  return Array.from(expanded);
}

/**
 * Filtra y ordena por relevancia artículos de la Wiki con soporte offline
 * de tildes y sinónimos cotidianos (coincidencia exacta > título/tags > sinónimo).
 */
export function searchWikiArticles(articles: WikiArticle[], rawTerm: string): WikiArticle[] {
  const normalizedQuery = normalizeWikiText(rawTerm);
  if (!normalizedQuery) {
    return articles;
  }

  const synonymTerms = expandSynonymTerms(normalizedQuery);
  const queryWords = normalizedQuery.split(/\s+/).filter((w) => w.length >= 2);

  const scored: { article: WikiArticle; score: number }[] = [];

  for (const article of articles) {
    const titleNorm = normalizeWikiText(`${article.title} ${article.shortTitle}`);
    const metaNorm = normalizeWikiText(`${article.summary} ${article.category} ${article.tags.join(' ')}`);
    const bodyNorm = normalizeWikiText(article.markdown);
    const fullHaystack = `${titleNorm} ${metaNorm} ${bodyNorm}`;

    let score = 0;

    // Coincidencia exacta de la consulta original
    if (titleNorm.includes(normalizedQuery)) {
      score += 100;
    } else if (metaNorm.includes(normalizedQuery)) {
      score += 60;
    } else if (bodyNorm.includes(normalizedQuery)) {
      score += 35;
    }

    // Coincidencia por sinónimos (menor peso que la coincidencia exacta)
    for (const syn of synonymTerms) {
      if (titleNorm.includes(syn)) {
        score += 20;
      } else if (metaNorm.includes(syn)) {
        score += 10;
      } else if (bodyNorm.includes(syn)) {
        score += 5;
      }
    }

    // Todas las palabras presentes (aunque separadas)
    if (score === 0 && queryWords.length > 1) {
      const allMatch = queryWords.every((word) => {
        const candidates = [word, ...(WIKI_SYNONYMS[word] ?? []).map(normalizeWikiText)];
        return candidates.some((c) => fullHaystack.includes(c));
      });
      if (allMatch) {
        score = 8;
      }
    }

    if (score > 0) {
      scored.push({ article, score });
    }
  }

  return scored.sort((a, b) => b.score - a.score).map((entry) => entry.article);
}
