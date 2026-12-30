# Supermarket POS — Backend API (`backend-pos`)

API REST principal de operación comercial del ecosistema SaaS **Supermarket POS / Code Visión POS**. Es la única autoridad de reglas de negocio para catálogo, precios, promociones, terceros, compras (incluyendo digitalización de facturas XML DIAN con aprendizaje de homologaciones), inventario/lotes FEFO, transferencias entre bodegas, ventas/caja, devoluciones, pagos, cuentas por pagar, dashboard operativo y facturación electrónica DIAN (LaFactura.co API v3.0).

> **Reglas de ingeniería:** ver [AGENTS.md](./AGENTS.md) y las reglas globales del workspace en [../AGENTS.md](../AGENTS.md).  
> **Documentación compartida:** [../docs/architecture/system-overview.md](../docs/architecture/system-overview.md) y [../docs/architecture/architecture-decisions.md](../docs/architecture/architecture-decisions.md).

---

## Stack tecnológico

- **Lenguaje y framework:** Java **27**, Spring Boot **4.2.0**, Spring Cloud **2026.0.0**
- **Web y contratos:** Spring Web MVC, Springdoc OpenAPI **3.2.1** (`/swagger-ui.html`, `/v3/api-docs`), OpenFeign
- **Persistencia:** Spring Data JPA / Hibernate 7 (`open-in-view: false`, `ddl-auto: none`), MySQL Connector/J sobre **MySQL 8** (`InnoDB`, `utf8mb4`), Flyway MySQL **11.4.0**
- **Seguridad:** Spring Security OAuth2 Resource Server (JWT validado contra JWKS de Keycloak, stateless)
- **Utilidades:** Lombok, cifrado AES-256-GCM para credenciales de facturación electrónica

---

## Arquitectura y organización (`com.codevision.pos`)

| Paquete | Responsabilidad |
|---|---|
| `web/controller` | 29 controladores REST bajo `/api/v1/...` y manejo global de errores en `ApiExceptionHandler`. |
| `web/security` | Extracción de identidad autenticada exclusivamente desde JWT (`AuthenticatedActor`). |
| `domain/service` | Servicios transaccionales, cálculos fiscales/promocionales, inventario FEFO, importación XML y facturación electrónica. |
| `domain/service/dto` | Contratos de entrada y salida (Java `record`), desacoplados de las entidades JPA. |
| `domain/repository` | Repositorios Spring Data JPA y bloqueos pesimistas (`PESSIMISTIC_WRITE`) ordenados determinísticamente. |
| `domain/entity` | Entidades JPA por dominio (`catalogo`, `terceros`, `compras`, `inventario`, `ventas`, `caja`, `pagos`, `devoluciones`, `promociones`, `organizacion`, `facturacion`, `analitica`). |
| `domain/client` | Clientes Feign hacia `SpringBootKeyCloack` y servicios externos. |
| `config` y `config/schema` | Seguridad HTTP/JWT, aislamiento multi-tenant (`TenantFilter`, `MultiTenantConnectionProviderImpl`) y OpenAPI. |

---

## Multi-tenancy y seguridad

- **Aislamiento 1 Tenant = 1 Empresa (ADR-014):** cada empresa opera en su propio esquema MySQL (`tenant{N}` o esquema operativo configurado).
- `TenantFilter` extrae y valida con allowlist el claim JWT `schema` emitido por Keycloak en cada petición protegida, aplica `connection.setCatalog(...)` en `MultiTenantConnectionProviderImpl` y restablece el catálogo al liberar la conexión.
- Política de acceso **denegar por defecto** (`.anyRequest().authenticated()`), sin confiar en `usuarioId` o `empresaId` enviados por el cliente sin validar pertenencia.
- **Facturación electrónica (ADR-015):** la venta local y el descuento FEFO se confirman primero atómicamente; la transmisión hacia LaFactura.co se ejecuta fuera de la transacción de BD y sus credenciales API se almacenan cifradas con AES-256-GCM (`POS_FE_ENCRYPTION_KEY`).

---

## Módulos y endpoints REST (`/api/v1`)

| Dominio | Rutas base |
|---|---|
| **Organización y acceso** | `/api/v1/empresas/actual`, `/api/v1/sucursales`, `/api/v1/bodegas`, `/api/v1/usuarios`, `/api/v1/numeraciones` |
| **Catálogo y precios** | `/api/v1/productos`, `/api/v1/productos/{productoId}/precios`, `/api/v1/productos/{productoId}/presentaciones`, `/api/v1/categorias`, `/api/v1/marcas`, `/api/v1/medidas`, `/api/v1/agrupaciones`, `/api/v1/impuestos`, `/api/v1/promociones` |
| **Terceros y homologación XML** | `/api/v1/clientes`, `/api/v1/proveedores` (incl. `/homologaciones-xml`, `/lote`, `/sugerir`) |
| **Compras y CxP** | `/api/v1/compras` (incl. `/importar-xml`, `/contabilizar`, `/anular`), `/api/v1/cuentas-por-pagar`, `/api/v1/pagos-compra`, `/api/v1/devoluciones-compra` |
| **Inventario y transferencias** | `/api/v1/inventario` (stock, movimientos, lotes FEFO, ajustes), `/api/v1/transferencias-inventario` |
| **Ventas, caja y FE** | `/api/v1/ventas` (`/cotizar`, `/checkout`, historial, anulación), `/api/v1/cajas` (sesiones, cierre diario obligatorio, movimientos), `/api/v1/medios-pago`, `/api/v1/pagos-venta`, `/api/v1/devoluciones-venta`, `/api/v1/facturacion-electronica` |
| **Analítica operativa** | `/api/v1/dashboard` |

