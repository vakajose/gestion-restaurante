/**
 * Generador ligero de códigos QR ISO/IEC 18004 (Byte Mode, ECC Level M, Versiones 1..10)
 * sin dependencias externas para producir SVG nítidos y escaneables localmente.
 */

interface VersionSpec {
  version: number;
  maxBytes: number;
  dataCodewords: number;
  ecPerBlock: number;
  blocks1: number;
  dataPerBlock1: number;
  blocks2: number;
  dataPerBlock2: number;
  align: number[];
}

export interface QrCodeSvgData {
  version: number;
  size: number;
  totalSize: number;
  viewBox: string;
  pathData: string;
  modules: boolean[][];
}

// Capacidades y bloques ISO/IEC 18004 para Error Correction Level M (00)
const VERSION_SPECS: VersionSpec[] = [
  { version: 1, maxBytes: 14, dataCodewords: 16, ecPerBlock: 10, blocks1: 1, dataPerBlock1: 16, blocks2: 0, dataPerBlock2: 0, align: [] },
  { version: 2, maxBytes: 26, dataCodewords: 28, ecPerBlock: 16, blocks1: 1, dataPerBlock1: 28, blocks2: 0, dataPerBlock2: 0, align: [6, 18] },
  { version: 3, maxBytes: 42, dataCodewords: 44, ecPerBlock: 26, blocks1: 1, dataPerBlock1: 44, blocks2: 0, dataPerBlock2: 0, align: [6, 22] },
  { version: 4, maxBytes: 62, dataCodewords: 64, ecPerBlock: 18, blocks1: 2, dataPerBlock1: 32, blocks2: 0, dataPerBlock2: 0, align: [6, 26] },
  { version: 5, maxBytes: 84, dataCodewords: 86, ecPerBlock: 24, blocks1: 2, dataPerBlock1: 43, blocks2: 0, dataPerBlock2: 0, align: [6, 30] },
  { version: 6, maxBytes: 106, dataCodewords: 108, ecPerBlock: 16, blocks1: 4, dataPerBlock1: 27, blocks2: 0, dataPerBlock2: 0, align: [6, 34] },
  { version: 7, maxBytes: 122, dataCodewords: 124, ecPerBlock: 18, blocks1: 4, dataPerBlock1: 31, blocks2: 0, dataPerBlock2: 0, align: [6, 22, 38] },
  { version: 8, maxBytes: 152, dataCodewords: 154, ecPerBlock: 22, blocks1: 2, dataPerBlock1: 38, blocks2: 2, dataPerBlock2: 39, align: [6, 24, 42] },
  { version: 9, maxBytes: 180, dataCodewords: 182, ecPerBlock: 22, blocks1: 3, dataPerBlock1: 36, blocks2: 2, dataPerBlock2: 37, align: [6, 26, 46] },
  { version: 10, maxBytes: 213, dataCodewords: 216, ecPerBlock: 26, blocks1: 4, dataPerBlock1: 43, blocks2: 1, dataPerBlock2: 44, align: [6, 28, 50] },
];

const QUIET_ZONE = 4;
const ECC_LEVEL_M_BITS = 0b00;

const GF_EXP = new Uint8Array(512);
const GF_LOG = new Uint8Array(256);

(() => {
  let x = 1;
  for (let i = 0; i < 255; i++) {
    GF_EXP[i] = x;
    GF_LOG[x] = i;
    x <<= 1;
    if (x & 0x100) {
      x ^= 0x11d;
    }
  }
  for (let i = 255; i < 512; i++) {
    GF_EXP[i] = GF_EXP[i - 255];
  }
})();

function gfMul(a: number, b: number): number {
  if (a === 0 || b === 0) return 0;
  return GF_EXP[GF_LOG[a] + GF_LOG[b]];
}

function rsGeneratorPoly(ecCount: number): Uint8Array {
  let poly = new Uint8Array([1]);
  for (let i = 0; i < ecCount; i++) {
    const next = new Uint8Array(poly.length + 1);
    const factor = GF_EXP[i];
    for (let j = 0; j < poly.length; j++) {
      next[j] ^= poly[j];
      next[j + 1] ^= gfMul(poly[j], factor);
    }
    poly = next;
  }
  return poly;
}

function computeRsEcc(data: Uint8Array, ecCount: number): Uint8Array {
  const gen = rsGeneratorPoly(ecCount);
  const res = new Uint8Array(data.length + ecCount);
  res.set(data);
  for (let i = 0; i < data.length; i++) {
    const coef = res[i];
    if (coef !== 0) {
      for (let j = 1; j < gen.length; j++) {
        res[i + j] ^= gfMul(gen[j], coef);
      }
    }
  }
  return res.slice(data.length);
}

