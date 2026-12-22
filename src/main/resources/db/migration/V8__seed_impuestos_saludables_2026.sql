-- ============================================================================
-- Tenant / POS V8: Parametrización por defecto de Impuestos Saludables 2026
-- en Colombia: IBUA (Bebidas Ultraprocesadas Azucaradas) e ICUI (Comestibles
-- Ultraprocesados Industrialmente).
--
-- Referencia normativa:
--   - Ley 2277 de 2022 / Estatuto Tributario Arts. 513-1 a 513-10.
--   - Resolución DIAN 000247 del 30 de diciembre de 2025 (tarifas IBUA 2026).
--   - https://www.gerencie.com/impuestos-saludables.html
--
-- Notas operativas:
--   * ICUI 2026: tarifa porcentual fija del 20% (código DIAN 35).
--   * IBUA 2026: tarifa nominal por cada 100 ml según gramos de azúcar añadido
--     (<5g: $0; >=5g y <9g: $40; >=9g: $68; código DIAN 34). En productos
--     vendidos por unidad/envase se registra en producto_impuesto.valor_especifico
--     el valor por unidad = (volumen_ml / 100) * tarifa_100ml.
--   * Naturaleza monofásica: los obligados directos ante la DIAN son productores
--     e importadores; en el POS quedan parametrizados para negocios obligados
--     o para control de compras/costos.
-- ============================================================================

INSERT IGNORE INTO `impuesto` (`codigo`, `descripcion`, `porcentaje`, `tipo`, `activo`) VALUES
  ('ICUI20', 'ICUI Comestibles Ultraprocesados 20% (2026)', 20.0000, 'PORCENTAJE', 1),
  ('IBUA0', 'IBUA Bebidas Azucaradas (<5g/100ml) $0 (2026)', 0.0000, 'VALOR_FIJO', 1),
  ('IBUA40', 'IBUA Bebidas Azucaradas (5g a <9g/100ml) $40/100ml (2026)', 40.0000, 'VALOR_FIJO', 1),
  ('IBUA68', 'IBUA Bebidas Azucaradas (>=9g/100ml) $68/100ml (2026)', 68.0000, 'VALOR_FIJO', 1);
