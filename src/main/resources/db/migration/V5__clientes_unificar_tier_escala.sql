-- V5: Unificar umbrales de fidelizacion CRM (Recurrente >= S/ 500, VIP >= S/ 2000) entre Backend y Frontend
UPDATE clientes
   SET tier = CASE
       WHEN COALESCE(total_purchases, 0) >= 2000 THEN 'gold'
       WHEN COALESCE(total_purchases, 0) >= 500  THEN 'silver'
       ELSE 'nuevo'
   END;
