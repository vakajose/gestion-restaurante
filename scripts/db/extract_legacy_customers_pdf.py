#!/usr/bin/env python3
"""Deterministic PDF customer extractor and depuration pipeline (stdlib only).

Designed for legacy Crystal/ERP tabular PDF reports split horizontally across
paired odd/even pages (e.g., Akropolis Urban Fit exports).

Usage:
    python3 scripts/db/extract_legacy_customers_pdf.py \
        --input-dir tmp/akropolis_clientes \
        --output-dir scripts/db/imports/akropolis \
        --tenant-slug akropolis-urban-fit
"""

from __future__ import annotations

import argparse
import csv
import glob
import os
import re
import zlib
from collections import defaultdict
from dataclasses import dataclass, field
from datetime import date, datetime
from pathlib import Path
from typing import Dict, List, Optional, Tuple


SPANISH_LOWER_CONNECTORS = {"de", "del", "la", "las", "los", "y", "e", "da", "do", "das", "dos"}
MIN_VALID_DATE = date(1920, 1, 1)
FISCAL_DOCUMENT_CODES = {"0", "99001", "99002", "99003"}
FISCAL_NAME_PATTERNS = (
    r"\bCONSULADOS\s+O\s+EMBAJADAS\b",
    r"\bCONTROL\s+TRIBUTARIO\b",
    r"\bVENTAS\s+MENORES\b",
    r"^\s*VARIOS\s*$",
)
ERROR_NAME_RE = re.compile(r"\b(ANULAD\w*|ER+O+R+)\b", re.IGNORECASE)
BOLIVIAN_MOBILE_RE = re.compile(r"^[67]\d{7}$")
TRAILING_PHONE_RE = re.compile(r"\s+([67]\d{7})\s*$")


@dataclass
class AnomalyEvent:
    category: str
    source_file: str
    codigo_cliente: str
    nit: str
    documento: str
    razon_social: str
    contacto: str
    telefonos: str
    fecha_alta: str
    action_taken: str
    detail: str


@dataclass
class CleanCustomer:
    document_type: str
    document_number: str
    full_name: str
    phone: Optional[str]
    email: Optional[str]
    address: Optional[str]
    birth_date: Optional[str]  # YYYY-MM-DD
    status: str  # ACTIVE | INACTIVE
    created_at_lapaz: Optional[str]  # YYYY-MM-DD HH:MM:SS
    source_file: str
    notes_audit: List[str] = field(default_factory=list)


def parse_tounicode(cmap_bytes: bytes) -> Dict[int, str]:
    text = cmap_bytes.decode("latin1", errors="replace")
    mapping: Dict[int, str] = {}
    for block in re.findall(r"beginbfchar(.*?)endbfchar", text, re.S):
        for src, dst in re.findall(r"<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>", block):
            mapping[int(src, 16)] = bytes.fromhex(dst).decode("utf-16-be", errors="replace")
    for block in re.findall(r"beginbfrange(.*?)endbfrange", text, re.S):
        for line in block.strip().splitlines():
            m = re.match(r"\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>", line)
            if m:
                start, end, dst_start = int(m.group(1), 16), int(m.group(2), 16), int(m.group(3), 16)
                for code in range(start, end + 1):
                    mapping[code] = chr(dst_start + (code - start))
                continue
            m2 = re.match(r"\s*<([0-9A-Fa-f]+)>\s*<([0-9A-Fa-f]+)>\s*\[(.*)\]", line)
            if m2:
                start = int(m2.group(1), 16)
                for idx, hex_val in enumerate(re.findall(r"<([0-9A-Fa-f]+)>", m2.group(3))):
                    mapping[start + idx] = bytes.fromhex(hex_val).decode("utf-16-be", errors="replace")
    return mapping


