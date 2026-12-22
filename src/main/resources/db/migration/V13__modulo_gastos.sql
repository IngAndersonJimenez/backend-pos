-- ============================================================================
-- Tenant / POS V13: Módulo de Gastos Operativos (OPEX) con categorías
-- pre-sembradas, trazabilidad por sucursal/medio de pago/proveedor y
-- vinculación opcional con sesión de caja abierta (ADR-021).
-- ============================================================================

CREATE TABLE IF NOT EXISTS `categoria_gasto` (
  `id_categoria_gasto` bigint unsigned NOT NULL AUTO_INCREMENT,
  `codigo` varchar(30) NOT NULL,
  `nombre` varchar(120) NOT NULL,
  `descripcion` varchar(250) DEFAULT NULL,
  `activo` tinyint(1) NOT NULL DEFAULT '1',
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id_categoria_gasto`),
  UNIQUE KEY `uk_categoria_gasto_codigo` (`codigo`),
  UNIQUE KEY `uk_categoria_gasto_nombre` (`nombre`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `gasto` (
  `id_gasto` bigint unsigned NOT NULL AUTO_INCREMENT,
  `id_empresa` bigint unsigned NOT NULL,
  `id_sucursal` bigint unsigned NOT NULL,
  `id_categoria_gasto` bigint unsigned NOT NULL,
  `id_medio_pago` bigint unsigned NOT NULL,
  `id_proveedor` bigint unsigned DEFAULT NULL,
  `id_caja_sesion` bigint unsigned DEFAULT NULL,
  `id_caja_movimiento` bigint unsigned DEFAULT NULL,
  `fecha_gasto` date NOT NULL,
  `concepto` varchar(180) NOT NULL,
  `beneficiario` varchar(180) DEFAULT NULL,
  `numero_soporte` varchar(80) DEFAULT NULL,
  `monto` decimal(18,2) NOT NULL,
  `origen_fondos` enum('EXTERNO','CAJA_SESION') NOT NULL DEFAULT 'EXTERNO',
  `estado` enum('REGISTRADO','ANULADO') NOT NULL DEFAULT 'REGISTRADO',
  `observacion` varchar(300) DEFAULT NULL,
  `motivo_anulacion` varchar(250) DEFAULT NULL,
  `id_usuario` bigint unsigned DEFAULT NULL,
  `id_usuario_anulacion` bigint unsigned DEFAULT NULL,
  `creado_en` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `actualizado_en` datetime DEFAULT NULL,
  `anulado_en` datetime DEFAULT NULL,
  PRIMARY KEY (`id_gasto`),
  KEY `idx_gasto_empresa_fecha` (`id_empresa`,`fecha_gasto`),
  KEY `idx_gasto_empresa_estado` (`id_empresa`,`estado`,`fecha_gasto`),
  KEY `idx_gasto_sucursal` (`id_sucursal`),
  KEY `idx_gasto_categoria` (`id_categoria_gasto`),
  KEY `idx_gasto_medio_pago` (`id_medio_pago`),
  KEY `idx_gasto_proveedor` (`id_proveedor`),
  KEY `idx_gasto_caja_sesion` (`id_caja_sesion`),
  KEY `idx_gasto_caja_movimiento` (`id_caja_movimiento`),
  KEY `idx_gasto_usuario` (`id_usuario`),
  KEY `idx_gasto_usuario_anulacion` (`id_usuario_anulacion`),
  CONSTRAINT `fk_gasto_empresa` FOREIGN KEY (`id_empresa`) REFERENCES `empresa` (`id_empresa`),
  CONSTRAINT `fk_gasto_sucursal` FOREIGN KEY (`id_sucursal`) REFERENCES `sucursal` (`id_sucursal`),
  CONSTRAINT `fk_gasto_categoria` FOREIGN KEY (`id_categoria_gasto`) REFERENCES `categoria_gasto` (`id_categoria_gasto`),
  CONSTRAINT `fk_gasto_medio_pago` FOREIGN KEY (`id_medio_pago`) REFERENCES `medio_pago` (`id_medio_pago`),
  CONSTRAINT `fk_gasto_proveedor` FOREIGN KEY (`id_proveedor`) REFERENCES `proveedor` (`id_proveedor`),
  CONSTRAINT `fk_gasto_caja_sesion` FOREIGN KEY (`id_caja_sesion`) REFERENCES `caja_sesion` (`id_caja_sesion`),
  CONSTRAINT `fk_gasto_caja_movimiento` FOREIGN KEY (`id_caja_movimiento`) REFERENCES `caja_movimiento` (`id_caja_movimiento`),
  CONSTRAINT `fk_gasto_usuario` FOREIGN KEY (`id_usuario`) REFERENCES `usuario` (`id_usuario`),
  CONSTRAINT `fk_gasto_usuario_anulacion` FOREIGN KEY (`id_usuario_anulacion`) REFERENCES `usuario` (`id_usuario`),
  CONSTRAINT `chk_gasto_monto` CHECK ((`monto` > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Semilla estándar de categorías de gasto operativo para supermercados en Colombia
INSERT IGNORE INTO `categoria_gasto` (`codigo`, `nombre`, `descripcion`, `activo`) VALUES
  ('ARRIENDO', 'Arriendo y administración', 'Canon de arrendamiento del local, bodega y cuota de administración', 1),
  ('SERVICIOS', 'Servicios públicos', 'Energía eléctrica, agua, gas, internet y telefonía del punto de venta', 1),
  ('NOMINA', 'Nómina y turnos', 'Salarios, horas extras, seguridad social, prestaciones y turnos de apoyo', 1),
  ('MANTENIMIENTO', 'Mantenimiento y equipos', 'Reparación de neveras, básculas, aires acondicionados, POS e instalaciones', 1),
  ('ASEO_PAPELERIA', 'Aseo, empaques y papelería', 'Insumos de limpieza, bolsas, rollos térmicos, etiquetas y papelería', 1),
  ('TRANSPORTE', 'Transporte y domicilios', 'Fletes, acarreos, combustible y pagos de domicilios', 1),
  ('IMPUESTOS_LICENCIAS', 'Impuestos y licencias', 'Industria y comercio (ICA), Cámara de Comercio, Sayco/Acinpro y permisos', 1),
  ('COMISIONES', 'Comisiones bancarias y datáfono', 'Cuotas de manejo, comisiones de tarjetas, transferencias y plataformas', 1),
  ('PUBLICIDAD', 'Publicidad y mercadeo', 'Volantes, avisos, redes sociales y material promocional', 1),
  ('OTROS', 'Otros gastos operativos', 'Gastos menores o extraordinarios de operación no clasificados', 1);
