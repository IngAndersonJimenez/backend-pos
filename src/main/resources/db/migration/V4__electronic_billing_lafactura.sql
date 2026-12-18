-- ============================================================================
-- Tenant / POS V4: Facturación Electrónica DIAN (LaFactura.co API v3.0)
-- - configuracion_facturacion_electronica: parametrización y credenciales
--   cifradas por empresa (1:1 con empresa)
-- - documento_electronico: trazabilidad fiscal completa (tascode, CUFE,
--   estado DIAN, reintentos, payload y respuesta JSON)
-- ============================================================================

CREATE TABLE IF NOT EXISTS `configuracion_facturacion_electronica` (
  `id_configuracion_fe` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_empresa` bigint unsigned NOT NULL,
  `proveedor` varchar(40) NOT NULL DEFAULT 'LAFACTURA',
  `ambiente` enum('PRUEBAS','PRODUCCION') NOT NULL DEFAULT 'PRUEBAS',
  `url_api` varchar(255) DEFAULT NULL,
  `usuario_api` varchar(150) DEFAULT NULL,
  `clave_api_cifrada` varchar(500) DEFAULT NULL,
  `prefijo_defecto` varchar(20) NOT NULL DEFAULT 'SETP',
  `ciudad_defecto` varchar(100) NOT NULL DEFAULT 'Bogotá D.C.',
  `codigo_municipio_defecto` varchar(10) NOT NULL DEFAULT '11001',
  `nota_defecto` varchar(250) DEFAULT NULL,
  `habilitado` tinyint(1) NOT NULL DEFAULT '0',
  `envio_automatico` tinyint(1) NOT NULL DEFAULT '1',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actualizado_en` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_configuracion_fe`),
  UNIQUE KEY `uk_fe_config_empresa` (`id_empresa`),
  CONSTRAINT `fk_fe_config_empresa` FOREIGN KEY (`id_empresa`) REFERENCES `empresa` (`id_empresa`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `documento_electronico` (
  `id_documento_electronico` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_factura_venta` bigint unsigned NOT NULL,
  `tipo_documento_electronico` enum('FACTURA_VENTA','NOTA_CREDITO') NOT NULL DEFAULT 'FACTURA_VENTA',
  `proveedor` varchar(40) NOT NULL DEFAULT 'LAFACTURA',
  `prefijo` varchar(20) NOT NULL,
  `numero_interno` varchar(60) NOT NULL,
  `numero_documento_externo` varchar(80) DEFAULT NULL,
  `tascode` varchar(120) DEFAULT NULL,
  `cufe` varchar(200) DEFAULT NULL,
  `estado` enum('PENDIENTE','ENVIANDO','ACEPTADA','RECHAZADA','ERROR_CONEXION') NOT NULL DEFAULT 'PENDIENTE',
  `codigo_respuesta` int DEFAULT NULL,
  `mensaje_respuesta` varchar(500) DEFAULT NULL,
  `correo_destino` varchar(150) DEFAULT NULL,
  `url_pdf` varchar(500) DEFAULT NULL,
  `url_xml` varchar(500) DEFAULT NULL,
  `intentos` int unsigned NOT NULL DEFAULT '0',
  `ultimo_envio_en` datetime DEFAULT NULL,
  `aceptado_en` datetime DEFAULT NULL,
  `payload_enviado` json DEFAULT NULL,
  `respuesta_proveedor` json DEFAULT NULL,
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actualizado_en` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_documento_electronico`),
  UNIQUE KEY `uk_doc_elec_factura_tipo` (`id_factura_venta`, `tipo_documento_electronico`),
  KEY `idx_doc_elec_tascode` (`tascode`),
  KEY `idx_doc_elec_cufe` (`cufe`),
  KEY `idx_doc_elec_estado_fecha` (`estado`, `creado_en`),
  CONSTRAINT `fk_doc_elec_factura` FOREIGN KEY (`id_factura_venta`) REFERENCES `factura_venta` (`id_factura_venta`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