def _extract_pdf_rows_from_file(pdf_path: Path) -> List[Dict[str, str]]:
    data = pdf_path.read_bytes()
    objs = {
        int(m.group(1)): m.group(2)
        for m in re.finditer(rb"(\d+)\s+0\s+obj\b(.*?)\bendobj", data, re.S)
    }

    font_cmaps: Dict[int, Dict[int, str]] = {}
    for num, body in objs.items():
        m_tu = re.search(rb"/ToUnicode\s+(\d+)\s+0\s+R", body)
        if not m_tu:
            continue
        tu_body = objs.get(int(m_tu.group(1)), b"")
        ms = re.search(rb"stream\r?\n(.*?)\r?\nendstream", tu_body, re.S)
        if not ms:
            continue
        raw = zlib.decompress(ms.group(1)) if b"/FlateDecode" in tu_body else ms.group(1)
        font_cmaps[num] = parse_tounicode(raw)

    kids: List[int] = []
    for _, body in objs.items():
        if re.search(rb"/Type\s*/Pages\b", body):
            mk = re.search(rb"/Kids\s*\[(.*?)\]", body, re.S)
            if mk:
                kids = [int(x) for x in re.findall(rb"(\d+)\s+0\s+R", mk.group(1))]
                break

    if not kids or len(kids) % 2 != 0:
        raise ValueError(f"{pdf_path.name}: expected even number of paired pages, got {len(kids)}")

    pages: List[List[Tuple[float, float, str]]] = []
    for pnum in kids:
        body = objs[pnum]
        m_res = re.search(rb"/Resources\s+(\d+)\s+0\s+R", body)
        res_body = objs[int(m_res.group(1))] if m_res else body
        fmap = {
            fname.decode(): font_cmaps[int(fobj)]
            for fname, fobj in re.findall(rb"/(F\d+)\s+(\d+)\s+0\s+R", res_body)
            if int(fobj) in font_cmaps
        }

        mc_arr = re.search(rb"/Contents\s*\[(.*?)\]", body, re.S)
        if mc_arr:
            cnums = [int(x) for x in re.findall(rb"(\d+)\s+0\s+R", mc_arr.group(1))]
        else:
            mc = re.search(rb"/Contents\s+(\d+)\s+0\s+R", body)
            cnums = [int(mc.group(1))] if mc else []

        stream_parts: List[bytes] = []
        for cn in cnums:
            cbody = objs[cn]
            ms = re.search(rb"stream\r?\n(.*?)\r?\nendstream", cbody, re.S)
            if ms:
                raw = zlib.decompress(ms.group(1)) if b"/FlateDecode" in cbody else ms.group(1)
                stream_parts.append(raw)
        stream = b"\n".join(stream_parts)

        items: List[Tuple[float, float, str]] = []
        cur_font: Optional[str] = None
        for bt in re.findall(rb"BT(.*?)ET", stream, re.S):
            mf = re.search(rb"/(F\d+)\s+[\d.]+\s+Tf", bt)
            if mf:
                cur_font = mf.group(1).decode()
            mtm = re.search(
                rb"([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+([-\d.]+)\s+Tm",
                bt,
            )
            x, y = (float(mtm.group(5)), float(mtm.group(6))) if mtm else (0.0, 0.0)
            cmap = fmap.get(cur_font or "", {})
            chars: List[str] = []
            for hex_bytes in re.findall(rb"<([0-9A-Fa-f]+)>", bt):
                hs = hex_bytes.decode()
                for idx in range(0, len(hs), 4):
                    code = int(hs[idx : idx + 4], 16)
                    if code not in cmap:
                        raise ValueError(
                            f"{pdf_path.name}: unmapped glyph 0x{code:04x} for font {cur_font}"
                        )
                    chars.append(cmap[code])
            txt = "".join(chars).strip()
            if txt:
                items.append((round(y, 1), round(x, 1), txt))
        pages.append(items)

    def map_row(cols: List[Tuple[float, str]], hx: List[float], hn: List[str]) -> Dict[str, str]:
        rec = {name: "" for name in hn}
        for x, txt in sorted(cols):
            idx = 0
            for j, hx_val in enumerate(hx):
                if hx_val <= x + 3.0:
                    idx = j
            key = hn[idx]
            rec[key] = f"{rec[key]} {txt}".strip() if rec[key] else txt
        return rec

    rows: List[Dict[str, str]] = []
    for i in range(0, len(pages), 2):
        left_by_y: Dict[float, List[Tuple[float, str]]] = defaultdict(list)
        right_by_y: Dict[float, List[Tuple[float, str]]] = defaultdict(list)
        for y, x, t in pages[i]:
            left_by_y[y].append((x, t))
        for y, x, t in pages[i + 1]:
            right_by_y[y].append((x, t))

        header_y_l = next(y for y, cols in left_by_y.items() if any("Código Cliente" in t for _, t in cols))
        header_y_r = next(y for y, cols in right_by_y.items() if any("FechaAlta" in t for _, t in cols))

        headers_l = sorted(left_by_y[header_y_l])
        headers_r = sorted(right_by_y[header_y_r])
        hx_l, hn_l = [x for x, _ in headers_l], [n for _, n in headers_l]
        hx_r, hn_r = [x for x, _ in headers_r], [n for _, n in headers_r]

        data_ys_l = sorted(y for y in left_by_y if header_y_l < y < 980)
        data_ys_r = sorted(y for y in right_by_y if header_y_r < y < 980)
        if data_ys_l != data_ys_r:
            raise ValueError(
                f"{pdf_path.name} pair p{i+1}-p{i+2}: row Y mismatch ({len(data_ys_l)} vs {len(data_ys_r)})"
            )

        for yl, yr in zip(data_ys_l, data_ys_r):
            rec = map_row(left_by_y[yl], hx_l, hn_l)
            rec.update(map_row(right_by_y[yr], hx_r, hn_r))
            rec["_file"] = pdf_path.name
            rows.append(rec)

    return rows