function pushBits(bits: boolean[], value: number, bitCount: number): void {
  for (let i = bitCount - 1; i >= 0; i--) {
    bits.push(((value >>> i) & 1) === 1);
  }
}

function encodeDataCodewords(bytes: Uint8Array, spec: VersionSpec): Uint8Array {
  const bits: boolean[] = [];
  // Modo Byte (0100)
  pushBits(bits, 0b0100, 4);
  const countBits = spec.version <= 9 ? 8 : 16;
  pushBits(bits, bytes.length, countBits);

  for (const b of bytes) {
    pushBits(bits, b, 8);
  }

  const maxBits = spec.dataCodewords * 8;
  const terminatorLen = Math.min(4, maxBits - bits.length);
  for (let i = 0; i < terminatorLen; i++) {
    bits.push(false);
  }

  while (bits.length % 8 !== 0) {
    bits.push(false);
  }

  const codewords = new Uint8Array(spec.dataCodewords);
  const byteLen = bits.length / 8;
  for (let i = 0; i < byteLen; i++) {
    let val = 0;
    for (let b = 0; b < 8; b++) {
      val = (val << 1) | (bits[i * 8 + b] ? 1 : 0);
    }
    codewords[i] = val;
  }

  const padBytes = [0xec, 0x11];
  for (let i = byteLen, p = 0; i < spec.dataCodewords; i++, p++) {
    codewords[i] = padBytes[p % 2];
  }

  return codewords;
}

function interleaveCodewords(dataCodewords: Uint8Array, spec: VersionSpec): boolean[] {
  const blocks: Uint8Array[] = [];
  const ecBlocks: Uint8Array[] = [];
  let offset = 0;

  for (let i = 0; i < spec.blocks1; i++) {
    const slice = dataCodewords.slice(offset, offset + spec.dataPerBlock1);
    blocks.push(slice);
    ecBlocks.push(computeRsEcc(slice, spec.ecPerBlock));
    offset += spec.dataPerBlock1;
  }
  for (let i = 0; i < spec.blocks2; i++) {
    const slice = dataCodewords.slice(offset, offset + spec.dataPerBlock2);
    blocks.push(slice);
    ecBlocks.push(computeRsEcc(slice, spec.ecPerBlock));
    offset += spec.dataPerBlock2;
  }

  const allBytes: number[] = [];
  const maxDataLen = Math.max(spec.dataPerBlock1, spec.dataPerBlock2);
  for (let i = 0; i < maxDataLen; i++) {
    for (const block of blocks) {
      if (i < block.length) {
        allBytes.push(block[i]);
      }
    }
  }
  for (let i = 0; i < spec.ecPerBlock; i++) {
    for (const ecBlock of ecBlocks) {
      allBytes.push(ecBlock[i]);
    }
  }

  const allBits: boolean[] = [];
  for (const byteVal of allBytes) {
    pushBits(allBits, byteVal, 8);
  }
  return allBits;
}

function computeFormatBits(mask: number): number {
  const data = (ECC_LEVEL_M_BITS << 3) | mask;
  let rem = data << 10;
  for (let i = 14; i >= 10; i--) {
    if (((rem >>> i) & 1) !== 0) {
      rem ^= 0x537 << (i - 10);
    }
  }
  return ((data << 10) | rem) ^ 0x5412;
}

function computeVersionBits(version: number): number {
  let rem = version << 12;
  for (let i = 17; i >= 12; i--) {
    if (((rem >>> i) & 1) !== 0) {
      rem ^= 0x1f25 << (i - 12);
    }
  }
  return (version << 12) | rem;
}

function drawFinderWithSeparator(
  modules: boolean[][],
  isFunction: boolean[][],
  row: number,
  col: number,
  size: number
): void {
  for (let dr = -1; dr <= 7; dr++) {
    for (let dc = -1; dc <= 7; dc++) {
      const r = row + dr;
      const c = col + dc;
      if (r < 0 || r >= size || c < 0 || c >= size) continue;
      const dist = Math.max(Math.abs(dr - 3), Math.abs(dc - 3));
      modules[r][c] = dr >= 0 && dr <= 6 && dc >= 0 && dc <= 6 && dist !== 2;
      isFunction[r][c] = true;
    }
  }
}

function drawAlignmentPattern(
  modules: boolean[][],
  isFunction: boolean[][],
  centerRow: number,
  centerCol: number
): void {
  for (let dr = -2; dr <= 2; dr++) {
    for (let dc = -2; dc <= 2; dc++) {
      const dist = Math.max(Math.abs(dr), Math.abs(dc));
      modules[centerRow + dr][centerCol + dc] = dist !== 1;
      isFunction[centerRow + dr][centerCol + dc] = true;
    }
  }
}

