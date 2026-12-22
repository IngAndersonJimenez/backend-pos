-- ============================================================================
-- Tenant / POS V7: Parametrización por defecto de Tarifas del IVA en Colombia
-- Referencia: Estatuto Tributario de Colombia (Arts. 468, 468-1, 468-3, 477,
-- 424 y concordantes) / Gerencie.com.
--
-- Escala oficial del sistema (CalculadorImpuestos): porcentaje en rango 0..100
-- (ej. 19.0000 para 19%, 5.0000 para 5%, 0.0000 para 0%).
-- ============================================================================

-- 1. Corrección defensiva en tenants preexistentes donde una tarifa porcentual
--    haya sido registrada como fracción decimal (ej. 0.1900 en lugar de 19.0000).
UPDATE `impuesto`
SET `porcentaje` = ROUND(`porcentaje` * 100, 4)
WHERE `tipo` = 'PORCENTAJE'
  AND `porcentaje` > 0
  AND `porcentaje` < 1;

-- 2. Tarifas oficiales del IVA en Colombia (inserción idempotente por código).
INSERT IGNORE INTO `impuesto` (`codigo`, `descripcion`, `porcentaje`, `tipo`, `activo`) VALUES
  ('IVA19', 'IVA Tarifa General 19%', 19.0000, 'PORCENTAJE', 1),
  ('IVA5', 'IVA Tarifa Diferencial 5%', 5.0000, 'PORCENTAJE', 1),
  ('IVA0', 'IVA Exento 0%', 0.0000, 'PORCENTAJE', 1),
  ('IVA_EXCLUIDO', 'IVA Excluido (No gravado)', 0.0000, 'PORCENTAJE', 1);
