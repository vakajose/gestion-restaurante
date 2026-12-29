-- BUG-1006: Permitir payment_method = 'MIXED' en cabecera orders (backfill/integración V42 multi-pago)

ALTER TABLE orders
    DROP CONSTRAINT IF EXISTS orders_payment_method_check;

ALTER TABLE orders
    ADD CONSTRAINT orders_payment_method_check
        CHECK (payment_method IN ('CASH', 'CARD', 'QR', 'TRANSFER', 'MIXED'));