---

## Migraciones de base de datos (MySQL 8)

Ubicadas en `src/main/resources/db/migration/` (sincronizadas con `../pos-subscription-service/src/main/resources/db/migration/tenant/`):

| Script | Descripción |
|---|---|
| `V1__create_supermarketpos_v2_schema.sql` | Esquema operativo base `SuperV2` (`InnoDB`, `utf8mb4`). |
| `V2__seed_supermarketpos_v2_catalogs.sql` | Catálogos semilla iniciales. |
| `V3__harden_pos_operational_model.sql` | Endurecimiento operacional, restricciones e índices. |
| `V4__electronic_billing_lafactura.sql` | `configuracion_facturacion_electronica` y `documento_electronico` (ADR-015). |
| `V5__xml_supplier_product_learning.sql` | `producto_proveedor_alias` e índice `idx_pp_proveedor_codigo` (ADR-016). |
| `V6__tp_configuracion_facturacion.sql` | Tabla `tp_configuracion` para parametrización técnica de Facturación Electrónica (LaFactura.co). |
| `V7__seed_impuestos_iva_colombia.sql` | Semilla de tarifas de IVA Colombia. |
| `V8__seed_impuestos_saludables_2026.sql` | Semilla de impuestos saludables vigentes 2026. |
| `V9__seed_unidades_medida_estandar.sql` | Unidades de medida estándar. |
| `V10__seed_marcas_colombia.sql` | Catálogo inicial de marcas. |
| `V11__seed_categorias_subcategorias_colombia.sql` | Catálogo inicial de categorías y subcategorías. |
| `V12__productos_compuestos.sql` | Soporte para productos compuestos / combos. |
| `V13__modulo_gastos.sql` | Módulo de gastos operativos (OPEX) y categorías de gasto (ADR-021). |

---

## Variables de entorno

No incluir credenciales reales en `application.yaml` ni en el repositorio; configurarlas mediante variables de entorno:

| Variable | Propósito | Valor local por defecto |
|---|---|---|
| `PROFILE_ACTIVE` | Perfil activo de Spring | `dev` |
| `PERSISTENCE_URL` | URL JDBC de MySQL 8 | `jdbc:mysql://localhost:3306/supermarketpos_v2` |
| `PERSISTENCE_USER` | Usuario de base de datos | *(definir en entorno)* |
| `PERSISTENCE_PASSWORD` | Contraseña de base de datos | *(definir en entorno)* |
| `PERSISTENCE_SCHEMA` | Esquema por defecto | `supermarketpos_v2` |
| `OAUTH2_JWK_SET_URI` | Endpoint JWKS del realm de Keycloak | `http://localhost:8080/realms/spring-boot-supermarket-pos-dev/protocol/openid-connect/certs` |
| `SPRING_KEY_CLOAK` | URL del servicio `SpringBootKeyCloack` | `http://localhost:9072` |
| `ELECTRONIC_BILLING_API_URL` | Endpoint API v3.0 de LaFactura.co | `https://wrk.tas-la.com/facturacion.v30/invoice/` |
| `POS_FE_ENCRYPTION_KEY` | Llave secreta para cifrado AES-256-GCM de claves FE | *(requerida si se usa FE)* |
| `SUBSCRIPTION_SERVICE_URL` | URL interna de `pos-subscription-service` para límites SaaS | `http://subscription-service.backend:8095` |
| `SUBSCRIPTION_LIMITS_ENABLED` | Habilita validación server-side de cupos y bloqueo FE en demo | `true` |

Puerto HTTP por defecto: **`8094`**.

---

## Ejecución local y pruebas

### Requisitos
- **JDK 27**
- **MySQL 8** con esquema inicializado (`V1`–`V13`)
- **Keycloak** (para validación JWT en tiempo de ejecución)

### Comandos

```bash
# Compilar y ejecutar suite completa de pruebas (62 pruebas)
./mvnw test

# Empaquetar JAR ejecutable
./mvnw clean package

# Ejecutar en local (puerto 8094)
./mvnw spring-boot:run
```

> **OpenAPI / Swagger UI (perfil `dev`):** `http://localhost:8094/swagger-ui.html`