function applyFormatInfo(modules: boolean[][], size: number, mask: number): void {
  const bits = computeFormatBits(mask);

  for (let i = 0; i <= 5; i++) {
    modules[8][i] = ((bits >>> (14 - i)) & 1) === 1;
  }
  modules[8][7] = ((bits >>> 8) & 1) === 1;
  modules[8][8] = ((bits >>> 7) & 1) === 1;
  modules[7][8] = ((bits >>> 6) & 1) === 1;
  for (let i = 0; i <= 5; i++) {
    modules[5 - i][8] = ((bits >>> (5 - i)) & 1) === 1;
  }

  for (let i = 0; i <= 6; i++) {
    modules[size - 1 - i][8] = ((bits >>> (14 - i)) & 1) === 1;
  }
  for (let i = 0; i <= 7; i++) {
    modules[8][size - 8 + i] = ((bits >>> (7 - i)) & 1) === 1;
  }
}

function isMasked(mask: number, r: number, c: number): boolean {
  switch (mask) {
    case 0: return (r + c) % 2 === 0;
    case 1: return r % 2 === 0;
    case 2: return c % 3 === 0;
    case 3: return (r + c) % 3 === 0;
    case 4: return (Math.floor(r / 2) + Math.floor(c / 3)) % 2 === 0;
    case 5: return ((r * c) % 2) + ((r * c) % 3) === 0;
    case 6: return (((r * c) % 2) + ((r * c) % 3)) % 2 === 0;
    case 7: return (((r + c) % 2) + ((r * c) % 3)) % 2 === 0;
    default: return false;
  }
}

function countFinderLikePenalty(line: boolean[]): number {
  let penalty = 0;

  // Evaluar patrón 1:1:3:1:1 con 4 claros antes o después
  const n = line.length;
  for (let i = 0; i <= n - 11; i++) {
    const p1 =
      line[i] && !line[i + 1] && line[i + 2] && line[i + 3] && line[i + 4] && !line[i + 5] && line[i + 6] &&
      !line[i + 7] && !line[i + 8] && !line[i + 9] && !line[i + 10];
    const p2 =
      !line[i] && !line[i + 1] && !line[i + 2] && !line[i + 3] &&
      line[i + 4] && !line[i + 5] && line[i + 6] && line[i + 7] && line[i + 8] && !line[i + 9] && line[i + 10];
    if (p1 || p2) {
      penalty += 40;
    }
  }
  return penalty;
}

function computePenalty(modules: boolean[][], size: number): number {
  let penalty = 0;
  let darkCount = 0;

  // Regla 1 y Regla 3 en filas y columnas
  for (let r = 0; r < size; r++) {
    let runColor = modules[r][0];
    let runLen = 0;
    for (let c = 0; c < size; c++) {
      const cell = modules[r][c];
      if (cell) darkCount++;
      if (cell === runColor) {
        runLen++;
      } else {
        if (runLen >= 5) penalty += 3 + (runLen - 5);
        runColor = cell;
        runLen = 1;
      }
    }
    if (runLen >= 5) penalty += 3 + (runLen - 5);
    penalty += countFinderLikePenalty(modules[r]);
  }

  for (let c = 0; c < size; c++) {
    let runColor = modules[0][c];
    let runLen = 0;
    const colLine: boolean[] = new Array<boolean>(size);
    for (let r = 0; r < size; r++) {
      const cell = modules[r][c];
      colLine[r] = cell;
      if (cell === runColor) {
        runLen++;
      } else {
        if (runLen >= 5) penalty += 3 + (runLen - 5);
        runColor = cell;
        runLen = 1;
      }
    }
    if (runLen >= 5) penalty += 3 + (runLen - 5);
    penalty += countFinderLikePenalty(colLine);
  }

  // Regla 2: bloques 2x2
  for (let r = 0; r < size - 1; r++) {
    for (let c = 0; c < size - 1; c++) {
      const color = modules[r][c];
      if (
        color === modules[r][c + 1] &&
        color === modules[r + 1][c] &&
        color === modules[r + 1][c + 1]
      ) {
        penalty += 3;
      }
    }
  }

  // Regla 4: proporción de módulos oscuros
  const total = size * size;
  const k = Math.floor(Math.abs((darkCount * 20) / total - 10));
  penalty += k * 10;

  return penalty;
}