def normalize_full_name(raw_name: str) -> str:
    cleaned = re.sub(r"\s+", " ", (raw_name or "").strip())
    # Remove trailing 8-digit Bolivian phone accidentally pasted into name
    cleaned = TRAILING_PHONE_RE.sub("", cleaned).strip()
    if not cleaned:
        return ""
    tokens = cleaned.split(" ")
    out: List[str] = []
    for idx, tok in enumerate(tokens):
        lower = tok.lower()
        if 0 < idx < len(tokens) - 1 and lower in SPANISH_LOWER_CONNECTORS:
            out.append(lower)
        else:
            out.append(lower[:1].upper() + lower[1:])
    return " ".join(out)


def _strip_doc_prefix(raw_doc: str) -> str:
    val = (raw_doc or "").strip()
    return re.sub(r"^(?:CID|CI|NIT|PAS)\s*", "", val, flags=re.IGNORECASE).strip()


def resolve_document_number(raw_nit: str, raw_doc: str) -> Tuple[str, Optional[str]]:
    nit_clean = re.sub(r"\s+", "", (raw_nit or "").strip())
    doc_clean = re.sub(r"\s+", "", _strip_doc_prefix(raw_doc))

    if nit_clean == ".":
        nit_clean = ""
    if doc_clean == ".":
        doc_clean = ""

    if nit_clean and doc_clean and nit_clean.upper() != doc_clean.upper():
        return (
            nit_clean,
            f"Discrepancia NIT vs Documento: se priorizo NIT '{nit_clean}' sobre Documento '{doc_clean}'.",
        )
    if nit_clean:
        return nit_clean, None
    return doc_clean, None


def classify_exclusion(raw_nit: str, raw_doc: str, raw_name: str) -> Optional[str]:
    name = re.sub(r"\s+", " ", (raw_name or "").strip())
    nit = (raw_nit or "").strip()
    doc_stripped = _strip_doc_prefix(raw_doc)

    if not name or name == ".":
        return "Nombre vacio o nulo"
    if nit in FISCAL_DOCUMENT_CODES or doc_stripped in FISCAL_DOCUMENT_CODES:
        return f"Registro fiscal/generico SIN (NIT={nit or '-'}, Documento={raw_doc or '-'})"
    if nit and re.fullmatch(r"0+", nit):
        return f"Documento invalido de solo ceros (NIT={nit})"
    upper = name.upper()
    for pat in FISCAL_NAME_PATTERNS:
        if re.search(pat, upper):
            return f"Cuenta fiscal o generica ({name})"
    if ERROR_NAME_RE.search(name):
        return f"Registro marcado como anulado/error ({name})"
    if not nit and not doc_stripped:
        return "Sin numero de documento ni NIT"
    return None


def resolve_phone(
    raw_phone: str,
    raw_contact: str,
    doc_number: str,
    raw_name: str = "",
) -> Tuple[Optional[str], bool, Optional[str]]:
    candidate = re.sub(r"[^\d]", "", (raw_phone or "").strip())
    doc_digits = re.sub(r"[^\d]", "", (doc_number or "").strip())

    if candidate:
        if doc_digits and candidate == doc_digits:
            return None, False, f"Telefono descartado por ser identico al CI ({raw_phone.strip()})"
        if BOLIVIAN_MOBILE_RE.match(candidate):
            return candidate, False, None
        return None, False, f"Telefono descartado por formato/longitud invalida ({raw_phone.strip()})"

    # Fallback rescue from Contacto, then from Razón Social trailing phone
    for label, source_text in (("Contacto", raw_contact), ("Razon Social", raw_name)):
        m = TRAILING_PHONE_RE.search((source_text or "").strip())
        if m:
            rescued = m.group(1)
            if not (doc_digits and rescued == doc_digits):
                return rescued, True, None

    return None, False, None


def _parse_dmy(date_str: str) -> Optional[date]:
    s = (date_str or "").strip()
    if not s or s == ".":
        return None
    m = re.match(r"^(\d{2})/(\d{2})/(\d{4})", s)
    if not m:
        return None
    d, mo, yr = int(m.group(1)), int(m.group(2)), int(m.group(3))
    try:
        parsed = date(yr, mo, d)
    except ValueError:
        return None
    if parsed < MIN_VALID_DATE:
        return None
    return parsed


def parse_birth_date(raw_value: str) -> Optional[str]:
    parsed = _parse_dmy(raw_value)
    return parsed.isoformat() if parsed else None


def parse_created_at(raw_value: str) -> Optional[str]:
    s = (raw_value or "").strip()
    if not s or s == ".":
        return None
    if _parse_dmy(s) is None:
        return None
    for fmt in ("%d/%m/%Y %H:%M:%S", "%d/%m/%Y"):
        try:
            dt = datetime.strptime(s, fmt)
            return dt.strftime("%Y-%m-%d %H:%M:%S")
        except ValueError:
            continue
    return None


