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

export function renderTemplate(template: string, context: Record<string, unknown>): string {
  if (!template) return '';
  const ast = parseAst(template);
  return evalNodes(ast, [context]);
}
