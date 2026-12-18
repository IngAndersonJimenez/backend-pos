# Diseño de servicios del dominio POS

## Alcance y convenciones

El proyecto ya tiene entidades y repositorios JPA, pero no encontré servicios de producto, proveedor, compra, inventario o venta ni controladores REST para esos módulos. Este diseño define servicios de aplicación dentro de `com.codevision.pos.domain.service`; los controladores y DTO HTTP pueden agregarse después sin exponer entidades JPA.

Las operaciones de lectura pueden devolver DTOs de salida. Las escrituras reciben comandos/DTOs de entrada y usan repositorios dentro de límites transaccionales. Los importes se calculan con `BigDecimal`, nunca con `double`; las cantidades usan escala 3, factores escala 6, costos y precios escala 4 e importes monetarios escala 2, acorde con el SQL.

Los IDs de empresa, sucursal, usuario y tenant deben validarse en el servidor contra el contexto autenticado. No se deben aceptar como confiables solo porque llegaron en el cuerpo HTTP. Las relaciones con producto, proveedor, sucursal, bodega, cliente y usuario deben pertenecer a la misma empresa cuando corresponda.

## Servicios y contratos

### `ProductoService`

Responsable de catálogo, identificadores de venta y precio vigente. No modifica existencias: eso pertenece a `InventarioService`.

- `crear(CrearProductoCommand) -> ProductoResponse`
- `actualizar(long id, ActualizarProductoCommand) -> ProductoResponse`
- `buscarPorId(long id)`, `buscarPorSku(String sku)` y `buscarPorCodigoBarras(String codigo)`
- `buscar(String texto, Pageable pageable)` y `listarActivos(Pageable pageable)`
- `cambiarEstado(long id, boolean activo)` como baja lógica; nunca borrar si el producto ya tiene referencias transaccionales
- `cambiarPrecio(long productoId, BigDecimal nuevoPrecio, String motivo, Long usuarioId)`

Validar SKU único, medida de inventario activa y referencias opcionales existentes. Al cambiar el precio, cerrar la fila vigente de `producto_precio_historial` y crear otra en una sola transacción. Presentaciones y códigos de barras deben pertenecer al producto; los factores de conversión deben ser mayores que cero. Las tarifas e importes de documentos históricos se guardan como snapshots, por lo que un cambio de impuesto/precio no recalcula facturas existentes.

### `ProveedorService`

- `crear(CrearProveedorCommand)`, `actualizar(long id, ActualizarProveedorCommand)`
- `buscarPorId(long id)`, `buscarPorDocumento(long empresaId, String tipo, String numero)`
- `buscarPorEmpresa(long empresaId, Pageable pageable)`
- `cambiarEstado(long id, boolean activo)`
- `asociarProducto(long proveedorId, AsociarProductoProveedorCommand)` y `desasociarProducto(...)` (desactivar la asociación si ya tiene referencias)

Validar que la empresa exista y que documento/razón social cumplan reglas del modelo. `producto_proveedor` tiene clave compuesta (`id_producto`, `id_proveedor`), costo de referencia y presentación opcional; la asociación no debe confundirse con el costo real histórico de una compra.

### `InventarioService`

Es el único componente que cambia el saldo y registra el libro de movimientos. Conviene separar métodos internos de escritura (no expuestos a controladores) de consultas públicas:

- `consultarStock(long productoId, long bodegaId)`
- `consultarPorBodega(long bodegaId, Pageable pageable)`
- `consultarMovimientos(long productoId, long bodegaId, Pageable pageable)`
- `ajustar(AjusteInventarioCommand)` para conteos autorizados, seleccionando `AJUSTE_ENTRADA` o `AJUSTE_SALIDA`
- operaciones internas `registrarEntradaCompra(...)`, `reservarYRegistrarSalidaVenta(...)` y reversas auditables

Cada cambio debe correr en la misma transacción que crea `movimiento_inventario`. Bloquear la fila de `inventario` (y lotes afectados) con `PESSIMISTIC_WRITE`/`SELECT ... FOR UPDATE`; comprobar que el saldo no quede negativo; actualizar saldo, costo promedio y timestamps; guardar `stock_anterior`, `stock_posterior`, `cantidad_firmada`, tipo, documento origen, usuario y lote. Crear fila de inventario si aún no existe, protegiendo la clave producto/bodega única contra carreras.

Para ventas, consumir lotes por FEFO (fecha de vencimiento ascendente, primero los que vencen antes) cuando el producto controle vencimiento y guardar `detalle_venta_lote`; rechazar lotes vencidos o sin saldo. Para productos sin lote, la salida se toma del saldo general. Las reversiones crean un movimiento nuevo que referencia el movimiento revertido; no editan ni borran movimientos contabilizados.

### `CompraService`

- `crearBorrador(CrearCompraCommand) -> CompraResponse`
- `actualizarBorrador(long compraId, ActualizarCompraCommand)`; solo estado `BORRADOR`
- `consultar(long compraId)` y `buscar(..., Pageable pageable)`
- `contabilizar(long compraId, ContabilizarCompraCommand)` dentro de una única transacción
- `anular(long compraId, String motivo, Long usuarioId)` mediante reversas, si ya tuvo impacto contable/inventario

