-- V14: Planificacion de compras y ordenes de compra (OC) con trazabilidad a factura_compra

CREATE TABLE IF NOT EXISTS orden_compra (
    id_orden_compra BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_empresa BIGINT UNSIGNED NOT NULL,
    id_sucursal BIGINT UNSIGNED NOT NULL,
    id_bodega BIGINT UNSIGNED NOT NULL,
    id_proveedor BIGINT UNSIGNED NOT NULL,
    numero_orden VARCHAR(60) NOT NULL,
    estado ENUM('BORRADOR','APROBADA','ENVIADA','RECIBIDA_PARCIAL','RECIBIDA_TOTAL','CANCELADA') NOT NULL DEFAULT 'BORRADOR',
    fecha_emision DATE NOT NULL,
    fecha_esperada DATE NULL,
    subtotal DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    total DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    observacion VARCHAR(250) NULL,
    id_usuario_crea BIGINT UNSIGNED NULL,
    id_usuario_aprueba BIGINT UNSIGNED NULL,
    fecha_aprobacion DATETIME NULL,
    fecha_envio DATETIME NULL,
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actualizado_en DATETIME NULL ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (id_orden_compra),
    UNIQUE KEY uk_oc_empresa_numero (id_empresa, numero_orden),
    KEY idx_oc_empresa_estado (id_empresa, estado),
    KEY idx_oc_bodega_estado (id_bodega, estado),
    KEY idx_oc_sucursal (id_sucursal),
    KEY idx_oc_proveedor (id_proveedor),
    KEY idx_oc_usuario_crea (id_usuario_crea),
    KEY idx_oc_usuario_aprueba (id_usuario_aprueba),
    CONSTRAINT fk_oc_empresa FOREIGN KEY (id_empresa) REFERENCES empresa (id_empresa),
    CONSTRAINT fk_oc_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursal (id_sucursal),
    CONSTRAINT fk_oc_bodega FOREIGN KEY (id_bodega) REFERENCES bodega (id_bodega),
    CONSTRAINT fk_oc_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedor (id_proveedor),
    CONSTRAINT fk_oc_usuario_crea FOREIGN KEY (id_usuario_crea) REFERENCES usuario (id_usuario),
    CONSTRAINT fk_oc_usuario_aprueba FOREIGN KEY (id_usuario_aprueba) REFERENCES usuario (id_usuario),
    CONSTRAINT chk_oc_subtotal_non_neg CHECK (subtotal >= 0),
    CONSTRAINT chk_oc_total_non_neg CHECK (total >= 0),
    CONSTRAINT chk_oc_fechas CHECK (fecha_esperada IS NULL OR fecha_esperada >= fecha_emision)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS detalle_orden_compra (
    id_detalle_orden_compra BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    id_orden_compra BIGINT UNSIGNED NOT NULL,
    id_producto BIGINT UNSIGNED NOT NULL,
    id_presentacion BIGINT UNSIGNED NULL,
    factor_a_base DECIMAL(18,6) NOT NULL DEFAULT 1.000000,
    cantidad_ordenada DECIMAL(18,3) NOT NULL,
    cantidad_recibida DECIMAL(18,3) NOT NULL DEFAULT 0.000,
    costo_unitario_estimado DECIMAL(18,4) NOT NULL DEFAULT 0.0000,
    subtotal DECIMAL(18,2) NOT NULL DEFAULT 0.00,
    origen_sugerido TINYINT(1) NOT NULL DEFAULT 0,
    PRIMARY KEY (id_detalle_orden_compra),
    KEY idx_doc_orden (id_orden_compra),
    KEY idx_doc_producto (id_producto),
    KEY idx_doc_presentacion (id_presentacion),
    CONSTRAINT fk_doc_orden FOREIGN KEY (id_orden_compra) REFERENCES orden_compra (id_orden_compra) ON DELETE CASCADE,
    CONSTRAINT fk_doc_producto FOREIGN KEY (id_producto) REFERENCES producto (id_producto),
    CONSTRAINT fk_doc_presentacion FOREIGN KEY (id_presentacion) REFERENCES producto_presentacion (id_presentacion),
    CONSTRAINT chk_doc_factor_pos CHECK (factor_a_base > 0),
    CONSTRAINT chk_doc_cant_ord_pos CHECK (cantidad_ordenada > 0),
    CONSTRAINT chk_doc_cant_rec_non_neg CHECK (cantidad_recibida >= 0),
    CONSTRAINT chk_doc_cant_rec_le_ord CHECK (cantidad_recibida <= cantidad_ordenada),
    CONSTRAINT chk_doc_costo_non_neg CHECK (costo_unitario_estimado >= 0),
    CONSTRAINT chk_doc_subtotal_non_neg CHECK (subtotal >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @col_exists := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'factura_compra'
      AND column_name = 'id_orden_compra'
);
SET @sql_add_col := IF(
    @col_exists = 0,
    'ALTER TABLE factura_compra ADD COLUMN id_orden_compra BIGINT UNSIGNED NULL AFTER id_proveedor, ADD KEY idx_fc_orden_compra (id_orden_compra), ADD CONSTRAINT fk_fc_orden_compra FOREIGN KEY (id_orden_compra) REFERENCES orden_compra (id_orden_compra)',
    'SELECT 1'
);
PREPARE stmt FROM @sql_add_col;
EXECUTE stmt;
DEALLOCATE PREPARE stmt;