def _pick_best_name(names: List[str]) -> str:
    return max(names, key=lambda n: (len(n.split()), len(n)))


def merge_duplicates(records: List[CleanCustomer]) -> Tuple[List[CleanCustomer], List[AnomalyEvent]]:
    grouped: Dict[str, List[CleanCustomer]] = defaultdict(list)
    for rec in records:
        grouped[rec.document_number.strip().upper()].append(rec)

    merged: List[CleanCustomer] = []
    events: List[AnomalyEvent] = []

    for doc_key, group in grouped.items():
        if len(group) == 1:
            merged.append(group[0])
            continue

        best_name = _pick_best_name([g.full_name for g in group])
        best_phone = next((g.phone for g in group if g.phone), None)
        best_email = next((g.email for g in group if g.email), None)
        best_address = next((g.address for g in group if g.address), None)
        best_birth = next((g.birth_date for g in group if g.birth_date), None)
        valid_created = sorted(g.created_at_lapaz for g in group if g.created_at_lapaz)
        oldest_created = valid_created[0] if valid_created else None
        status = "ACTIVE" if any(g.status == "ACTIVE" for g in group) else "INACTIVE"
        files = sorted({g.source_file for g in group})
        audit_notes: List[str] = []
        for g in group:
            audit_notes.extend(g.notes_audit)
        audit_notes.append(
            f"Fusionado de {len(group)} registros con mismo CI ({', '.join(g.full_name for g in group)})"
        )

        merged.append(
            CleanCustomer(
                document_type=group[0].document_type,
                document_number=group[0].document_number,
                full_name=best_name,
                phone=best_phone,
                email=best_email,
                address=best_address,
                birth_date=best_birth,
                status=status,
                created_at_lapaz=oldest_created,
                source_file=", ".join(files),
                notes_audit=audit_notes,
            )
        )
        events.append(
            AnomalyEvent(
                category="DUPLICATE_MERGED",
                source_file=", ".join(files),
                codigo_cliente="-",
                nit=group[0].document_number,
                documento=group[0].document_number,
                razon_social=" | ".join(g.full_name for g in group),
                contacto="-",
                telefonos=" | ".join(g.phone or "" for g in group),
                fecha_alta=" | ".join(g.created_at_lapaz or "" for g in group),
                action_taken="MERGED",
                detail=(
                    f"Fusionados {len(group)} registros con CI '{doc_key}' -> "
                    f"nombre='{best_name}', telefono='{best_phone or ''}', fecha_alta='{oldest_created or ''}'"
                ),
            )
        )

    merged.sort(key=lambda r: (r.full_name.lower(), r.document_number))
    return merged, events


def sql_literal(value: Optional[str]) -> str:
    if value is None or value == "":
        return "NULL"
    escaped = value.replace("'", "''")
    return f"'{escaped}'"


