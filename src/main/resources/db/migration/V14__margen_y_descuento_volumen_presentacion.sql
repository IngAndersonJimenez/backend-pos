-- Tenant / POS V14: Margen de utilidad unitario y descuento porcentual por volumen en presentaciones.
-- Regla de dominio: descuento_volumen_pct se aplica sobre el precio de venta del empaque
-- (precioVenta_base * factor_a_base) y nunca puede superar la mitad del margen real unitario.

ALTER TABLE producto_precio_historial
  ADD COLUMN margen_porcentaje DECIMAL(7,4) NULL AFTER precio_compra_referencia,
  ADD CONSTRAINT chk_precio_margen_pct CHECK (margen_porcentaje IS NULL OR (margen_porcentaje >= -1000 AND margen_porcentaje < 100));

ALTER TABLE producto_presentacion
  ADD COLUMN descuento_volumen_pct DECIMAL(5,2) NOT NULL DEFAULT 0.00 AFTER factor_a_base,
  ADD CONSTRAINT chk_presentacion_desc_vol_pct CHECK (descuento_volumen_pct >= 0 AND descuento_volumen_pct < 100);
