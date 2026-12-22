import unittest
import sys
from pathlib import Path

SCRIPT_DIR = Path(__file__).resolve().parent
if str(SCRIPT_DIR) not in sys.path:
    sys.path.insert(0, str(SCRIPT_DIR))

from extract_legacy_customers_pdf import (  # noqa: E402
    CleanCustomer,
    classify_exclusion,
    merge_duplicates,
    normalize_full_name,
    parse_birth_date,
    parse_created_at,
    render_sql_import,
    resolve_document_number,
    resolve_phone,
)


class TestLegacyCustomerPdfDepuration(unittest.TestCase):
    def test_normalize_full_name_spanish_title_case_and_cleanup(self):
        self.assertEqual(normalize_full_name("ABIGAIL CORTEZ BORDA"), "Abigail Cortez Borda")
        self.assertEqual(normalize_full_name("KARLA AÑEZ"), "Karla Añez")
        self.assertEqual(normalize_full_name("  MARÍA   DE LA  CRUZ  "), "María de la Cruz")
        self.assertEqual(
            normalize_full_name("SILENY TARQUI VILLEGAS 71312033"),
            "Sileny Tarqui Villegas",
        )
        self.assertEqual(normalize_full_name("DE LOS RIOS ANA"), "De los Rios Ana")
        self.assertEqual(normalize_full_name("CLAUDIA FERNANDEZ Y."), "Claudia Fernandez Y.")

    def test_resolve_document_number_preserves_leading_zeros_and_prefers_nit(self):
        doc, note = resolve_document_number("0066676", "CID0066676")
        self.assertEqual(doc, "0066676")
        self.assertIsNone(note)

        doc, note = resolve_document_number("06022012", "CID06022012")
        self.assertEqual(doc, "06022012")
        self.assertIsNone(note)

        # Prioriza NIT válido cuando Documento discrepa (ej. placeholder 1234567)
        doc, note = resolve_document_number("8984932", "CID1234567")
        self.assertEqual(doc, "8984932")
        self.assertIsNotNone(note)
        self.assertIn("8984932", note)
        self.assertIn("1234567", note)

        # Fallback a Documento sin prefijo CID cuando NIT está vacío
        doc, note = resolve_document_number("", "CID77889900")
        self.assertEqual(doc, "77889900")
        self.assertIsNone(note)

    def test_classify_exclusion_filters_fiscal_and_error_rows_only(self):
        self.assertIsNotNone(classify_exclusion("99001", "CID99001", "Consulados o Embajadas"))
        self.assertIsNotNone(classify_exclusion("99002", "CID99002", "Control Tributario"))
        self.assertIsNotNone(classify_exclusion("99003", "CID99003", "Ventas Menores del dia"))
        self.assertIsNotNone(classify_exclusion("", "CID0", "Varios"))
        self.assertIsNotNone(classify_exclusion("13544096", "CID13544096", "ANULADO. ERROR"))
        self.assertIsNotNone(classify_exclusion("3876249", "CID3876249", "ERROR"))
        self.assertIsNotNone(classify_exclusion("14630531", "CID14630531", "error"))
        self.assertIsNotNone(classify_exclusion("7815092", "CID7815092", "error error"))
        self.assertIsNotNone(classify_exclusion("12533514", "CID12533514", "ERROR ERROR"))
        self.assertIsNotNone(classify_exclusion("00000000000000", "CID14253867", "ERROOOOOR"))

        # Nombres cortos reales no deben excluirse
        self.assertIsNone(classify_exclusion("9800827", "CID9800827", "KEIKO"))
        self.assertIsNone(classify_exclusion("9780609", "CID9780609", "LUIGI"))
        self.assertIsNone(classify_exclusion("0066676", "CID0066676", "Carol Reis"))

    def test_resolve_phone_validates_rescues_and_discards_invalid(self):
        # Celular boliviano válido
        phone, rescued, discarded = resolve_phone("76353395", "ABIGAIL CORTEZ BORDA 76353395", "4686107")
        self.assertEqual(phone, "76353395")
        self.assertFalse(rescued)
        self.assertIsNone(discarded)

        # Rescate desde Contacto cuando Teléfonos está vacío
        phone, rescued, discarded = resolve_phone(
            "",
            "CARLA NOEMIA ZELADA CLAROS 79050596",
            "7794711",
        )
        self.assertEqual(phone, "79050596")
        self.assertTrue(rescued)
        self.assertIsNone(discarded)

        # Teléfono igual al CI -> descartar
        phone, rescued, discarded = resolve_phone("13556851", "CAMILA VEDIA", "13556851")
        self.assertIsNone(phone)
        self.assertFalse(rescued)
        self.assertIsNotNone(discarded)

        # Teléfono de 7 dígitos -> descartar
        phone, rescued, discarded = resolve_phone("6211788", "ALVAREZ DURAN BEIMAR DANIEL 6211788", "14053188")
        self.assertIsNone(phone)
        self.assertFalse(rescued)
        self.assertIsNotNone(discarded)

        # Teléfono embebido en Razón Social se rescata si Teléfonos está vacío
        phone, rescued, discarded = resolve_phone("", "SILENY TARQUI VILLEGAS", "7220585", "SILENY TARQUI VILLEGAS 71312033")
        self.assertEqual(phone, "71312033")
        self.assertTrue(rescued)
        self.assertIsNone(discarded)

    def test_parse_dates_discards_sentinels(self):
        self.assertIsNone(parse_birth_date("01/01/1900"))
        self.assertIsNone(parse_birth_date("02/01/1900"))
        self.assertIsNone(parse_birth_date("03/01/1900"))
        self.assertIsNone(parse_birth_date("."))
        self.assertIsNone(parse_birth_date(""))
        self.assertEqual(parse_birth_date("14/05/1996"), "1996-05-14")

        self.assertIsNone(parse_created_at("01/01/1900"))
        self.assertEqual(parse_created_at("12/01/2026 14:09:45"), "2026-01-12 14:09:45")
        self.assertEqual(parse_created_at("09/10/2026 19:13:01"), "2026-10-09 19:13:01")

    def test_merge_duplicates_picks_richest_name_valid_phone_and_oldest_created_at(self):
        records = [
            CleanCustomer(
                document_type="CI",
                document_number="8074429",
                full_name="Cristian Cristobal Justiniano",
                phone=None,
                email=None,
                address=None,
                birth_date=None,
                status="ACTIVE",
                created_at_lapaz="2026-09-19 18:57:48",
                source_file="clientes1.pdf",
            ),
            CleanCustomer(
                document_type="CI",
                document_number="8074429",
                full_name="Cristian Justiniano",
                phone="79851676",
                email=None,
                address=None,
                birth_date=None,
                status="ACTIVE",
                created_at_lapaz="2026-01-12 18:00:09",
                source_file="clientes1.pdf",
            ),
        ]
        merged, events = merge_duplicates(records)
        self.assertEqual(len(merged), 1)
        self.assertEqual(len(events), 1)
        c = merged[0]
        self.assertEqual(c.full_name, "Cristian Cristobal Justiniano")
        self.assertEqual(c.phone, "79851676")
        self.assertEqual(c.created_at_lapaz, "2026-01-12 18:00:09")

    def test_render_sql_import_escapes_quotes_and_is_idempotent(self):
        records = [
            CleanCustomer(
                document_type="CI",
                document_number="0066676",
                full_name="Liam O'Connor",
                phone="79050596",
                email=None,
                address=None,
                birth_date="1995-03-10",
                status="ACTIVE",
                created_at_lapaz="2026-01-12 14:09:45",
                source_file="clientes1.pdf",
            ),
        ]
        sql = render_sql_import(records, tenant_slug="akropolis-urban-fit")
        self.assertIn("BEGIN;", sql)
        self.assertIn("COMMIT;", sql)
        self.assertIn("v_tenant_slug TEXT := 'akropolis-urban-fit';", sql)
        self.assertIn("v_generate_qr_credentials BOOLEAN := TRUE;", sql)
        self.assertIn("RAISE EXCEPTION", sql)
        self.assertIn("NOT EXISTS", sql)
        self.assertIn("deleted_at IS NULL", sql)
        self.assertIn("'0066676'", sql)
        self.assertIn("'Liam O''Connor'", sql)
        self.assertIn("TIMESTAMP '2026-01-12 14:09:45' AT TIME ZONE 'America/La_Paz'", sql)
        self.assertIn("DATE '1995-03-10'", sql)
        self.assertIn("access_credentials", sql)
        self.assertIn("'GYM-QR-'", sql)
        self.assertEqual(sql.count("("), sql.count(")"))


if __name__ == "__main__":
    unittest.main()