def render_sql_import(records: List[CleanCustomer], tenant_slug: str = "akropolis-urban-fit") -> str:
    slug_escaped = tenant_slug.replace("'", "''")
    value_lines: List[str] = []
    for rec in records:
        birth_sql = f"DATE '{rec.birth_date}'" if rec.birth_date else "NULL"
        created_sql = (
            f"TIMESTAMP '{rec.created_at_lapaz}' AT TIME ZONE 'America/La_Paz'"
            if rec.created_at_lapaz
            else "NULL"
        )
        value_lines.append(
            "        ("
            f"{sql_literal(rec.document_type)}, "
            f"{sql_literal(rec.document_number)}, "
            f"{sql_literal(rec.full_name)}, "
            f"{sql_literal(rec.phone)}, "
            f"{sql_literal(rec.email)}, "
            f"{sql_literal(rec.address)}, "
            f"{birth_sql}, "
            f"{sql_literal(rec.status)}, "
            f"{created_sql}"
            ")"
        )
    values_block = ",\n".join(value_lines)

    return f"""-- ============================================================================
-- Importacion masiva e idempotente de clientes/socios (PostgreSQL 16+)
-- Origen: Respaldo PDF clientes depurado ({len(records)} registros unicos)
-- Compatible con esquema Flyway V58+ (incluye customers.address opcional)
--
-- Ejecucion recomendada con psql:
--   psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f import_akropolis_customers.sql
--
-- Para cargar en otro tenant de pruebas, edite unicamente v_tenant_slug abajo.
-- Re-ejecutar este script es seguro: omite clientes cuyo CI ya exista activo.
-- ============================================================================

BEGIN;

DO $$
DECLARE
    -- >>> PARAMETROS EDITABLES <<<
    v_tenant_slug TEXT := '{slug_escaped}';
    v_generate_qr_credentials BOOLEAN := TRUE;

    v_tenant_id UUID;
    v_home_branch_id UUID;
    v_total_source INTEGER := 0;
    v_inserted INTEGER := 0;
    v_skipped INTEGER := 0;
    v_qr_issued INTEGER := 0;
    v_total_active INTEGER := 0;
BEGIN
    SELECT id INTO v_tenant_id
    FROM tenants
    WHERE slug = v_tenant_slug;

    IF v_tenant_id IS NULL THEN
        RAISE EXCEPTION 'Tenant no encontrado para slug: %', v_tenant_slug;
    END IF;

    SELECT id INTO v_home_branch_id
    FROM branches
    WHERE tenant_id = v_tenant_id
      AND is_active = TRUE
    ORDER BY created_at ASC
    LIMIT 1;

    IF v_home_branch_id IS NULL THEN
        SELECT id INTO v_home_branch_id
        FROM branches
        WHERE tenant_id = v_tenant_id
        ORDER BY created_at ASC
        LIMIT 1;
    END IF;

    DROP TABLE IF EXISTS tmp_akropolis_customers_import;
    CREATE TEMP TABLE tmp_akropolis_customers_import (
        document_type VARCHAR(20) NOT NULL,
        document_number VARCHAR(40) NOT NULL,
        full_name VARCHAR(150) NOT NULL,
        phone VARCHAR(30) NULL,
        email VARCHAR(150) NULL,
        address VARCHAR(255) NULL,
        birth_date DATE NULL,
        status VARCHAR(20) NOT NULL,
        created_at TIMESTAMPTZ NULL
    ) ON COMMIT DROP;

    INSERT INTO tmp_akropolis_customers_import (
        document_type,
        document_number,
        full_name,
        phone,
        email,
        address,
        birth_date,
        status,
        created_at
    ) VALUES
{values_block};

    SELECT COUNT(*) INTO v_total_source FROM tmp_akropolis_customers_import;

    DROP TABLE IF EXISTS tmp_newly_inserted_customers;
    CREATE TEMP TABLE tmp_newly_inserted_customers (
        customer_id UUID PRIMARY KEY
    ) ON COMMIT DROP;

    WITH inserted AS (
        INSERT INTO customers (
            tenant_id,
            home_branch_id,
            document_type,
            document_number,
            full_name,
            phone,
            email,
            address,
            birth_date,
            status,
            created_at,
            updated_at
        )
        SELECT
            v_tenant_id,
            v_home_branch_id,
            s.document_type,
            s.document_number,
            s.full_name,
            s.phone,
            s.email,
            s.address,
            s.birth_date,
            s.status,
            COALESCE(s.created_at, NOW()),
            NOW()
        FROM tmp_akropolis_customers_import s
        WHERE NOT EXISTS (
            SELECT 1
            FROM customers c
            WHERE c.tenant_id = v_tenant_id
              AND c.deleted_at IS NULL
              AND c.document_number IS NOT NULL
              AND UPPER(TRIM(c.document_number)) = UPPER(TRIM(s.document_number))
        )
        RETURNING id
    )
    INSERT INTO tmp_newly_inserted_customers (customer_id)
    SELECT id FROM inserted;

    GET DIAGNOSTICS v_inserted = ROW_COUNT;
    v_skipped := v_total_source - v_inserted;

    IF v_generate_qr_credentials THEN
        INSERT INTO access_credentials (
            tenant_id,
            customer_id,
            credential_type,
            credential_value,
            label,
            is_active,
            issued_at
        )
        SELECT
            v_tenant_id,
            n.customer_id,
            'QR_DIGITAL',
            'GYM-QR-' || UPPER(REPLACE(gen_random_uuid()::TEXT, '-', '')),
            'QR Principal',
            TRUE,
            NOW()
        FROM tmp_newly_inserted_customers n
        WHERE NOT EXISTS (
            SELECT 1
            FROM access_credentials ac
            WHERE ac.tenant_id = v_tenant_id
              AND ac.customer_id = n.customer_id
              AND ac.credential_type = 'QR_DIGITAL'
              AND ac.is_active = TRUE
        );

        GET DIAGNOSTICS v_qr_issued = ROW_COUNT;
    END IF;

    SELECT COUNT(*) INTO v_total_active
    FROM customers
    WHERE tenant_id = v_tenant_id
      AND deleted_at IS NULL;

    RAISE NOTICE 'Importacion completada | tenant_slug=% | tenant_id=% | home_branch_id=% | total_archivo=% | insertados=% | omitidos_existentes=% | qr_emitidos=% | total_activos_tenant=%',
        v_tenant_slug, v_tenant_id, v_home_branch_id, v_total_source, v_inserted, v_skipped, v_qr_issued, v_total_active;
END $$;

COMMIT;
"""


