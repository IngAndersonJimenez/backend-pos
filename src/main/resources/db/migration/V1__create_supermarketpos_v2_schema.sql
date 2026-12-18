-- ============================================================================
-- Tenant Baseline V1: Esquema operativo SuperV2 (MySQL 8, InnoDB, utf8mb4)
-- Ejecutado por Flyway dentro del esquema de cada tenant (tenant{N}).
-- ============================================================================

-- ---------------------------------------------------------------------------
-- 1. Organización, usuarios y estructura física
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS empresa (
  id_empresa BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  tipo_documento VARCHAR(20) NOT NULL,
  numero_documento VARCHAR(30) NOT NULL,
  razon_social VARCHAR(180) NOT NULL,
  nombre_comercial VARCHAR(180),
  correo VARCHAR(150), telefono VARCHAR(40), direccion VARCHAR(220),
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  actualizado_en DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_empresa_documento (tipo_documento, numero_documento)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS sucursal (
  id_sucursal BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_empresa BIGINT UNSIGNED NOT NULL,
  codigo VARCHAR(30) NOT NULL, nombre VARCHAR(120) NOT NULL,
  direccion VARCHAR(220), telefono VARCHAR(40), ciudad VARCHAR(100),
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  actualizado_en DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_sucursal_empresa_codigo (id_empresa,codigo),
  CONSTRAINT fk_sucursal_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS usuario (
  id_usuario BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_empresa BIGINT UNSIGNED NOT NULL,
  nombre VARCHAR(120) NOT NULL, correo VARCHAR(150), 
  usuario_login VARCHAR(80) NOT NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  actualizado_en DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_usuario_empresa_login (id_empresa,usuario_login),
  CONSTRAINT fk_usuario_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS bodega (
  id_bodega BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_sucursal BIGINT UNSIGNED NOT NULL,
  codigo VARCHAR(30) NOT NULL, nombre VARCHAR(120) NOT NULL,
  tipo VARCHAR(30) NOT NULL DEFAULT 'VENTA', activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_bodega_sucursal_codigo (id_sucursal,codigo),
  CONSTRAINT fk_bodega_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursal(id_sucursal)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 2. Catálogos y unidades de medida
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS medida (
  id_medida BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  descripcion VARCHAR(100) NOT NULL, abreviatura VARCHAR(20) NOT NULL,
  tipo_medida ENUM('UNIDAD','MASA','VOLUMEN','LONGITUD','OTRA') NOT NULL DEFAULT 'UNIDAD',
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_medida_abreviatura (abreviatura)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS marca (
  id_marca BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  descripcion VARCHAR(120) NOT NULL, abreviatura VARCHAR(40),
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_marca_descripcion (descripcion)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS categoria (
  id_categoria BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_categoria_padre BIGINT UNSIGNED NULL,
  descripcion VARCHAR(120) NOT NULL, activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_categoria_padre_descripcion (id_categoria_padre,descripcion),
  CONSTRAINT fk_categoria_padre FOREIGN KEY (id_categoria_padre) REFERENCES categoria(id_categoria)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS agrupacion (
  id_agrupacion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  descripcion VARCHAR(120) NOT NULL, abreviatura VARCHAR(40), activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_agrupacion_descripcion (descripcion)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS producto (
  id_producto BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  sku VARCHAR(60) NOT NULL, descripcion VARCHAR(180) NOT NULL,
  nombre_factura VARCHAR(180), id_marca BIGINT UNSIGNED NULL,
  id_categoria BIGINT UNSIGNED NULL, id_agrupacion BIGINT UNSIGNED NULL,
  id_medida_inventario BIGINT UNSIGNED NOT NULL,
  permite_fraccion BOOLEAN NOT NULL DEFAULT FALSE,
  controla_vencimiento BOOLEAN NOT NULL DEFAULT FALSE,
  gramos_azucar DECIMAL(10,3) NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  actualizado_en DATETIME NULL DEFAULT NULL ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_producto_sku (sku),
  KEY idx_producto_descripcion (descripcion),
  CONSTRAINT fk_producto_marca FOREIGN KEY (id_marca) REFERENCES marca(id_marca),
  CONSTRAINT fk_producto_categoria FOREIGN KEY (id_categoria) REFERENCES categoria(id_categoria),
  CONSTRAINT fk_producto_agrupacion FOREIGN KEY (id_agrupacion) REFERENCES agrupacion(id_agrupacion),
  CONSTRAINT fk_producto_medida FOREIGN KEY (id_medida_inventario) REFERENCES medida(id_medida)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS producto_codigo_barras (
  id_codigo_barras BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto BIGINT UNSIGNED NOT NULL, codigo_barras VARCHAR(50) NOT NULL,
  tipo_codigo ENUM('EAN13','EAN8','UPC','INTERNO','OTRO') NOT NULL DEFAULT 'EAN13',
  factor_conversion DECIMAL(18,6) NOT NULL DEFAULT 1,
  es_principal BOOLEAN NOT NULL DEFAULT FALSE, activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_codigo_barras (codigo_barras),
  CONSTRAINT chk_codigo_factor CHECK (factor_conversion > 0),
  CONSTRAINT fk_codigo_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
) ENGINE=InnoDB;

-- Presentaciones: compra/venta pueden expresarse en unidades diferentes a la
-- unidad base del inventario. factor_a_base indica cuántas unidades base contiene.
CREATE TABLE IF NOT EXISTS producto_presentacion (
  id_presentacion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto BIGINT UNSIGNED NOT NULL, nombre VARCHAR(80) NOT NULL,
  id_medida BIGINT UNSIGNED NOT NULL, factor_a_base DECIMAL(18,6) NOT NULL,
  permite_compra BOOLEAN NOT NULL DEFAULT TRUE, permite_venta BOOLEAN NOT NULL DEFAULT TRUE,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_presentacion_producto_nombre (id_producto,nombre),
  CONSTRAINT chk_presentacion_factor CHECK (factor_a_base > 0),
  CONSTRAINT fk_presentacion_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_presentacion_medida FOREIGN KEY (id_medida) REFERENCES medida(id_medida)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 3. Proveedores y clientes
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS proveedor (
  id_proveedor BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  tipo_documento VARCHAR(20), numero_documento VARCHAR(30),
  razon_social VARCHAR(180) NOT NULL, nombre_comercial VARCHAR(180),
  contacto VARCHAR(120), correo VARCHAR(150), telefono VARCHAR(40), direccion VARCHAR(220),
  plazo_pago_dias SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  activo BOOLEAN NOT NULL DEFAULT TRUE
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS producto_proveedor (
  id_producto BIGINT UNSIGNED NOT NULL, id_proveedor BIGINT UNSIGNED NOT NULL,
  codigo_producto_proveedor VARCHAR(80), id_presentacion BIGINT UNSIGNED NULL,
  costo_referencia DECIMAL(18,4), dias_reposicion SMALLINT UNSIGNED DEFAULT 0,
  proveedor_preferido BOOLEAN NOT NULL DEFAULT FALSE, activo BOOLEAN NOT NULL DEFAULT TRUE,
  PRIMARY KEY (id_producto,id_proveedor),
  CONSTRAINT fk_pp_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_pp_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedor(id_proveedor),
  CONSTRAINT fk_pp_presentacion FOREIGN KEY (id_presentacion) REFERENCES producto_presentacion(id_presentacion)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS cliente (
  id_cliente BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_empresa BIGINT UNSIGNED NOT NULL,
  tipo_documento VARCHAR(20), numero_documento VARCHAR(30),
  nombre VARCHAR(180) NOT NULL, correo VARCHAR(150), telefono VARCHAR(40), direccion VARCHAR(220),
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_cliente_documento (id_empresa,tipo_documento,numero_documento),
  CONSTRAINT fk_cliente_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 4. Precios, abastecimiento e impuestos
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS producto_precio_historial (
  id_producto_precio BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto BIGINT UNSIGNED NOT NULL,
  precio_venta DECIMAL(18,4) NOT NULL,
  precio_compra_referencia DECIMAL(18,4) NULL,
  fecha_inicio DATETIME NOT NULL, fecha_fin DATETIME NULL,
  motivo VARCHAR(180), id_usuario BIGINT UNSIGNED NULL,
  KEY idx_precio_producto_vigencia (id_producto,fecha_inicio,fecha_fin),
  CONSTRAINT chk_precio_venta CHECK (precio_venta >= 0),
  CONSTRAINT fk_precio_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_precio_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS producto_abastecimiento (
  id_producto BIGINT UNSIGNED NOT NULL, id_bodega BIGINT UNSIGNED NOT NULL,
  stock_minimo DECIMAL(18,3) NOT NULL DEFAULT 0,
  stock_maximo DECIMAL(18,3) NULL, punto_reorden DECIMAL(18,3) NULL,
  cantidad_seguridad DECIMAL(18,3) NOT NULL DEFAULT 0,
  dias_reposicion SMALLINT UNSIGNED NOT NULL DEFAULT 0,
  PRIMARY KEY (id_producto,id_bodega),
  CONSTRAINT chk_abastecimiento_rangos CHECK (stock_minimo >= 0 AND cantidad_seguridad >= 0 AND (stock_maximo IS NULL OR stock_maximo >= stock_minimo)),
  CONSTRAINT fk_abast_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_abast_bodega FOREIGN KEY (id_bodega) REFERENCES bodega(id_bodega)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS impuesto (
  id_impuesto BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(30) NOT NULL, descripcion VARCHAR(120) NOT NULL,
  porcentaje DECIMAL(9,4) NOT NULL DEFAULT 0,
  tipo ENUM('PORCENTAJE','VALOR_FIJO') NOT NULL DEFAULT 'PORCENTAJE',
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_impuesto_codigo (codigo),
  CONSTRAINT chk_impuesto_porcentaje CHECK (porcentaje >= 0)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS producto_impuesto (
  id_producto BIGINT UNSIGNED NOT NULL, id_impuesto BIGINT UNSIGNED NOT NULL,
  valor_especifico DECIMAL(18,4) NULL, incluido_en_precio BOOLEAN NOT NULL DEFAULT FALSE,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  PRIMARY KEY (id_producto,id_impuesto),
  CONSTRAINT fk_pi_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_pi_impuesto FOREIGN KEY (id_impuesto) REFERENCES impuesto(id_impuesto)
) ENGINE=InnoDB;


-- ---------------------------------------------------------------------------
-- 6. Compras y recepción
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS factura_compra (
  id_factura_compra BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_empresa BIGINT UNSIGNED NOT NULL, id_sucursal BIGINT UNSIGNED NOT NULL,
  id_proveedor BIGINT UNSIGNED NOT NULL,
  numero_factura VARCHAR(80) NOT NULL, fecha_emision DATE NOT NULL,
  fecha_entrega DATETIME NULL, fecha_registro DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  subtotal DECIMAL(18,2) NOT NULL DEFAULT 0, descuento_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  impuesto_total DECIMAL(18,2) NOT NULL DEFAULT 0, total DECIMAL(18,2) NOT NULL DEFAULT 0,
  estado ENUM('BORRADOR','RECIBIDA','CONTABILIZADA','ANULADA') NOT NULL DEFAULT 'BORRADOR',
  observacion VARCHAR(250), id_usuario BIGINT UNSIGNED NULL,
  UNIQUE KEY uk_compra_proveedor_numero (id_proveedor,numero_factura),
  KEY idx_compra_fecha (id_empresa,fecha_emision),
  CONSTRAINT chk_compra_importes CHECK (subtotal >= 0 AND descuento_total >= 0 AND impuesto_total >= 0 AND total >= 0),
  CONSTRAINT fk_compra_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa),
  CONSTRAINT fk_compra_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursal(id_sucursal),
  CONSTRAINT fk_compra_proveedor FOREIGN KEY (id_proveedor) REFERENCES proveedor(id_proveedor),
  CONSTRAINT fk_compra_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_factura_compra (
  id_detalle_compra BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_compra BIGINT UNSIGNED NOT NULL, id_producto BIGINT UNSIGNED NOT NULL,
  id_presentacion BIGINT UNSIGNED NULL,
  sku_snapshot VARCHAR(60) NOT NULL, descripcion_snapshot VARCHAR(180) NOT NULL,
  cantidad_presentacion DECIMAL(18,3) NOT NULL,
  factor_a_base DECIMAL(18,6) NOT NULL DEFAULT 1,
  cantidad_base DECIMAL(18,3) NOT NULL,
  costo_unitario_base DECIMAL(18,4) NOT NULL,
  descuento DECIMAL(18,2) NOT NULL DEFAULT 0,
  subtotal DECIMAL(18,2) NOT NULL, impuesto_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  total DECIMAL(18,2) NOT NULL,
  CONSTRAINT chk_det_compra_cant CHECK (cantidad_presentacion > 0 AND factor_a_base > 0 AND cantidad_base > 0),
  CONSTRAINT fk_dcompra_factura FOREIGN KEY (id_factura_compra) REFERENCES factura_compra(id_factura_compra),
  CONSTRAINT fk_dcompra_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_dcompra_presentacion FOREIGN KEY (id_presentacion) REFERENCES producto_presentacion(id_presentacion)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_compra_impuesto (
  id_detalle_compra_impuesto BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_detalle_compra BIGINT UNSIGNED NOT NULL, id_impuesto BIGINT UNSIGNED NOT NULL,
  codigo_impuesto_snapshot VARCHAR(30) NOT NULL, tarifa_snapshot DECIMAL(9,4) NOT NULL,
  base_gravable DECIMAL(18,2) NOT NULL, valor_impuesto DECIMAL(18,2) NOT NULL,
  CONSTRAINT fk_dci_detalle FOREIGN KEY (id_detalle_compra) REFERENCES detalle_factura_compra(id_detalle_compra),
  CONSTRAINT fk_dci_impuesto FOREIGN KEY (id_impuesto) REFERENCES impuesto(id_impuesto)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 7. Ventas y detalle de impuestos
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS factura_venta (
  id_factura_venta BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_sucursal BIGINT UNSIGNED NOT NULL,
  id_bodega BIGINT UNSIGNED NOT NULL, id_cliente BIGINT UNSIGNED NULL,
  consecutivo VARCHAR(80) NOT NULL, tipo_documento VARCHAR(30) NOT NULL DEFAULT 'POS',
  numero_documento_cliente VARCHAR(30) NULL, nombre_cliente_snapshot VARCHAR(180) NULL,
  fecha_venta DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  cantidad_total DECIMAL(18,3) NOT NULL DEFAULT 0,
  subtotal DECIMAL(18,2) NOT NULL DEFAULT 0, descuento_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  impuesto_total DECIMAL(18,2) NOT NULL DEFAULT 0, total DECIMAL(18,2) NOT NULL DEFAULT 0,
  estado ENUM('BORRADOR','PAGADA','ANULADA','DEVOLUCION_PARCIAL','DEVUELTA') NOT NULL DEFAULT 'BORRADOR',
  id_usuario BIGINT UNSIGNED NULL,
  UNIQUE KEY uk_venta_sucursal_consecutivo (id_sucursal,consecutivo),
  CONSTRAINT chk_venta_importes CHECK (subtotal >= 0 AND descuento_total >= 0 AND impuesto_total >= 0 AND total >= 0),
  CONSTRAINT fk_venta_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursal(id_sucursal),
  CONSTRAINT fk_venta_bodega FOREIGN KEY (id_bodega) REFERENCES bodega(id_bodega),
  CONSTRAINT fk_venta_cliente FOREIGN KEY (id_cliente) REFERENCES cliente(id_cliente),
  CONSTRAINT fk_venta_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_factura_venta (
  id_detalle_venta BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_venta BIGINT UNSIGNED NOT NULL, id_producto BIGINT UNSIGNED NOT NULL,
  id_presentacion BIGINT UNSIGNED NULL,
  sku_snapshot VARCHAR(60) NOT NULL, descripcion_snapshot VARCHAR(180) NOT NULL,
  cantidad DECIMAL(18,3) NOT NULL, factor_a_base DECIMAL(18,6) NOT NULL DEFAULT 1,
  cantidad_base DECIMAL(18,3) NOT NULL,
  precio_unitario DECIMAL(18,4) NOT NULL,
  descuento DECIMAL(18,2) NOT NULL DEFAULT 0,
  subtotal DECIMAL(18,2) NOT NULL, impuesto_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  total DECIMAL(18,2) NOT NULL,
  CONSTRAINT chk_det_venta_cant CHECK (cantidad > 0 AND factor_a_base > 0 AND cantidad_base > 0),
  CONSTRAINT fk_dventa_factura FOREIGN KEY (id_factura_venta) REFERENCES factura_venta(id_factura_venta),
  CONSTRAINT fk_dventa_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_dventa_presentacion FOREIGN KEY (id_presentacion) REFERENCES producto_presentacion(id_presentacion)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_venta_impuesto (
  id_detalle_venta_impuesto BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_detalle_venta BIGINT UNSIGNED NOT NULL, id_impuesto BIGINT UNSIGNED NOT NULL,
  codigo_impuesto_snapshot VARCHAR(30) NOT NULL, tarifa_snapshot DECIMAL(9,4) NOT NULL,
  base_gravable DECIMAL(18,2) NOT NULL, valor_impuesto DECIMAL(18,2) NOT NULL,
  CONSTRAINT fk_dvi_detalle FOREIGN KEY (id_detalle_venta) REFERENCES detalle_factura_venta(id_detalle_venta),
  CONSTRAINT fk_dvi_impuesto FOREIGN KEY (id_impuesto) REFERENCES impuesto(id_impuesto)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 5. Inventario: saldo por bodega, movimientos y lotes
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS inventario (
  id_inventario BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto BIGINT UNSIGNED NOT NULL, id_bodega BIGINT UNSIGNED NOT NULL,
  unidades_disponibles DECIMAL(18,3) NOT NULL DEFAULT 0,
  costo_promedio DECIMAL(18,4) NOT NULL DEFAULT 0,
  actualizado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  UNIQUE KEY uk_inventario_producto_bodega (id_producto,id_bodega),
  CONSTRAINT chk_inventario_cantidad CHECK (unidades_disponibles >= 0),
  CONSTRAINT fk_inventario_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_inventario_bodega FOREIGN KEY (id_bodega) REFERENCES bodega(id_bodega)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS tipo_movimiento_inventario (
  id_tipo_movimiento BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(30) NOT NULL, descripcion VARCHAR(100) NOT NULL,
  naturaleza ENUM('ENTRADA','SALIDA','NEUTRO') NOT NULL,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_tipo_movimiento_codigo (codigo)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS inventario_lote (
    id_lote BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,

    -- Identificación del producto y ubicación
    id_producto BIGINT UNSIGNED NOT NULL,
    id_bodega BIGINT UNSIGNED NOT NULL,

    -- Trazabilidad del origen de la mercancía
    id_detalle_compra BIGINT UNSIGNED NULL,

    -- Información del lote
    numero_lote VARCHAR(80) NULL,
    fecha_fabricacion DATE NULL,
    fecha_vencimiento DATE NULL,

    -- Control de cantidades
    cantidad_inicial DECIMAL(18,3) NOT NULL,
    cantidad_disponible DECIMAL(18,3) NOT NULL,

    -- Valoración del inventario
    costo_unitario DECIMAL(18,4) NOT NULL DEFAULT 0,

    -- Auditoría
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    -- Índices
    KEY idx_lote_vencimiento (
        id_producto,
        id_bodega,
        fecha_vencimiento
    ),

    KEY idx_lote_detalle_compra (
        id_detalle_compra
    ),

    -- Validaciones
    CONSTRAINT chk_lote_cantidades
        CHECK (
            cantidad_inicial >= 0
            AND cantidad_disponible >= 0
            AND cantidad_disponible <= cantidad_inicial
        ),

    CONSTRAINT chk_lote_costo
        CHECK (costo_unitario >= 0),

    -- Relaciones
    CONSTRAINT fk_lote_producto
        FOREIGN KEY (id_producto)
        REFERENCES producto(id_producto),

    CONSTRAINT fk_lote_bodega
        FOREIGN KEY (id_bodega)
        REFERENCES bodega(id_bodega),

    CONSTRAINT fk_lote_detalle_compra
        FOREIGN KEY (id_detalle_compra)
        REFERENCES detalle_factura_compra(id_detalle_compra)

) ENGINE=InnoDB;


CREATE TABLE IF NOT EXISTS detalle_venta_lote (
    id_detalle_venta_lote BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,

    id_detalle_venta BIGINT UNSIGNED NOT NULL,
    id_lote BIGINT UNSIGNED NOT NULL,

    cantidad_base DECIMAL(18,3) NOT NULL,
    costo_unitario DECIMAL(18,4) NOT NULL,

    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_venta_lote_cantidad
        CHECK (cantidad_base > 0),

    CONSTRAINT fk_dvl_detalle_venta
        FOREIGN KEY (id_detalle_venta)
        REFERENCES detalle_factura_venta(id_detalle_venta),

    CONSTRAINT fk_dvl_lote
        FOREIGN KEY (id_lote)
        REFERENCES inventario_lote(id_lote),

    INDEX idx_venta_lote_detalle (id_detalle_venta),
    INDEX idx_venta_lote_lote (id_lote)
) ENGINE=InnoDB;


CREATE TABLE IF NOT EXISTS movimiento_inventario (
  id_movimiento BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_inventario BIGINT UNSIGNED NOT NULL, id_tipo_movimiento BIGINT UNSIGNED NOT NULL,
  id_lote BIGINT UNSIGNED NULL,
  cantidad DECIMAL(18,3) NOT NULL,
  cantidad_firmada DECIMAL(18,3) NOT NULL,
  stock_anterior DECIMAL(18,3) NOT NULL, stock_posterior DECIMAL(18,3) NOT NULL,
  costo_unitario DECIMAL(18,4) NULL,
  documento_tipo VARCHAR(40), documento_id BIGINT UNSIGNED NULL,
  id_movimiento_reversa BIGINT UNSIGNED NULL,
  observacion VARCHAR(250), id_usuario BIGINT UNSIGNED NULL,
  fecha_movimiento DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  KEY idx_movimiento_inventario_fecha (id_inventario,fecha_movimiento),
  KEY idx_movimiento_documento (documento_tipo,documento_id),
  CONSTRAINT chk_movimiento_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_mov_inventario FOREIGN KEY (id_inventario) REFERENCES inventario(id_inventario),
  CONSTRAINT fk_mov_tipo FOREIGN KEY (id_tipo_movimiento) REFERENCES tipo_movimiento_inventario(id_tipo_movimiento),
  CONSTRAINT fk_mov_lote FOREIGN KEY (id_lote) REFERENCES inventario_lote(id_lote),
  CONSTRAINT fk_mov_reversa FOREIGN KEY (id_movimiento_reversa) REFERENCES movimiento_inventario(id_movimiento),
  CONSTRAINT fk_mov_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS transferencia_inventario (
  id_transferencia BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_bodega_origen BIGINT UNSIGNED NOT NULL, id_bodega_destino BIGINT UNSIGNED NOT NULL,
  fecha_solicitud DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  fecha_confirmacion DATETIME NULL,
  estado ENUM('BORRADOR','EN_TRANSITO','RECIBIDA','CANCELADA') NOT NULL DEFAULT 'BORRADOR',
  id_usuario BIGINT UNSIGNED NULL, observacion VARCHAR(250),
  CONSTRAINT chk_transferencia_bodegas CHECK (id_bodega_origen <> id_bodega_destino),
  CONSTRAINT fk_transf_origen FOREIGN KEY (id_bodega_origen) REFERENCES bodega(id_bodega),
  CONSTRAINT fk_transf_destino FOREIGN KEY (id_bodega_destino) REFERENCES bodega(id_bodega),
  CONSTRAINT fk_transf_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_transferencia_inventario (
  id_detalle_transferencia BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_transferencia BIGINT UNSIGNED NOT NULL, id_producto BIGINT UNSIGNED NOT NULL,
  cantidad_solicitada DECIMAL(18,3) NOT NULL, cantidad_enviada DECIMAL(18,3) NULL,
  cantidad_recibida DECIMAL(18,3) NULL,
  CONSTRAINT chk_transferencia_cantidad CHECK (cantidad_solicitada > 0),
  CONSTRAINT fk_dtrans_transferencia FOREIGN KEY (id_transferencia) REFERENCES transferencia_inventario(id_transferencia),
  CONSTRAINT fk_dtrans_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
) ENGINE=InnoDB;


-- ---------------------------------------------------------------------------
-- 8. Medios de pago y pagos mixtos
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS medio_pago (
  id_medio_pago BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  codigo VARCHAR(30) NOT NULL, descripcion VARCHAR(80) NOT NULL,
  requiere_referencia BOOLEAN NOT NULL DEFAULT FALSE,
  activo BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_medio_pago_codigo (codigo)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS venta_pago (
  id_venta_pago BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_venta BIGINT UNSIGNED NOT NULL, id_medio_pago BIGINT UNSIGNED NOT NULL,
  valor DECIMAL(18,2) NOT NULL, referencia VARCHAR(120),
  fecha_pago DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  estado ENUM('REGISTRADO','CONFIRMADO','RECHAZADO','REVERSADO') NOT NULL DEFAULT 'CONFIRMADO',
  CONSTRAINT chk_venta_pago_valor CHECK (valor > 0),
  CONSTRAINT fk_vp_venta FOREIGN KEY (id_factura_venta) REFERENCES factura_venta(id_factura_venta),
  CONSTRAINT fk_vp_medio FOREIGN KEY (id_medio_pago) REFERENCES medio_pago(id_medio_pago)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 9. Caja, sesiones, arqueos y movimientos de efectivo
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS caja (
  id_caja BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_sucursal BIGINT UNSIGNED NOT NULL, codigo VARCHAR(30) NOT NULL,
  descripcion VARCHAR(100) NOT NULL, activa BOOLEAN NOT NULL DEFAULT TRUE,
  UNIQUE KEY uk_caja_sucursal_codigo (id_sucursal,codigo),
  CONSTRAINT fk_caja_sucursal FOREIGN KEY (id_sucursal) REFERENCES sucursal(id_sucursal)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS caja_sesion (
  id_caja_sesion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_caja BIGINT UNSIGNED NOT NULL,
  id_usuario_apertura BIGINT UNSIGNED NOT NULL, id_usuario_cierre BIGINT UNSIGNED NULL,
  fecha_apertura DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP, fecha_cierre DATETIME NULL,
  saldo_inicial DECIMAL(18,2) NOT NULL DEFAULT 0,
  efectivo_esperado DECIMAL(18,2) NULL, efectivo_contado DECIMAL(18,2) NULL,
  diferencia DECIMAL(18,2) NULL,
  estado ENUM('ABIERTA','CERRADA','ANULADA') NOT NULL DEFAULT 'ABIERTA',
  CONSTRAINT chk_caja_saldo_inicial CHECK (saldo_inicial >= 0),
  CONSTRAINT fk_cs_caja FOREIGN KEY (id_caja) REFERENCES caja(id_caja),
  CONSTRAINT fk_cs_apertura FOREIGN KEY (id_usuario_apertura) REFERENCES usuario(id_usuario),
  CONSTRAINT fk_cs_cierre FOREIGN KEY (id_usuario_cierre) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS caja_movimiento (
  id_caja_movimiento BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_caja_sesion BIGINT UNSIGNED NOT NULL,
  tipo ENUM('APERTURA','VENTA_EFECTIVO','INGRESO','EGRESO','RETIRO','DEVOLUCION','CIERRE') NOT NULL,
  concepto VARCHAR(150) NOT NULL, valor DECIMAL(18,2) NOT NULL,
  naturaleza ENUM('ENTRADA','SALIDA') NOT NULL,
  documento_tipo VARCHAR(40), documento_id BIGINT UNSIGNED NULL,
  referencia VARCHAR(120), id_usuario BIGINT UNSIGNED NULL,
  fecha_movimiento DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT chk_caja_mov_valor CHECK (valor > 0),
  CONSTRAINT fk_cm_sesion FOREIGN KEY (id_caja_sesion) REFERENCES caja_sesion(id_caja_sesion),
  CONSTRAINT fk_cm_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario),
  KEY idx_caja_mov_sesion_fecha (id_caja_sesion,fecha_movimiento)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 10. Cuentas por pagar y pagos a proveedores
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS cuenta_por_pagar (
  id_cuenta_por_pagar BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_compra BIGINT UNSIGNED NOT NULL,
  fecha_emision DATE NOT NULL, fecha_vencimiento DATE NOT NULL,
  valor_original DECIMAL(18,2) NOT NULL, saldo_pendiente DECIMAL(18,2) NOT NULL,
  estado ENUM('PENDIENTE','PAGADA','VENCIDA','ANULADA') NOT NULL DEFAULT 'PENDIENTE',
  UNIQUE KEY uk_cxp_factura (id_factura_compra),
  KEY idx_cxp_vencimiento (fecha_vencimiento,estado),
  CONSTRAINT chk_cxp_saldos CHECK (valor_original >= 0 AND saldo_pendiente >= 0 AND saldo_pendiente <= valor_original),
  CONSTRAINT fk_cxp_compra FOREIGN KEY (id_factura_compra) REFERENCES factura_compra(id_factura_compra)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS pago_compra (
  id_pago_compra BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_cuenta_por_pagar BIGINT UNSIGNED NOT NULL, id_medio_pago BIGINT UNSIGNED NOT NULL,
  valor_pagado DECIMAL(18,2) NOT NULL, fecha_pago DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  referencia VARCHAR(120), estado ENUM('REGISTRADO','CONFIRMADO','RECHAZADO','REVERSADO') NOT NULL DEFAULT 'CONFIRMADO',
  id_usuario BIGINT UNSIGNED NULL,
  CONSTRAINT chk_pago_compra_valor CHECK (valor_pagado > 0),
  CONSTRAINT fk_pc_cxp FOREIGN KEY (id_cuenta_por_pagar) REFERENCES cuenta_por_pagar(id_cuenta_por_pagar),
  CONSTRAINT fk_pc_medio FOREIGN KEY (id_medio_pago) REFERENCES medio_pago(id_medio_pago),
  CONSTRAINT fk_pc_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 11. Devoluciones de ventas y compras
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS devolucion_venta (
  id_devolucion_venta BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_venta BIGINT UNSIGNED NOT NULL, fecha_devolucion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  motivo VARCHAR(220) NOT NULL,
  valor_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  estado ENUM('BORRADOR','APROBADA','PROCESADA','ANULADA') NOT NULL DEFAULT 'BORRADOR',
  id_usuario BIGINT UNSIGNED NULL,
  CONSTRAINT fk_dv_venta FOREIGN KEY (id_factura_venta) REFERENCES factura_venta(id_factura_venta),
  CONSTRAINT fk_dv_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_devolucion_venta (
  id_detalle_devolucion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_devolucion_venta BIGINT UNSIGNED NOT NULL, id_detalle_venta BIGINT UNSIGNED NOT NULL,
  cantidad DECIMAL(18,3) NOT NULL, valor_unitario DECIMAL(18,4) NOT NULL,
  valor_total DECIMAL(18,2) NOT NULL, reintegrar_inventario BOOLEAN NOT NULL DEFAULT TRUE,
  estado_producto ENUM('VENDIBLE','DANADO','VENCIDO','NO_REINGRESA') NOT NULL DEFAULT 'VENDIBLE',
  CONSTRAINT chk_det_dv_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_ddv_devolucion FOREIGN KEY (id_devolucion_venta) REFERENCES devolucion_venta(id_devolucion_venta),
  CONSTRAINT fk_ddv_detalle_venta FOREIGN KEY (id_detalle_venta) REFERENCES detalle_factura_venta(id_detalle_venta)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS devolucion_compra (
  id_devolucion_compra BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_factura_compra BIGINT UNSIGNED NOT NULL, fecha_devolucion DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  motivo VARCHAR(220) NOT NULL, valor_total DECIMAL(18,2) NOT NULL DEFAULT 0,
  estado ENUM('BORRADOR','APROBADA','PROCESADA','ANULADA') NOT NULL DEFAULT 'BORRADOR',
  id_usuario BIGINT UNSIGNED NULL,
  CONSTRAINT fk_dc_compra FOREIGN KEY (id_factura_compra) REFERENCES factura_compra(id_factura_compra),
  CONSTRAINT fk_dc_usuario FOREIGN KEY (id_usuario) REFERENCES usuario(id_usuario)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS detalle_devolucion_compra (
  id_detalle_devolucion_compra BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_devolucion_compra BIGINT UNSIGNED NOT NULL, id_detalle_compra BIGINT UNSIGNED NOT NULL,
  cantidad DECIMAL(18,3) NOT NULL, costo_unitario DECIMAL(18,4) NOT NULL,
  valor_total DECIMAL(18,2) NOT NULL,
  CONSTRAINT chk_det_dc_cantidad CHECK (cantidad > 0),
  CONSTRAINT fk_ddc_devolucion FOREIGN KEY (id_devolucion_compra) REFERENCES devolucion_compra(id_devolucion_compra),
  CONSTRAINT fk_ddc_detalle_compra FOREIGN KEY (id_detalle_compra) REFERENCES detalle_factura_compra(id_detalle_compra)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 12. Promociones y descuentos
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS promocion (
  id_promocion BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_empresa BIGINT UNSIGNED NOT NULL, nombre VARCHAR(120) NOT NULL,
  descripcion VARCHAR(250), tipo ENUM('PORCENTAJE','VALOR_FIJO','PRECIO_ESPECIAL','CANTIDAD_X_PRECIO') NOT NULL,
  valor DECIMAL(18,4) NOT NULL,
  fecha_inicio DATETIME NOT NULL, fecha_fin DATETIME NOT NULL,
  estado ENUM('BORRADOR','ACTIVA','FINALIZADA','CANCELADA') NOT NULL DEFAULT 'BORRADOR',
  CONSTRAINT chk_promocion_fechas CHECK (fecha_fin > fecha_inicio),
  CONSTRAINT chk_promocion_valor CHECK (valor >= 0),
  CONSTRAINT fk_promocion_empresa FOREIGN KEY (id_empresa) REFERENCES empresa(id_empresa)
) ENGINE=InnoDB;

CREATE TABLE IF NOT EXISTS promocion_producto (
  id_promocion BIGINT UNSIGNED NOT NULL, id_producto BIGINT UNSIGNED NOT NULL,
  PRIMARY KEY (id_promocion,id_producto),
  CONSTRAINT fk_promprod_promocion FOREIGN KEY (id_promocion) REFERENCES promocion(id_promocion),
  CONSTRAINT fk_promprod_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto)
) ENGINE=InnoDB;

-- ---------------------------------------------------------------------------
-- 13. Analítica y agregados de rotación (no reemplazan el libro transaccional)
-- ---------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS rotacion_producto (
  id_rotacion_producto BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
  id_producto BIGINT UNSIGNED NOT NULL, id_bodega BIGINT UNSIGNED NOT NULL,
  fecha_periodo DATE NOT NULL, granularidad ENUM('DIA','SEMANA','MES') NOT NULL DEFAULT 'DIA',
  cantidad_vendida DECIMAL(18,3) NOT NULL DEFAULT 0,
  valor_venta DECIMAL(18,2) NOT NULL DEFAULT 0,
  UNIQUE KEY uk_rotacion_producto_periodo (id_producto,id_bodega,fecha_periodo,granularidad),
  CONSTRAINT fk_rot_producto FOREIGN KEY (id_producto) REFERENCES producto(id_producto),
  CONSTRAINT fk_rot_bodega FOREIGN KEY (id_bodega) REFERENCES bodega(id_bodega)
) ENGINE=InnoDB;

