-- ============================================================================
-- Tenant / POS V5: Aprendizaje persistente de homologaciones XML por proveedor
-- - producto_proveedor_alias: soporta múltiples códigos externos y descripción
--   normalizada por (proveedor, producto) con contador de uso y último costo.
-- - idx_pp_proveedor_codigo: índice compuesto en producto_proveedor para
--   acelerar búsquedas por proveedor + código externo.
-- ============================================================================

CREATE TABLE IF NOT EXISTS `producto_proveedor_alias` (
  `id_alias` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_proveedor` bigint unsigned NOT NULL,
  `id_producto` bigint unsigned NOT NULL,
  `id_presentacion` bigint unsigned DEFAULT NULL,
  `codigo_externo` varchar(80) DEFAULT NULL,
  `descripcion_xml` varchar(255) DEFAULT NULL,
  `descripcion_normalizada` varchar(255) DEFAULT NULL,
  `ultimo_costo` decimal(18,4) DEFAULT NULL,
  `veces_usado` int unsigned NOT NULL DEFAULT '1',
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actualizado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_alias`),
  KEY `idx_ppa_proveedor_codigo` (`id_proveedor`, `codigo_externo`),
  KEY `idx_ppa_proveedor_desc` (`id_proveedor`, `descripcion_normalizada`(191)),
  KEY `idx_ppa_producto` (`id_producto`),
  KEY `idx_ppa_presentacion` (`id_presentacion`),
  CONSTRAINT `chk_ppa_ultimo_costo` CHECK (`ultimo_costo` IS NULL OR `ultimo_costo` >= 0),
  CONSTRAINT `fk_ppa_proveedor` FOREIGN KEY (`id_proveedor`) REFERENCES `proveedor` (`id_proveedor`),
  CONSTRAINT `fk_ppa_producto` FOREIGN KEY (`id_producto`) REFERENCES `producto` (`id_producto`),
  CONSTRAINT `fk_ppa_presentacion` FOREIGN KEY (`id_presentacion`) REFERENCES `producto_presentacion` (`id_presentacion`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE INDEX `idx_pp_proveedor_codigo`
  ON `producto_proveedor` (`id_proveedor`, `codigo_producto_proveedor`);
