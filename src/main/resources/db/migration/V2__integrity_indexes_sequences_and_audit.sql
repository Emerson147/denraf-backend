-- V2: Integridad de variantes/costos historicos en ventas, @Version consistente, secuencias e indices

-- 1. Persistir variante_id y costo historico unit_cost en cada linea de venta
ALTER TABLE venta_items ADD COLUMN IF NOT EXISTS variante_id UUID;
ALTER TABLE venta_items ADD COLUMN IF NOT EXISTS unit_cost NUMERIC(10, 2);

-- 2. Backfill de @Version en productos/variantes y optimistic locking en ventas, clientes y user_stats
UPDATE productos SET version = 0 WHERE version IS NULL;
ALTER TABLE productos ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE productos ALTER COLUMN version SET NOT NULL;

UPDATE variantes SET version = 0 WHERE version IS NULL;
ALTER TABLE variantes ALTER COLUMN version SET DEFAULT 0;
ALTER TABLE variantes ALTER COLUMN version SET NOT NULL;

ALTER TABLE ventas ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE clientes ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
ALTER TABLE user_stats ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

-- 3. Secuencias atomicas para numeracion unica (elimina race conditions de count() + 1)
CREATE SEQUENCE IF NOT EXISTS venta_number_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS movimiento_entrada_seq START WITH 1 INCREMENT BY 1;
CREATE SEQUENCE IF NOT EXISTS movimiento_ajuste_seq START WITH 1 INCREMENT BY 1;

DO $$
DECLARE
    v_max BIGINT;
    e_max BIGINT;
    a_max BIGINT;
BEGIN
    SELECT COALESCE(MAX(NULLIF(regexp_replace(sale_number, '[^0-9]', '', 'g'), '')::BIGINT), 0)
      INTO v_max FROM ventas;
    PERFORM setval('venta_number_seq', GREATEST(v_max, 1), v_max > 0);

    SELECT COALESCE(MAX(NULLIF(regexp_replace(movement_number, '[^0-9]', '', 'g'), '')::BIGINT), 0)
      INTO e_max FROM movimientos_inventario WHERE type = 'entrada';
    PERFORM setval('movimiento_entrada_seq', GREATEST(e_max, 1), e_max > 0);

    SELECT COALESCE(MAX(NULLIF(regexp_replace(movement_number, '[^0-9]', '', 'g'), '')::BIGINT), 0)
      INTO a_max FROM movimientos_inventario WHERE type = 'ajuste';
    PERFORM setval('movimiento_ajuste_seq', GREATEST(a_max, 1), a_max > 0);
END $$;

-- 4. Indices B-tree en llaves foraneas y columnas de consulta frecuente
CREATE INDEX IF NOT EXISTS idx_venta_items_sale_id ON venta_items(sale_id);
CREATE INDEX IF NOT EXISTS idx_venta_items_product_id ON venta_items(product_id);
CREATE INDEX IF NOT EXISTS idx_venta_items_variante_id ON venta_items(variante_id);

CREATE INDEX IF NOT EXISTS idx_variantes_product_id ON variantes(product_id);

CREATE INDEX IF NOT EXISTS idx_ventas_status_created_at ON ventas(status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ventas_vendedor_id ON ventas(vendedor_id);
CREATE INDEX IF NOT EXISTS idx_ventas_customer_id ON ventas(customer_id);
CREATE INDEX IF NOT EXISTS idx_ventas_created_at ON ventas(created_at DESC);

CREATE INDEX IF NOT EXISTS idx_productos_categoria ON productos(categoria);
CREATE INDEX IF NOT EXISTS idx_productos_status ON productos(status);

CREATE INDEX IF NOT EXISTS idx_clientes_phone ON clientes(phone);
CREATE INDEX IF NOT EXISTS idx_clientes_tier ON clientes(tier);

CREATE INDEX IF NOT EXISTS idx_gastos_category_created_at ON gastos(category, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_gastos_created_at ON gastos(created_at DESC);

CREATE INDEX IF NOT EXISTS idx_movimientos_product_created_at ON movimientos_inventario(product_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_movimientos_type_created_at ON movimientos_inventario(type, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_movimientos_created_at ON movimientos_inventario(created_at DESC);

CREATE INDEX IF NOT EXISTS idx_goals_user_status ON goals(user_id, status);
CREATE INDEX IF NOT EXISTS idx_usuarios_activo ON usuarios(activo);
