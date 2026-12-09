/**
 * Motor ligero de plantillas HTML estilo Mustache/Handlebars basado en AST.
 * Libre de eval / new Function para compatibilidad estricta con CSP y POS offline.
 */

type AstNode =
  | { type: 'text'; value: string }
  | { type: 'var'; path: string }
  | { type: 'raw'; path: string }
  | { type: 'if'; path: string; consequent: AstNode[]; alternate: AstNode[] }
  | { type: 'unless'; path: string; consequent: AstNode[]; alternate: AstNode[] }
  | { type: 'each'; path: string; body: AstNode[] };

interface BlockFrame {
  kind: 'if' | 'unless' | 'each';
  path: string;
  consequent: AstNode[];
  alternate: AstNode[];
  inElse: boolean;
}

interface EvalMeta {
  index?: number;
  self?: unknown;
}

const TAG_REGEX = /{{{\s*([^{}]+?)\s*}}}|{{\s*([^{}]+?)\s*}}/g;

export function escapeTemplateHtml(raw: unknown): string {
  if (raw === null || raw === undefined) return '';
  return String(raw)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}

function parseAst(template: string): AstNode[] {
  const root: AstNode[] = [];
  const stack: BlockFrame[] = [];

  const pushNode = (node: AstNode) => {
    const top = stack[stack.length - 1];
    if (!top) {
      root.push(node);
      return;
    }
    if (top.inElse) {
      top.alternate.push(node);
    } else {
      top.consequent.push(node);
    }
  };

  let lastIndex = 0;
  TAG_REGEX.lastIndex = 0;
  let match: RegExpExecArray | null;

  while ((match = TAG_REGEX.exec(template)) !== null) {
    if (match.index > lastIndex) {
      pushNode({ type: 'text', value: template.slice(lastIndex, match.index) });
    }
    lastIndex = match.index + match[0].length;

    const rawExpr = match[1];
    if (rawExpr !== undefined) {
      pushNode({ type: 'raw', path: rawExpr.trim() });
      continue;
    }

    const expr = (match[2] ?? '').trim();
    if (!expr) continue;

    if (expr.startsWith('#if ')) {
      stack.push({ kind: 'if', path: expr.slice(4).trim(), consequent: [], alternate: [], inElse: false });
    } else if (expr.startsWith('#unless ')) {
      stack.push({ kind: 'unless', path: expr.slice(8).trim(), consequent: [], alternate: [], inElse: false });
    } else if (expr.startsWith('#each ')) {
      stack.push({ kind: 'each', path: expr.slice(6).trim(), consequent: [], alternate: [], inElse: false });
    } else if (expr === 'else') {
      const top = stack[stack.length - 1];
      if (top && (top.kind === 'if' || top.kind === 'unless')) {
        top.inElse = true;
      }
    } else if (expr === '/if' || expr === '/unless' || expr === '/each') {
      const expected = expr.slice(1) as 'if' | 'unless' | 'each';
      const frame = stack[stack.length - 1];
      if (frame && frame.kind === expected) {
        stack.pop();
        if (frame.kind === 'each') {
          pushNode({ type: 'each', path: frame.path, body: frame.consequent });
        } else {
          pushNode({
            type: frame.kind,
            path: frame.path,
            consequent: frame.consequent,
            alternate: frame.alternate,
          });
        }
      }
    } else {
      pushNode({ type: 'var', path: expr });
    }
  }

  if (lastIndex < template.length) {
    pushNode({ type: 'text', value: template.slice(lastIndex) });
  }

  // Cerrar bloques desbalanceados defensivamente sin lanzar excepción
  while (stack.length > 0) {
    const frame = stack.pop()!;
    if (frame.kind === 'each') {
      pushNode({ type: 'each', path: frame.path, body: frame.consequent });
    } else {
      pushNode({
        type: frame.kind,
        path: frame.path,
        consequent: frame.consequent,
        alternate: frame.alternate,
      });
    }
  }

  return root;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function resolvePath(path: string, scopes: unknown[], meta?: EvalMeta): unknown {
  if (path === 'this' || path === '.') {
    return meta?.self !== undefined ? meta.self : scopes[0];
  }
  if (path === '@index') {
    return meta?.index ?? 0;
  }

  const parts = path.split('.').filter(Boolean);
  if (parts.length === 0) return undefined;

  for (const scope of scopes) {
    if (!isRecord(scope)) continue;
    if (!(parts[0] in scope)) continue;
    let current: unknown = scope[parts[0]];
    for (let i = 1; i < parts.length; i++) {
      if (!isRecord(current) || !(parts[i] in current)) {
        current = undefined;
        break;
      }
      current = current[parts[i]];
    }
    return current;
  }

  return undefined;
}

function isTruthy(value: unknown): boolean {
  if (value === null || value === undefined || value === false || value === '' || value === 0) {
    return false;
  }
  if (Array.isArray(value)) {
    return value.length > 0;
  }
  return true;
}

function evalNodes(nodes: AstNode[], scopes: unknown[], meta?: EvalMeta): string {
  let out = '';
  for (const node of nodes) {
    switch (node.type) {
      case 'text':
        out += node.value;
        break;
      case 'var':
        out += escapeTemplateHtml(resolvePath(node.path, scopes, meta));
        break;
      case 'raw': {
        const val = resolvePath(node.path, scopes, meta);
        out += val === null || val === undefined ? '' : String(val);
        break;
      }
      case 'if': {
        const cond = isTruthy(resolvePath(node.path, scopes, meta));
        out += evalNodes(cond ? node.consequent : node.alternate, scopes, meta);
        break;
      }
      case 'unless': {
        const cond = !isTruthy(resolvePath(node.path, scopes, meta));
        out += evalNodes(cond ? node.consequent : node.alternate, scopes, meta);
        break;
      }
      case 'each': {
        const list = resolvePath(node.path, scopes, meta);
        if (Array.isArray(list)) {
          for (let i = 0; i < list.length; i++) {
            const item = list[i];
            const childScopes = isRecord(item) ? [item, ...scopes] : scopes;
            out += evalNodes(node.body, childScopes, { index: i, self: item });
          }
        }
        break;
      }
    }
  }
  return out;
}

const TPL_COMMENT_PREFIX = '<!--__TPL__';
const TPL_COMMENT_SUFFIX = '__-->';

/**
 * Protege etiquetas de control Handlebars ({{#each}}, {{/each}}, {{#if}}, etc.)
 * ubicadas estructuralmente dentro de <table>/<thead>/<tbody>/<tfoot>/<tr> para que
 * el parser HTML5 de un editor contenteditable (WYSIWYG) no las expulse fuera de la tabla.
 */
export function protectTemplateBlocksInTables(html: string): string {
  if (!html) return '';
  let out = '';
  let tableDepth = 0;
  let cellDepth = 0;
  let cursor = 0;
  const htmlTagRegex = /<\/?([a-zA-Z0-9-]+)(?:\s[^>]*)?>/g;
  let match: RegExpExecArray | null;

  const wrapControlTags = (text: string): string => {
    if (tableDepth <= 0 || cellDepth > 0) return text;
    return text.replace(/{{\s*(?:[#/](?:each|if|unless)|else)\b[^{}]*}}/g, (tag) => {
      return `${TPL_COMMENT_PREFIX}${tag}${TPL_COMMENT_SUFFIX}`;
    });
  };

  while ((match = htmlTagRegex.exec(html)) !== null) {
    if (match.index > cursor) {
      out += wrapControlTags(html.slice(cursor, match.index));
    }
    const fullTag = match[0];
    const tagName = match[1].toLowerCase();
    const isClosing = fullTag.startsWith('</');
    const isSelfClosing = fullTag.endsWith('/>');

    if (tagName === 'table' && !isSelfClosing) {
      tableDepth = isClosing ? Math.max(0, tableDepth - 1) : tableDepth + 1;
    } else if ((tagName === 'td' || tagName === 'th') && !isSelfClosing) {
      cellDepth = isClosing ? Math.max(0, cellDepth - 1) : cellDepth + 1;
    }

    out += fullTag;
    cursor = match.index + fullTag.length;
  }

  if (cursor < html.length) {
    out += wrapControlTags(html.slice(cursor));
  }

  return out;
}

/**
 * Restaura las etiquetas Handlebars protegidas tras leer innerHTML del editor WYSIWYG.
 */
export function restoreTemplateBlocksFromDom(html: string): string {
  if (!html) return '';
  return html.replace(/<!--__TPL__([\s\S]*?)__-->/g, '$1');
}

/**
 * Repara plantillas afectadas históricamente por foster-parenting HTML5 en tablas:
 * cuando {{#each X}}{{/each}} quedó expulsado fuera de <table> y su <tr> quedó huérfano.
 */
export function repairFosterParentedLoops(html: string): string {
  if (!html || !html.includes('{{#each ')) return html;

  let repaired = html;

  const loopMatchers: {
    key: string;
    rowPattern: RegExp;
  }[] = [
    {
      key: 'items',
      rowPattern: /<tr\b[^>]*>(?:(?!<\/tr>)[\s\S])*?(?:{{\s*(?:quantity|name|unitPriceFormatted)\s*}})(?:(?!<\/tr>)[\s\S])*?<\/tr>/i,
    },
    {
      key: 'discounts',
      rowPattern: /<tr\b[^>]*>(?:(?!<\/tr>)[\s\S])*?(?:Desc\.|{{\s*label\s*}}|-{{\s*currency\s*}}|-\s*{{\s*amountFormatted\s*}})(?:(?!<\/tr>)[\s\S])*?{{\s*amountFormatted\s*}}(?:(?!<\/tr>)[\s\S])*?<\/tr>/i,
    },
    {
      key: 'salesByMethod',
      rowPattern: /<tr\b[^>]*>(?:(?!<\/tr>)[\s\S])*?{{\s*label\s*}}(?:(?!<\/tr>)[\s\S])*?{{\s*amountFormatted\s*}}(?:(?!<\/tr>)[\s\S])*?<\/tr>/i,
    },
    {
      key: 'payments',
      rowPattern: /<tr\b[^>]*>(?:(?!<\/tr>)[\s\S])*?{{\s*label\s*}}(?:(?!<\/tr>)[\s\S])*?{{\s*amountFormatted\s*}}(?:(?!<\/tr>)[\s\S])*?<\/tr>/i,
    },
  ];

  for (const { key, rowPattern } of loopMatchers) {
    const emptyLoopRegex = new RegExp(`{{\\s*#each\\s+${key}\\s*}}\\s*{{\\s*/each\\s*}}`);
    const emptyMatch = emptyLoopRegex.exec(repaired);
    if (!emptyMatch) continue;

    // Buscar una fila candidata después del bloque vacío (y asegurarse de que no esté ya dentro de otro #each key)
    const afterEmpty = repaired.slice(emptyMatch.index + emptyMatch[0].length);
    const rowMatch = rowPattern.exec(afterEmpty);
    if (!rowMatch) continue;

    const beforeEmpty = repaired.slice(0, emptyMatch.index);
    const betweenEmptyAndRow = afterEmpty.slice(0, rowMatch.index);
    const afterRow = afterEmpty.slice(rowMatch.index + rowMatch[0].length);

    repaired =
      beforeEmpty +
      betweenEmptyAndRow +
      `{{#each ${key}}}${rowMatch[0]}{{/each}}` +
      afterRow;
  }

  // Caso especial columnas/filas de ANALYTICS_TABLE
  const emptyColsRegex = /{{\s*#each\s+columns\s*}}\s*{{\s*\/each\s*}}/;
  const emptyColsMatch = emptyColsRegex.exec(repaired);
  if (emptyColsMatch) {
    const afterEmpty = repaired.slice(emptyColsMatch.index + emptyColsMatch[0].length);
    const thPattern = /<th\b[^>]*>{{\s*this\s*}}<\/th>/i;
    const thMatch = thPattern.exec(afterEmpty);
    if (thMatch) {
      repaired =
        repaired.slice(0, emptyColsMatch.index) +
        afterEmpty.slice(0, thMatch.index) +
        `{{#each columns}}${thMatch[0]}{{/each}}` +
        afterEmpty.slice(thMatch.index + thMatch[0].length);
    }
  }

  const emptyRowsRegex = /{{\s*#each\s+rows\s*}}\s*{{\s*\/each\s*}}/;
  const emptyRowsMatch = emptyRowsRegex.exec(repaired);
  if (emptyRowsMatch) {
    const afterEmpty = repaired.slice(emptyRowsMatch.index + emptyRowsMatch[0].length);
    const tdRowPattern = /<tr\b[^>]*>(?:(?!<\/tr>)[\s\S])*?<td\b[^>]*>{{\s*this\s*}}<\/td>(?:(?!<\/tr>)[\s\S])*?<\/tr>/i;
    const tdRowMatch = tdRowPattern.exec(afterEmpty);
    if (tdRowMatch) {
      let rowHtml = tdRowMatch[0];
      const emptyThisRegex = /{{\s*#each\s+this\s*}}\s*{{\s*\/each\s*}}/;
      const beforeRow = afterEmpty.slice(0, tdRowMatch.index);
      if (emptyThisRegex.test(beforeRow) || emptyThisRegex.test(repaired.slice(0, emptyRowsMatch.index))) {
        repaired = repaired.replace(emptyThisRegex, '');
        rowHtml = rowHtml.replace(/<td\b[^>]*>{{\s*this\s*}}<\/td>/i, (cell) => `{{#each this}}${cell}{{/each}}`);
      }
      const freshEmptyRowsMatch = emptyRowsRegex.exec(repaired);
      if (freshEmptyRowsMatch) {
        const freshAfterEmpty = repaired.slice(freshEmptyRowsMatch.index + freshEmptyRowsMatch[0].length);
        const freshRowMatch = tdRowPattern.exec(freshAfterEmpty);
        if (freshRowMatch) {
          repaired =
            repaired.slice(0, freshEmptyRowsMatch.index) +
            freshAfterEmpty.slice(0, freshRowMatch.index) +
            `{{#each rows}}${rowHtml}{{/each}}` +
            freshAfterEmpty.slice(freshRowMatch.index + freshRowMatch[0].length);
        }
      }
    }
  }

  return repaired;
}

export function renderTemplate(template: string, context: Record<string, unknown>): string {
  if (!template) return '';
  const ast = parseAst(repairFosterParentedLoops(template));
  return evalNodes(ast, [context]);
}
