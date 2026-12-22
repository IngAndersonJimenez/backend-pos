-- ============================================================================
-- Tenant / POS V6: Tabla tp_configuracion para parametrización técnica interna
-- de Facturación Electrónica (LaFactura.co) administrada por soporte/BD.
-- IMPORTANTE: Las credenciales (DATOS_FACTURACION) NUNCA se incluyen en
-- migraciones versionadas; soporte las registra por tenant en base de datos.
-- ============================================================================

CREATE TABLE IF NOT EXISTS `tp_configuracion` (
  `id_tp_configuracion` bigint unsigned NOT NULL AUTO_INCREMENT,
  `descripcion_parametro` varchar(255) NOT NULL,
  `valor1` varchar(1024) DEFAULT NULL,
  `valor2` varchar(500) DEFAULT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `fecha_creacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `fecha_modificacion` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_tp_configuracion`),
  UNIQUE KEY `uk_tp_configuracion_parametro` (`descripcion_parametro`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT IGNORE INTO `tp_configuracion` (`descripcion_parametro`, `valor1`, `valor2`, `activo`) VALUES
  ('FACTURAS_DISPONIBLES', '10000', '0', 1),
  ('lafactura.invoice.prefix', 'SETP', NULL, 1),
  ('lafactura.invoice.paymentType', '1', NULL, 1),
  ('lafactura.invoice.paymentCode', '10', NULL, 1),
  ('lafactura.invoice.note2', 'Factura generada automáticamente', NULL, 1),
  ('lafactura.customer.name', 'consumidor final', NULL, 1),
  ('lafactura.customer.additionalAccountID', '2', NULL, 1),
  ('lafactura.customer.city', 'No Reporta', NULL, 1),
  ('lafactura.customer.countrySubentity', '11001', NULL, 1),
  ('lafactura.customer.addressLine', 'Calle 1 # 1-1', NULL, 1),
  ('lafactura.customer.documentNumber', '222222222222', NULL, 1),
  ('lafactura.customer.documentType', '13', NULL, 1),
  ('lafactura.customer.telephone', '00000000', NULL, 1),
  ('lafactura.customer.email', 'cliente@ejemplo.com', NULL, 1),
  ('lafactura.item.defaultBrand', 'Genérica', NULL, 1),
  ('lafactura.item.defaultModel', 'Estándar', NULL, 1),
  ('lafactura.tax.defaultPercent', '19', NULL, 1),
  ('lafactura.envio.automatico', 'true', NULL, 1);
