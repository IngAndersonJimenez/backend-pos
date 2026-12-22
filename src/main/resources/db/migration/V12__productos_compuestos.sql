-- ============================================================================
-- Tenant / POS V12: Productos compuestos (anchetas / combos) con reserva de
-- inventario por bodega y lote (FEFO), armado/descomposición y snapshot de
-- componentes vendidos (ADR-020).
-- ============================================================================

-- 1. Bandera de producto compuesto en producto
ALTER TABLE `producto`
  ADD COLUMN `es_compuesto` tinyint(1) NOT NULL DEFAULT 0 AFTER `controla_vencimiento`;

-- 2. Saldo reservado en inventario (por producto y bodega)
ALTER TABLE `inventario`
  ADD COLUMN `unidades_reservadas` decimal(18,3) NOT NULL DEFAULT '0.000' AFTER `unidades_disponibles`,
  ADD CONSTRAINT `chk_inventario_reservadas` CHECK ((`unidades_reservadas` >= 0));

-- 3. Saldo reservado por lote (para FEFO y descomposición exacta)
ALTER TABLE `inventario_lote`
  ADD COLUMN `cantidad_reservada` decimal(18,3) NOT NULL DEFAULT '0.000' AFTER `cantidad_disponible`,
  ADD CONSTRAINT `chk_lote_reservada` CHECK (((`cantidad_reservada` >= 0) and ((`cantidad_disponible` + `cantidad_reservada`) <= `cantidad_inicial`)));

-- 4. Receta inmutable de componentes de un producto compuesto
CREATE TABLE IF NOT EXISTS `producto_componente` (
  `id_producto_componente` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_producto_padre` bigint unsigned NOT NULL,
  `id_producto_hijo` bigint unsigned NOT NULL,
  `cantidad` decimal(18,3) NOT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_producto_componente`),
  UNIQUE KEY `uk_producto_componente` (`id_producto_padre`,`id_producto_hijo`),
  KEY `idx_prod_comp_hijo` (`id_producto_hijo`),
  CONSTRAINT `fk_prod_comp_padre` FOREIGN KEY (`id_producto_padre`) REFERENCES `producto` (`id_producto`),
  CONSTRAINT `fk_prod_comp_hijo` FOREIGN KEY (`id_producto_hijo`) REFERENCES `producto` (`id_producto`),
  CONSTRAINT `chk_prod_comp_distinto` CHECK ((`id_producto_padre` <> `id_producto_hijo`)),
  CONSTRAINT `chk_prod_comp_cantidad` CHECK ((`cantidad` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 5. Bitácora de operaciones de armado y descomposición/liberación
CREATE TABLE IF NOT EXISTS `ensamble_compuesto` (
  `id_ensamble` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_producto_compuesto` bigint unsigned NOT NULL,
  `id_bodega` bigint unsigned NOT NULL,
  `tipo_operacion` enum('ARMADO','DESCOMPOSICION') NOT NULL,
  `cantidad` decimal(18,3) NOT NULL,
  `observacion` varchar(250) DEFAULT NULL,
  `id_usuario` bigint unsigned DEFAULT NULL,
  `fecha_operacion` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_ensamble`),
  KEY `idx_ensamble_compuesto_bodega` (`id_producto_compuesto`,`id_bodega`,`fecha_operacion`),
  KEY `fk_ensamble_bodega` (`id_bodega`),
  KEY `fk_ensamble_usuario` (`id_usuario`),
  CONSTRAINT `fk_ensamble_producto` FOREIGN KEY (`id_producto_compuesto`) REFERENCES `producto` (`id_producto`),
  CONSTRAINT `fk_ensamble_bodega` FOREIGN KEY (`id_bodega`) REFERENCES `bodega` (`id_bodega`),
  CONSTRAINT `fk_ensamble_usuario` FOREIGN KEY (`id_usuario`) REFERENCES `usuario` (`id_usuario`),
  CONSTRAINT `chk_ensamble_cantidad` CHECK ((`cantidad` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 6. Snapshot inmutable de componentes descontados en cada venta de un compuesto
CREATE TABLE IF NOT EXISTS `detalle_venta_componente` (
  `id_detalle_venta_componente` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_detalle_venta` bigint unsigned NOT NULL,
  `id_producto_hijo` bigint unsigned NOT NULL,
  `sku_snapshot` varchar(60) NOT NULL,
  `descripcion_snapshot` varchar(180) NOT NULL,
  `cantidad_por_unidad` decimal(18,3) NOT NULL,
  `cantidad_total` decimal(18,3) NOT NULL,
  `costo_unitario_snapshot` decimal(18,4) NOT NULL DEFAULT '0.0000',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_detalle_venta_componente`),
  KEY `idx_dvc_detalle_venta` (`id_detalle_venta`),
  KEY `idx_dvc_producto_hijo` (`id_producto_hijo`),
  CONSTRAINT `fk_dvc_detalle_venta` FOREIGN KEY (`id_detalle_venta`) REFERENCES `detalle_factura_venta` (`id_detalle_venta`),
  CONSTRAINT `fk_dvc_producto_hijo` FOREIGN KEY (`id_producto_hijo`) REFERENCES `producto` (`id_producto`),
  CONSTRAINT `chk_dvc_cantidades` CHECK (((`cantidad_por_unidad` > 0) and (`cantidad_total` > 0)))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- 7. Tipos de movimiento de inventario para productos compuestos y reservas
INSERT IGNORE INTO `tipo_movimiento_inventario` (`codigo`, `descripcion`, `naturaleza`, `activo`) VALUES
  ('ARMADO_ENTRADA', 'Entrada por armado de producto compuesto', 'ENTRADA', 1),
  ('DESARMADO_SALIDA', 'Salida por descomposición de producto compuesto', 'SALIDA', 1),
  ('RESERVA_COMPUESTO', 'Reserva de componente para armado de compuesto', 'SALIDA', 1),
  ('LIBERACION_COMPUESTO', 'Liberación de componente por descomposición de compuesto', 'ENTRADA', 1),
  ('VENTA_COMPONENTE', 'Salida definitiva de componente reservado por venta de compuesto', 'SALIDA', 1),
  ('REINGRESO_COMPONENTE', 'Reingreso de componente reservado por anulación/devolución de compuesto', 'ENTRADA', 1);