export function generateQrCode(text: string): QrCodeSvgData {
  const bytes = new TextEncoder().encode(text);
  const spec = VERSION_SPECS.find((s) => bytes.length <= s.maxBytes);
  if (!spec) {
    throw new Error('El enlace excede la capacidad máxima soportada por el generador QR local.');
  }

  const size = 17 + 4 * spec.version;
  const modules: boolean[][] = Array.from({ length: size }, () => new Array<boolean>(size).fill(false));
  const isFunction: boolean[][] = Array.from({ length: size }, () => new Array<boolean>(size).fill(false));

  // Patrones de búsqueda (esquinas)
  drawFinderWithSeparator(modules, isFunction, 0, 0, size);
  drawFinderWithSeparator(modules, isFunction, 0, size - 7, size);
  drawFinderWithSeparator(modules, isFunction, size - 7, 0, size);

  // Patrones de alineamiento
  const align = spec.align;
  if (align.length > 0) {
    const last = align[align.length - 1];
    for (const r of align) {
      for (const c of align) {
        const overlapsFinder =
          (r === 6 && c === 6) ||
          (r === 6 && c === last) ||
          (r === last && c === 6);
        if (!overlapsFinder) {
          drawAlignmentPattern(modules, isFunction, r, c);
        }
      }
    }
  }

  // Patrones de temporización
  for (let i = 8; i <= size - 9; i++) {
    const dark = i % 2 === 0;
    if (!isFunction[6][i]) {
      modules[6][i] = dark;
      isFunction[6][i] = true;
    }
    if (!isFunction[i][6]) {
      modules[i][6] = dark;
      isFunction[i][6] = true;
    }
  }

  // Módulo oscuro fijo
  modules[4 * spec.version + 9][8] = true;
  isFunction[4 * spec.version + 9][8] = true;

  // Reservar áreas de formato
  for (let i = 0; i <= 8; i++) {
    isFunction[8][i] = true;
    isFunction[i][8] = true;
  }
  for (let i = size - 8; i < size; i++) {
    isFunction[8][i] = true;
  }
  for (let i = size - 7; i < size; i++) {
    isFunction[i][8] = true;
  }

  // Información de versión para versiones >= 7
  if (spec.version >= 7) {
    const verBits = computeVersionBits(spec.version);
    for (let i = 0; i < 18; i++) {
      const bit = ((verBits >>> i) & 1) === 1;
      const a = Math.floor(i / 3);
      const b = size - 11 + (i % 3);
      modules[a][b] = bit;
      isFunction[a][b] = true;
      modules[b][a] = bit;
      isFunction[b][a] = true;
    }
  }

  // Codificar datos + ECC y colocar en zig-zag
  const codewords = encodeDataCodewords(bytes, spec);
  const allBits = interleaveCodewords(codewords, spec);

  let bitIdx = 0;
  let upward = true;
  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) {
      right = 5;
    }
    for (let vert = 0; vert < size; vert++) {
      const y = upward ? size - 1 - vert : vert;
      for (let j = 0; j < 2; j++) {
        const x = right - j;
        if (!isFunction[y][x] && bitIdx < allBits.length) {
          modules[y][x] = allBits[bitIdx];
          bitIdx++;
        }
      }
    }
    upward = !upward;
  }

  // Elegir la máscara con menor penalización
  let bestPenalty = Number.POSITIVE_INFINITY;
  let bestMatrix: boolean[][] = modules;

  for (let mask = 0; mask < 8; mask++) {
    const candidate = modules.map((row, r) =>
      row.map((val, c) => (isFunction[r][c] ? val : val !== isMasked(mask, r, c)))
    );
    applyFormatInfo(candidate, size, mask);
    const penalty = computePenalty(candidate, size);
    if (penalty < bestPenalty) {
      bestPenalty = penalty;
      bestMatrix = candidate;
    }
  }

  // Coalescencia horizontal para generar un <path> SVG compacto
  const segments: string[] = [];
  for (let r = 0; r < size; r++) {
    let c = 0;
    while (c < size) {
      if (bestMatrix[r][c]) {
        const start = c;
        while (c < size && bestMatrix[r][c]) {
          c++;
        }
        const run = c - start;
        segments.push(`M${start + QUIET_ZONE} ${r + QUIET_ZONE}h${run}v1h-${run}z`);
      } else {
        c++;
      }
    }
  }

  const totalSize = size + QUIET_ZONE * 2;
  const pathData = segments.join('');
  return {
    version: spec.version,
    size,
    totalSize,
    viewBox: `0 0 ${totalSize} ${totalSize}`,
    pathData,
    modules: bestMatrix,
  };
}

export function buildQrSvgString(text: string): string {
  const qr = generateQrCode(text);
  return [
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${qr.viewBox}" shape-rendering="crispEdges">`,
    `<rect width="100%" height="100%" fill="#ffffff"/>`,
    `<path d="${qr.pathData}" fill="#111827"/>`,
    `</svg>`,
  ].join('');
}
