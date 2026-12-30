# API POS (`backend-pos/`) — Reglas de Ingeniería

Complementa las reglas globales de `../AGENTS.md`. Aplica exclusivamente a `backend-pos/`, la API principal de operaciones del supermercado (con repositorio Git propio `.git`).

## Alcance y stack vigente

- Consultar `pom.xml` y `src/main/resources/application.yaml` para versiones y configuración reales (actualmente **Java 27**, **Spring Boot 4.2.0**, **Spring Cloud 2026.0.0**, Spring Data JPA, OAuth2 Resource Server, OpenFeign, Springdoc OpenAPI y MySQL Connector/J).
- No introducir nuevas dependencias ni cambiar versiones sin justificación y aprobación explícita.
- El motor oficial del sistema es **MySQL 8** (ADR-003) y el modelo multi-tenant es **1 tenant = 1 empresa** con múltiples usuarios secundarios (ADR-014). Ver reglas completas en `../AGENTS.md`.

## Fuentes de contexto obligatorias

Contrastar siempre el código actual con:

- `../docs/architecture/system-overview.md` y `../docs/architecture/architecture-decisions.md`
- `../docs/database/SuperV2.sql`, `entity-relationships.md`, `data-dictionary.md`, `business-constraints.md`
- `../docs/modules/` y `docs/diseno-servicios-dominio.md`

Ante cualquier desfase documental (tablas, rutas o contratos ausentes), el código compilable y el esquema SQL verificado prevalecen como evidencia actual; documentar la brecha en lugar de asumir comportamientos inexistentes.

## Organización de paquetes y responsabilidades (`com.codevision.pos`)

- `web/controller`: adaptadores REST bajo `/api/v1/...` y manejo centralizado en `ApiExceptionHandler`. Sin lógica de negocio ni acceso directo a repositorios.
- `web/security`: extracción del actor autenticado exclusivamente desde el JWT (`AuthenticatedActor`). Resuelve el `id_usuario` local del tenant por `sub` (`keycloak_user_id`), luego `id_empresa + usuario_login`, luego `correo`, con fallback al `identifier` numérico (nunca asumir que el `identifier` global de `manager_access` equivale a `usuario.id_usuario`).
- `domain/service` y `domain/service/dto`: servicios transaccionales, validaciones de negocio, cálculo fiscal y DTOs tipados (Java records). No exponer entidades JPA en contratos HTTP.
- `domain/repository`: interfaces Spring Data JPA y consultas de bloqueo (`findForUpdate`, FEFO).
- `domain/entity`: mapeo JPA por dominio (`catalogo`, `terceros`, `compras`, `inventario`, `ventas`, `caja`, `pagos`, `devoluciones`, `promociones`, `organizacion`, `analitica`). Mantener `@ManyToOne(fetch = FetchType.LAZY)` y evitar entidades huérfanas sin correspondencia en esquema.
- `domain/client`: clientes Feign para integraciones externas; no dejar clientes ni DTOs muertos sin consumidor.
- `config` y `config/schema`: seguridad, multi-tenancy Hibernate y OpenAPI (evitar configuraciones Swagger/OpenAPI duplicadas).

## Multi-tenancy, seguridad y autorización

- **Aislamiento de tenant:** extraer el tenant únicamente del claim JWT `schema` en `TenantFilter` (tras autenticación Bearer). Validar formato/allowlist del esquema, rechazar peticiones autenticadas sin tenant válido (sin fallback silencioso a `supermarketpos_v2`) y restablecer el catálogo/esquema en `MultiTenantConnectionProviderImpl.releaseConnection()`.
- **Prevención de IDOR:** no aceptar `usuarioId`, `idUser`, `empresaId` ni `sucursalId` desde query params o body sin validarlos contra el `Jwt` autenticado (`AuthenticatedActor`) y la pertenencia del usuario a la empresa/sucursal.
- **Seguridad HTTP y RBAC:** prohibido ampliar reglas `permitAll()` en `/api/**` (tender a `.anyRequest().authenticated()`). Incorporar autorización por roles (`JwtAuthenticationConverter` + `@EnableMethodSecurity` / `@PreAuthorize`) al evolucionar seguridad.
- **Sin secretos en YAML:** no dejar contraseñas ni credenciales reales como valores por defecto en `application.yaml`.

## Reglas de dominio, transacciones y persistencia

- **Persistencia:** `spring.jpa.open-in-view: false` y `ddl-auto: none`. No modificar tablas ni columnas sin ADR y script de migración Flyway verificado en `src/main/resources/db/migration/` (`V1`–`V13`, sincronizado con `../pos-subscription-service/src/main/resources/db/migration/tenant/`). Nunca editar migraciones `V{N}` ya aplicadas en producción (crear siempre `V{N+1}`).
- **Bootstrap idempotente del tenant (`UsuarioService.sincronizar`):** al primer login, si la `Empresa` no existe se crea con los datos del JWT; si no tiene ninguna sucursal, crea automáticamente `Sucursal "Principal"` (`SUC-001`), `Bodega "Bodega Principal"` (`BOD-001`, tipo `VENTA`) y `Caja "Caja Principal"` (`CAJA-001`).
- **Límites SaaS en servidor (`PlanLimitsService`):** validar cupos de `sucursales`, `bodegas`, `cajas` y `max_documentos_fe` (y bloqueo `403` de configuración/emisión de Facturación Electrónica en cuentas demo/`TRIAL`) consultando `pos-subscription-service` **fuera** de transacciones de BD abiertas.
- **Inventario y concurrencia:**
  - `InventarioService` es el único servicio autorizado para modificar existencias, lotes y `movimiento_inventario`.
  - Prohibido stock negativo; los productos con `controlaVencimiento=true` deben consumir lotes por **FEFO** rechazando lotes vencidos.
  - Adquirir bloqueos `PESSIMISTIC_WRITE` en orden determinista (ordenado por `productoId`) para evitar deadlocks en compras y ventas multilínea, y manejar concurrencia al inicializar filas `(producto, bodega)`.
- **Compras, ventas, impuestos y caja:**
  - Usar `BigDecimal` con escalas del modelo y asegurar coherencia entre `subtotal`, `descuento`, `impuestoTotal` (incluyendo impuestos `VALOR_FIJO` y `PORCENTAJE`, incluidos o no en precio) y `total`.
  - No descontar inventario definitivamente en documentos `BORRADOR` sin mecanismo atómico de cancelación/liberación.
  - Toda reversión o devolución contabilizada debe mantener consistencia atómica en inventario/lotes, caja (`caja_movimiento`) y cuentas por pagar.
  - Evitar consultas N+1 en listados paginados (`ProductoService.listar()`, impuestos, etc.).
- **Excepciones:** centralizar traducciones HTTP en `ApiExceptionHandler` (incluyendo errores de validación, parámetros faltantes y conflictos de bloqueo/integridad) sin filtrar mensajes SQL internos.

## Pruebas y verificación

- Ejecutar `./mvnw test` y verificación de compilación tras cada cambio relevante.
- Agregar pruebas unitarias para reglas de negocio críticas (`CalculadorImpuestos`, `InventarioService`, `CompraService`, `VentaService`, `CajaService`, `PagoCompraService`, `PagoVentaService`) y pruebas de integración (WebMvc, seguridad y multi-tenancy) al modificar endpoints o flujos críticos.
- En cada entrega, resumir archivos modificados, impacto en contratos REST/esquema/frontend, pruebas ejecutadas y riesgos o validaciones pendientes.
