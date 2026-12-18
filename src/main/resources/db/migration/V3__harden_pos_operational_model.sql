-- ============================================================================
-- Tenant / POS V3: Mejoras DBA P0 del modelo operativo SuperV2 (MySQL 8)
-- - Índices críticos de consulta operativa (ventas, caja, pagos, compras, terceros)
-- - Unicidad física de proveedor por documento, 1 sesión ABIERTA por caja y
--   1 precio vigente por producto (columnas generadas MySQL 8)
-- - Nueva tabla numeracion_documento para consecutivos concurrentes por sucursal
-- - Enlace factura_venta -> caja_sesion e idempotency_key UNIQUE
-- - Vínculo inmutable usuario.keycloak_user_id (CHAR(36) UNIQUE)
-- ============================================================================

-- 1. Índices operativos críticos
ALTER TABLE `factura_venta`
  ADD COLUMN `id_caja_sesion` bigint unsigned DEFAULT NULL AFTER `id_bodega`,
  ADD COLUMN `idempotency_key` varchar(64) DEFAULT NULL AFTER `consecutivo`,
  ADD UNIQUE KEY `uk_venta_idempotency_key` (`idempotency_key`),
  ADD KEY `idx_venta_sucursal_fecha` (`id_sucursal`, `fecha_venta`),
  ADD KEY `idx_venta_estado_fecha` (`estado`, `fecha_venta`),
  ADD KEY `fk_venta_caja_sesion` (`id_caja_sesion`),
  ADD CONSTRAINT `fk_venta_caja_sesion` FOREIGN KEY (`id_caja_sesion`) REFERENCES `caja_sesion` (`id_caja_sesion`);

ALTER TABLE `caja_sesion`
  ADD COLUMN `caja_abierta_key` bigint unsigned
    GENERATED ALWAYS AS (CASE WHEN `estado` = 'ABIERTA' THEN `id_caja` ELSE NULL END) STORED,
  ADD UNIQUE KEY `uk_caja_sesion_abierta` (`caja_abierta_key`),
  ADD KEY `idx_caja_sesion_caja_estado` (`id_caja`, `estado`),
  ADD KEY `idx_caja_sesion_caja_apertura` (`id_caja`, `fecha_apertura`),
  ADD CONSTRAINT `chk_caja_sesion_fechas` CHECK (`fecha_cierre` IS NULL OR `fecha_cierre` >= `fecha_apertura`);

ALTER TABLE `venta_pago`
  ADD KEY `idx_venta_pago_venta_estado` (`id_factura_venta`, `estado`),
  ADD KEY `idx_venta_pago_fecha_medio` (`fecha_pago`, `id_medio_pago`);

ALTER TABLE `factura_compra`
  ADD KEY `idx_compra_sucursal_estado_fecha` (`id_sucursal`, `estado`, `fecha_emision`),
  ADD KEY `idx_compra_proveedor_fecha` (`id_proveedor`, `fecha_emision`);

ALTER TABLE `cliente`
  ADD KEY `idx_cliente_nombre` (`nombre`);

ALTER TABLE `proveedor`
  ADD UNIQUE KEY `uk_proveedor_documento` (`tipo_documento`, `numero_documento`),
  ADD KEY `idx_proveedor_razon_social` (`razon_social`);

-- 2. Unicidad física de precio vigente único por producto y validaciones
ALTER TABLE `producto_precio_historial`
  ADD COLUMN `precio_vigente_key` bigint unsigned
    GENERATED ALWAYS AS (CASE WHEN `fecha_fin` IS NULL THEN `id_producto` ELSE NULL END) STORED,
  ADD UNIQUE KEY `uk_producto_precio_vigente` (`precio_vigente_key`),
  ADD CONSTRAINT `chk_precio_vigencia_fechas` CHECK (`fecha_fin` IS NULL OR `fecha_fin` >= `fecha_inicio`);

-- 3. Identificador inmutable de Keycloak en usuario operativo del tenant
ALTER TABLE `usuario`
  ADD COLUMN `keycloak_user_id` char(36) DEFAULT NULL AFTER `correo`,
  ADD UNIQUE KEY `uk_usuario_keycloak_id` (`keycloak_user_id`);

-- 4. Tabla de numeración / resoluciones de documentos por sucursal
CREATE TABLE IF NOT EXISTS `numeracion_documento` (
  `id_numeracion` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_sucursal` bigint unsigned NOT NULL,
  `tipo_documento` varchar(30) NOT NULL DEFAULT 'POS',
  `prefijo` varchar(20) NOT NULL DEFAULT '',
  `numero_inicial` bigint unsigned NOT NULL DEFAULT '1',
  `numero_final` bigint unsigned DEFAULT NULL,
  `consecutivo_actual` bigint unsigned NOT NULL DEFAULT '0',
  `resolucion` varchar(100) DEFAULT NULL,
  `fecha_inicio_vigencia` date DEFAULT NULL,
  `fecha_fin_vigencia` date DEFAULT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actualizado_en` datetime DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_numeracion`),
  UNIQUE KEY `uk_numeracion_sucursal_tipo_prefijo` (`id_sucursal`, `tipo_documento`, `prefijo`),
  KEY `idx_numeracion_sucursal_tipo_activo` (`id_sucursal`, `tipo_documento`, `activo`),
  CONSTRAINT `fk_numeracion_sucursal` FOREIGN KEY (`id_sucursal`) REFERENCES `sucursal` (`id_sucursal`),
  CONSTRAINT `chk_numeracion_rangos` CHECK (`numero_inicial` >= 1 AND (`numero_final` IS NULL OR `numero_final` >= `numero_inicial`) AND (`fecha_fin_vigencia` IS NULL OR `fecha_inicio_vigencia` IS NULL OR `fecha_fin_vigencia` >= `fecha_inicio_vigencia`))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