Al crear/actualizar detalle, validar proveedor, empresa, sucursal, producto activo y presentación permitida para compra. Calcular cantidad base como cantidad de presentación × factor; guardar snapshots de SKU, descripción, factor y costo unitario base. Calcular subtotal, descuento, impuestos y total con redondeo monetario definido y reproducible. Copiar código/tarifa/base/valor de cada impuesto a `detalle_compra_impuesto`.

La contabilización verifica el estado e idempotencia, bloquea la factura, incrementa existencias y costo promedio, genera lotes para productos con vencimiento, registra movimientos `COMPRA`, crea `cuenta_por_pagar`, y cambia el estado final. Todo se confirma o se revierte junto. No aceptar una segunda contabilización de la misma factura.

### `VentaService`

- `crearBorrador(CrearVentaCommand) -> VentaResponse` (opcional si el POS trabaja solo con checkout inmediato)
- `cotizar(CotizarVentaCommand) -> CotizacionVentaResponse` sin persistir ni reservar stock
- `registrarVenta(RegistrarVentaCommand) -> VentaResponse` como checkout transaccional
- `consultar(long ventaId)` y `buscar(..., Pageable pageable)`
- `anular(long ventaId, String motivo, Long usuarioId)` mediante movimientos/pagos de reversa; no borrar

El checkout debe bloquear la venta/saldo y lotes necesarios; validar producto, precio vigente, presentación permitida para venta, stock disponible, cliente y empresa/sucursal/bodega. Calcular cantidades base, snapshots de precio/descripcion/impuestos, descuentos y totales en servidor; no confiar en precios/totales enviados por el cliente. Registrar pagos mixtos en `venta_pago`, validar que la suma de pagos confirmados cubra exactamente el total y que los medios con `requiere_referencia` tengan referencia. Para efectivo se requiere sesión de caja abierta de la sucursal y se registra `caja_movimiento`.

La transacción crea factura y detalles, consume inventario/lotes FEFO, escribe movimientos `VENTA`, asigna lotes a cada detalle, registra pagos y caja, y termina en `PAGADA`. Cualquier validación fallida revierte toda la operación.

## DTOs de comando sugeridos

- `CrearProductoCommand`: SKU, descripción, nombre de factura, IDs de marca/categoría/agrupación/medida, flags, códigos de barras, presentaciones e impuestos.
- `CrearProveedorCommand`: empresa autenticada, documento, razón social, contacto/dirección y plazo.
- `CrearCompraCommand`: proveedor, empresa/sucursal derivadas o validadas, número/fecha/documento, observación y líneas (producto, presentación, cantidad, costo, descuento, lotes/vencimientos).
- `ContabilizarCompraCommand`: bodega receptora y datos de lote que no estén definidos por línea.
- `AjusteInventarioCommand`: producto, bodega, cantidad positiva, tipo/razón y usuario autenticado.
- `RegistrarVentaCommand`: sucursal, bodega, cliente opcional, tipo de documento, líneas, pagos, sesión de caja y clave de idempotencia.

Las respuestas deben exponer IDs, estados, snapshots y totales; no deben serializar entidades con relaciones LAZY directamente.

## Bloqueos del modelo antes de implementar escrituras

1. `factura_compra` no guarda `id_bodega`, aunque la recepción debe afectar una bodega. Se debe pasar la bodega en el comando de contabilización y conservarla en una columna/tabla de recepción si hace falta auditarla; si una factura puede recibirse en varias bodegas, crear una entidad de recepción y líneas de recepción.
2. `InventarioLote` no mapea en Java columnas obligatorias del SQL: `producto`, `cantidadInicial`, `numeroLote`, `costoUnitario` y `creadoEn`. Sin corregir entidad/repositorio no se puede implementar de forma fiable recepción por lotes/FEFO.
3. `inventario` SQL tiene clave única `(id_producto,id_bodega)`; agregar consulta de bloqueo por ambos campos y no depender de `findById` autogenerado.
4. La venta requiere consecutivo único por sucursal. Definir si lo genera este servicio, una secuencia/tabla de consecutivos o el servicio Feign ya presente; manejar unicidad con reintento limitado o devolver conflicto.
5. `TenantContext` actual expone datos del usuario/tenant, pero revisar que el filtro se ejecute después de autenticar JWT y que el tenant no se derive de un header sin validar. La autorización por empresa/sucursal debe hacerse además de la selección del esquema MySQL.

## Límites transaccionales

`@Transactional` en contabilización de compra, checkout de venta, ajuste de inventario, recepción y reversa. Para controles de estado e inventario usar bloqueo pesimista. Las llamadas HTTP (p. ej. consecutivos/Keycloak) no deben ocurrir dentro de una transacción larga de base de datos; reservar el consecutivo antes o usar una secuencia local persistida con restricción única. Los errores de validación deben ser excepciones de dominio traducidas por la capa web a 400/404/409, sin filtrar errores SQL.

