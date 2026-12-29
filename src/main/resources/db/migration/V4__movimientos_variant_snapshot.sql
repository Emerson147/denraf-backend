-- V4: Persistir snapshot historico de talla y color en movimientos_inventario + backfill desde variantes
ALTER TABLE movimientos_inventario ADD COLUMN IF NOT EXISTS size VARCHAR(100);
ALTER TABLE movimientos_inventario ADD COLUMN IF NOT EXISTS color VARCHAR(100);

UPDATE movimientos_inventario m
   SET size = COALESCE(m.size, v.size),
       color = COALESCE(m.color, v.color)
  FROM variantes v
 WHERE m.variante_id = v.id
   AND (m.size IS NULL OR m.color IS NULL);