def run_pipeline(input_dir: Path, output_dir: Path, tenant_slug: str) -> Dict[str, int]:
    pdf_files = sorted(glob.glob(str(input_dir / "*.pdf")))
    if not pdf_files:
        raise FileNotFoundError(f"No PDF files found in {input_dir}")

    raw_rows: List[Dict[str, str]] = []
    per_file_raw: Dict[str, int] = {}
    for p in pdf_files:
        file_rows = _extract_pdf_rows_from_file(Path(p))
        per_file_raw[os.path.basename(p)] = len(file_rows)
        raw_rows.extend(file_rows)

    anomalies: List[AnomalyEvent] = []
    candidates: List[CleanCustomer] = []

    for row in raw_rows:
        src_file = row["_file"]
        cod = row.get("Código Cliente", "").strip()
        nit = row.get("NIT", "").strip()
        doc_raw = row.get("Documento", "").strip()
        name_raw = row.get("Razón Social", "").strip()
        contact_raw = row.get("Contacto", "").strip()
        phone_raw = row.get("Teléfonos", "").strip()
        email_raw = row.get("E Mail", "").strip()
        addr_raw = row.get("Dirección", "").strip()
        birth_raw = row.get("FechaNacimiento", "").strip()
        alta_raw = row.get("FechaAlta", "").strip()
        estado_raw = row.get("Estado Cliente", "ACTIVO").strip().upper()

        excl_reason = classify_exclusion(nit, doc_raw, name_raw)
        if excl_reason:
            anomalies.append(
                AnomalyEvent(
                    category="EXCLUDED",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="EXCLUDED",
                    detail=excl_reason,
                )
            )
            continue

        doc_num, doc_note = resolve_document_number(nit, doc_raw)
        full_name = normalize_full_name(name_raw)
        phone, rescued, discarded_reason = resolve_phone(phone_raw, contact_raw, doc_num, name_raw)
        birth_date = parse_birth_date(birth_raw)
        created_at_lapaz = parse_created_at(alta_raw)
        status = "ACTIVE" if estado_raw in ("ACTIVO", "ACTIVE", "") else "INACTIVE"
        notes: List[str] = []

        if doc_note:
            notes.append(doc_note)
            anomalies.append(
                AnomalyEvent(
                    category="DOC_MISMATCH",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="KEPT_NIT",
                    detail=doc_note,
                )
            )

        if doc_num.startswith("0") and len(doc_num) > 1:
            note = f"Cedula extranjera / cero inicial preservado: '{doc_num}'"
            notes.append(note)
            anomalies.append(
                AnomalyEvent(
                    category="LEADING_ZERO_PRESERVED",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="PRESERVED",
                    detail=note,
                )
            )

        if len(doc_num) < 5:
            note = f"CI corto ({len(doc_num)} digitos): '{doc_num}' — revisar manualmente"
            notes.append(note)
            anomalies.append(
                AnomalyEvent(
                    category="SHORT_DOC",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="KEPT_FLAGGED",
                    detail=note,
                )
            )

        if len(full_name.split()) == 1:
            note = f"Nombre de una sola palabra: '{full_name}'"
            notes.append(note)
            anomalies.append(
                AnomalyEvent(
                    category="SINGLE_WORD_NAME",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="KEPT_FLAGGED",
                    detail=note,
                )
            )

        if rescued and phone:
            src_col = "Razon Social" if TRAILING_PHONE_RE.search(name_raw) else "Contacto"
            note = f"Telefono '{phone}' rescatado desde {src_col}"
            notes.append(note)
            anomalies.append(
                AnomalyEvent(
                    category="PHONE_RESCUED",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone,
                    fecha_alta=alta_raw,
                    action_taken="RESCUED",
                    detail=note,
                )
            )

        if discarded_reason:
            notes.append(discarded_reason)
            anomalies.append(
                AnomalyEvent(
                    category="PHONE_DISCARDED",
                    source_file=src_file,
                    codigo_cliente=cod,
                    nit=nit,
                    documento=doc_raw,
                    razon_social=name_raw,
                    contacto=contact_raw,
                    telefonos=phone_raw,
                    fecha_alta=alta_raw,
                    action_taken="SET_NULL",
                    detail=discarded_reason,
                )
            )

        email = email_raw if email_raw and email_raw != "." else None
        address = addr_raw if addr_raw and addr_raw != "." else None

        candidates.append(
            CleanCustomer(
                document_type="CI",
                document_number=doc_num,
                full_name=full_name,
                phone=phone,
                email=email,
                address=address,
                birth_date=birth_date,
                status=status,
                created_at_lapaz=created_at_lapaz,
                source_file=src_file,
                notes_audit=notes,
            )
        )

    clean_records, merge_events = merge_duplicates(candidates)
    anomalies.extend(merge_events)

    # Detect potential homonyms (same normalized name, different CI)
    by_name: Dict[str, List[CleanCustomer]] = defaultdict(list)
    for rec in clean_records:
        by_name[rec.full_name.lower()].append(rec)
    homonym_groups = [grp for grp in by_name.values() if len(grp) > 1]
    for grp in sorted(homonym_groups, key=lambda g: g[0].full_name.lower()):
        detail = (
            f"Posible homonimo / error de tipeo de CI: "
            + ", ".join(f"{r.document_number} ({r.source_file}, tel={r.phone or '-'})" for r in grp)
        )
        anomalies.append(
            AnomalyEvent(
                category="POSSIBLE_HOMONYM",
                source_file=", ".join(sorted({r.source_file for r in grp})),
                codigo_cliente="-",
                nit=" | ".join(r.document_number for r in grp),
                documento=" | ".join(r.document_number for r in grp),
                razon_social=grp[0].full_name,
                contacto="-",
                telefonos=" | ".join(r.phone or "" for r in grp),
                fecha_alta=" | ".join(r.created_at_lapaz or "" for r in grp),
                action_taken="KEPT_FOR_REVIEW",
                detail=detail,
            )
        )

    output_dir.mkdir(parents=True, exist_ok=True)

    # 1. SQL import script
    sql_path = output_dir / "import_akropolis_customers.sql"
    sql_path.write_text(render_sql_import(clean_records, tenant_slug=tenant_slug), encoding="utf-8")

    # 2. Clean CSV (UTF-8 with BOM for Excel/LibreOffice)
    clean_csv_path = output_dir / "akropolis_clientes_limpios.csv"
    with clean_csv_path.open("w", encoding="utf-8-sig", newline="") as f:
        writer = csv.writer(f)
        writer.writerow([
            "document_type",
            "document_number",
            "full_name",
            "phone",
            "email",
            "address",
            "birth_date",
            "status",
            "created_at_lapaz",
            "source_file",
            "notes_audit",
        ])
        for rec in clean_records:
            writer.writerow([
                rec.document_type,
                rec.document_number,
                rec.full_name,
                rec.phone or "",
                rec.email or "",
                rec.address or "",
                rec.birth_date or "",
                rec.status,
                rec.created_at_lapaz or "",
                rec.source_file,
                " | ".join(rec.notes_audit),
            ])

    # 3. Excluded & anomalies CSV (UTF-8 with BOM)
    anomalies_csv_path = output_dir / "akropolis_excluidos_anomalias.csv"
    with anomalies_csv_path.open("w", encoding="utf-8-sig", newline="") as f:
        writer = csv.writer(f)
        writer.writerow([
            "category",
            "source_file",
            "codigo_cliente",
            "nit",
            "documento",
            "razon_social",
            "contacto",
            "telefonos",
            "fecha_alta",
            "action_taken",
            "detail",
        ])
        for ev in anomalies:
            writer.writerow([
                ev.category,
                ev.source_file,
                ev.codigo_cliente,
                ev.nit,
                ev.documento,
                ev.razon_social,
                ev.contacto,
                ev.telefonos,
                ev.fecha_alta,
                ev.action_taken,
                ev.detail,
            ])

    # 4. Markdown report
    def by_cat(cat: str) -> List[AnomalyEvent]:
        return [a for a in anomalies if a.category == cat]

    excluded = by_cat("EXCLUDED")
    merged_ev = by_cat("DUPLICATE_MERGED")
    homonyms = by_cat("POSSIBLE_HOMONYM")
    rescued_ev = by_cat("PHONE_RESCUED")
    discarded_ev = by_cat("PHONE_DISCARDED")
    mismatches = by_cat("DOC_MISMATCH")
    leading_zeros = by_cat("LEADING_ZERO_PRESERVED")
    short_docs = by_cat("SHORT_DOC")
    single_names = by_cat("SINGLE_WORD_NAME")
    with_phone = sum(1 for r in clean_records if r.phone)
    with_created = sum(1 for r in clean_records if r.created_at_lapaz)

    report_lines = [
        "# Reporte de Extracción y Depuración — Clientes Akropolis Urban Fit",
        "",
        f"- **Fecha de generación:** {datetime.now().strftime('%Y-%m-%d %H:%M')}",
        f"- **Tenant slug por defecto:** `{tenant_slug}`",
        "- **Método de extracción:** Determinístico puro (`ToUnicode` CMap + coordenadas `(x, y)` PDF, sin OCR de LLM).",
        "- **Archivos generados:** `import_akropolis_customers.sql`, `akropolis_clientes_limpios.csv`, `akropolis_excluidos_anomalias.csv`, `akropolis_reporte_depuracion.md`.",
        "",
        "## 1. Resumen Cuantitativo",
        "",
        "| Métrica | Cantidad |",
        "| :--- | ---: |",
        f"| Registros crudos extraídos ({len(pdf_files)} PDFs) | **{len(raw_rows)}** |",
        f"| Excluidos (fiscales / anulados / error) | **{len(excluded)}** |",
        f"| Fusiones por CI duplicado | **{len(merged_ev)}** |",
        f"| **Clientes limpios únicos finales** | **{len(clean_records)}** |",
        f"| Clientes con teléfono válido | {with_phone} |",
        f"| Teléfonos rescatados (Contacto / Razón Social) | {len(rescued_ev)} |",
        f"| Teléfonos descartados (inválidos / iguales al CI) | {len(discarded_ev)} |",
        f"| Clientes con `FechaAlta` real preservada | {with_created} |",
        f"| Cédulas extranjeras / cero inicial preservado | {len(leading_zeros)} |",
        f"| Discrepancias `NIT` vs `Documento` resueltas | {len(mismatches)} |",
        f"| CIs cortos (< 5 dígitos) para revisar | {len(short_docs)} |",
        f"| Posibles homónimos para revisar | {len(homonyms)} |",
        "",
        "### Conteo crudo por archivo PDF",
        "",
        "| Archivo | Registros crudos |",
        "| :--- | ---: |",
    ]
    for fname, cnt in sorted(per_file_raw.items()):
        report_lines.append(f"| `{fname}` | {cnt} |")

    def append_table(title: str, events: List[AnomalyEvent]) -> None:
        report_lines.extend(["", f"## {title} ({len(events)})", ""])
        if not events:
            report_lines.append("_Sin casos._")
            return
        report_lines.extend([
            "| Archivo | NIT | Documento | Razón Social | Teléfono | Acción | Detalle |",
            "| :--- | :--- | :--- | :--- | :--- | :--- | :--- |",
        ])
        for ev in events:
            report_lines.append(
                f"| `{ev.source_file}` | `{ev.nit}` | `{ev.documento}` | {ev.razon_social} | `{ev.telefonos}` | `{ev.action_taken}` | {ev.detail} |"
            )

    append_table("2. Registros Excluidos", excluded)
    append_table("3. Duplicados Fusionados por CI", merged_ev)
    append_table("4. Posibles Homónimos (Revisión Manual)", homonyms)
    append_table("5. Teléfonos Rescatados", rescued_ev)
    append_table("6. Teléfonos Descartados", discarded_ev)
    append_table("7. Discrepancias NIT vs Documento", mismatches)
    append_table("8. Cédulas con Cero Inicial Preservado", leading_zeros)
    append_table("9. CIs Cortos (< 5 dígitos)", short_docs)
    append_table("10. Nombres de Una Sola Palabra", single_names)

    report_lines.extend([
        "",
        "## 11. Instrucciones de Ejecución (Staging y Producción)",
        "",
        "```bash",
        f'psql "$DATABASE_URL" -v ON_ERROR_STOP=1 -f scripts/db/imports/akropolis/import_akropolis_customers.sql',
        "```",
        "",
        "- Para cargar en otro tenant (ej. pruebas locales), edita `v_tenant_slug` al inicio de `import_akropolis_customers.sql`.",
        "- El script corre dentro de `BEGIN; ... COMMIT;`, valida que el tenant exista, resuelve automáticamente `home_branch_id`, omite clientes ya existentes con el mismo `UPPER(TRIM(document_number))` activo y genera credenciales `QR_DIGITAL` (`GYM-QR-...`) para los recién insertados (`v_generate_qr_credentials := TRUE`).",
        "- Al finalizar, imprime en consola un `RAISE NOTICE` con el resumen exacto de insertados, omitidos y QRs emitidos.",
        "",
    ])

    report_path = output_dir / "akropolis_reporte_depuracion.md"
    report_path.write_text("\n".join(report_lines), encoding="utf-8")

    return {
        "raw": len(raw_rows),
        "excluded": len(excluded),
        "merged": len(merged_ev),
        "clean": len(clean_records),
        "with_phone": with_phone,
        "rescued_phones": len(rescued_ev),
        "discarded_phones": len(discarded_ev),
        "homonyms": len(homonyms),
        "mismatches": len(mismatches),
        "leading_zeros": len(leading_zeros),
        "short_docs": len(short_docs),
        "single_names": len(single_names),
    }


def main() -> None:
    parser = argparse.ArgumentParser(description="Extract and depurate legacy customer PDFs.")
    parser.add_argument("--input-dir", required=True, help="Directory containing PDF exports")
    parser.add_argument("--output-dir", required=True, help="Directory for generated SQL/CSV/report files")
    parser.add_argument("--tenant-slug", default="akropolis-urban-fit", help="Target tenant slug in SQL script")
    args = parser.parse_args()

    stats = run_pipeline(Path(args.input_dir), Path(args.output_dir), args.tenant_slug)
    print("Pipeline completed:", stats)


if __name__ == "__main__":
    main()
