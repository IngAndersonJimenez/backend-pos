-- ============================================================================
-- Tenant / POS V9: Parametrización por defecto de Unidades de Medida estándar
-- para operación de supermercados y comercio minorista en Colombia.
--
-- Cubre todos los tipos definidos en medida.tipo_medida:
--   UNIDAD, MASA, VOLUMEN, LONGITUD y OTRA.
-- Inserción idempotente (INSERT IGNORE) respetando uk_medida_abreviatura.
-- ============================================================================

INSERT IGNORE INTO `medida` (`descripcion`, `abreviatura`, `tipo_medida`, `activo`) VALUES
  -- UNIDAD (conteo y empaques comerciales / presentaciones de compra y venta)
  ('Unidad', 'UND', 'UNIDAD', 1),
  ('Par', 'PAR', 'UNIDAD', 1),
  ('Docena', 'DOC', 'UNIDAD', 1),
  ('Paquete', 'PAQ', 'UNIDAD', 1),
  ('Bolsa', 'BOL', 'UNIDAD', 1),
  ('Botella', 'BOT', 'UNIDAD', 1),
  ('Lata', 'LAT', 'UNIDAD', 1),
  ('Caja', 'CAJ', 'UNIDAD', 1),
  ('Paca', 'PACA', 'UNIDAD', 1),
  ('Display', 'DISP', 'UNIDAD', 1),
  ('Bandeja', 'BAND', 'UNIDAD', 1),
  ('Rollo', 'ROLL', 'UNIDAD', 1),

  -- MASA (fruver, carnicería, charcutería, quesería y granel)
  ('Kilogramo', 'KG', 'MASA', 1),
  ('Gramo', 'G', 'MASA', 1),
  ('Libra', 'LB', 'MASA', 1),
  ('Miligramo', 'MG', 'MASA', 1),
  ('Arroba', 'ARR', 'MASA', 1),
  ('Bulto', 'BUL', 'MASA', 1),

  -- VOLUMEN (bebidas, lácteos, aceites, líquidos de aseo)
  ('Litro', 'L', 'VOLUMEN', 1),
  ('Mililitro', 'ML', 'VOLUMEN', 1),
  ('Centímetro cúbico', 'CC', 'VOLUMEN', 1),
  ('Galón', 'GAL', 'VOLUMEN', 1),

  -- LONGITUD (hogar, miscelánea, venta por metro)
  ('Metro', 'M', 'LONGITUD', 1),
  ('Centímetro', 'CM', 'LONGITUD', 1),

  -- OTRA
  ('Otra', 'OTR', 'OTRA', 1);
