-- ============================================================================
-- Tenant V2: Datos semilla obligatorios del modelo operativo SuperV2
-- ============================================================================

INSERT IGNORE INTO tipo_movimiento_inventario (codigo,descripcion,naturaleza) VALUES
 ('COMPRA','Entrada por compra','ENTRADA'),
 ('VENTA','Salida por venta','SALIDA'),
 ('DEVOLUCION_VENTA','Reingreso por devolución de cliente','ENTRADA'),
 ('DEVOLUCION_COMPRA','Salida por devolución a proveedor','SALIDA'),
 ('AJUSTE_ENTRADA','Ajuste positivo','ENTRADA'),
 ('AJUSTE_SALIDA','Ajuste negativo','SALIDA'),
 ('TRANSFERENCIA_ENTRADA','Entrada por transferencia','ENTRADA'),
 ('TRANSFERENCIA_SALIDA','Salida por transferencia','SALIDA');

INSERT IGNORE INTO medio_pago (codigo,descripcion,requiere_referencia) VALUES
 ('EFECTIVO','Efectivo',FALSE),
 ('TARJETA_DEBITO','Tarjeta débito',TRUE),
 ('TARJETA_CREDITO','Tarjeta crédito',TRUE),
 ('TRANSFERENCIA','Transferencia bancaria',TRUE),
 ('QR','Pago QR',TRUE),
 ('CREDITO_CLIENTE','Crédito a cliente',FALSE),
 ('OTRO','Otro medio de pago',FALSE);

