# BakerStock — Plan técnico v1.0

**Estado:** BORRADOR para la Puerta 2 · **Fecha:** 2026-11-13
**Responde al cómo.** Qué construir: `spec.md`. En qué orden: `tasks.md`.

## 1. Arquitectura

Una sola aplicación modular (ADR-001) en capas **sin `service`** (ADR-004):

```
Navegador ⇄ Controlador (MVC + Thymeleaf) ⇄ Repositorio (Spring Data JPA) ⇄ BD
                         │                          ▲
                         └── usa métodos del dominio (entidades con reglas)
Spring Security (filtro) protege las rutas por rol y emite eventos de auditoría
```

| Capa | Paquete (`com.bakerstock`) | Responsabilidad |
|------|----------------------------|-----------------|
| Dominio | `dominio` | Entidades JPA, enums y reglas (`Lote.estaVencido`, `Insumo.stockTotal`, `Insumo.stockUtilizable`) |
| Repositorio | `repositorio` | Interfaces Spring Data; consultas `@Query` (búsqueda, FEFO) |
| Web | `web` | Controladores por módulo, formularios con Bean Validation |
| Seguridad | `seguridad` | `SecurityConfig`, `UserDetailsService`, `@EventListener` de eventos de autenticación y autorización |
| Config | `config` | Perfiles, `DataSeeder` (solo `dev` y `cloud`) |

Las operaciones de varios pasos (Sprint 2) usan `@Transactional` en el método del controlador y bloqueo pesimista sobre los lotes (ADR-003).

## 2. Dependencias (Maven)

| Dependencia | Para qué | Requisito |
|-------------|----------|-----------|
| `spring-boot-starter-web` | MVC | todos |
| `spring-boot-starter-thymeleaf` | Vistas | todos |
| `thymeleaf-extras-springsecurity6` | `sec:authorize` en el menú | REQ-BAK-021 |
| `spring-boot-starter-security` | Autenticación y roles | REQ-BAK-015…021 |
| `spring-boot-starter-data-jpa` | Persistencia | todos |
| `spring-boot-starter-validation` | Validación de formularios | REQ-BAK-023, NFR-BAK-004 |
| `mysql-connector-j` (runtime) | MySQL en `dev`, `cloud` y `test` | ADR-002 |
| `spring-boot-starter-test`, `spring-security-test` | Pruebas | DoD |

Sin Lombok, sin biblioteca de correo y sin migraciones (se usa `ddl-auto=update` en `dev` y `cloud`).

## 3. Perfiles y configuración

| Perfil | Base de datos | Notas |
|--------|---------------|-------|
| `dev` | MySQL local (`bakerstock_db`) con `DB_URL`, `DB_USER`, `DB_PASSWORD` | `ddl-auto=update`; siembra de datos ficticios |
| `cloud` | MySQL en línea con `DB_URL`, `DB_USER`, `DB_PASSWORD` del proveedor elegido | `ddl-auto=update`; siembra solo si la base está vacía |
| `test` | MySQL local, esquema `bakerstock_test` (`DB_TEST_URL`) | `ddl-auto=create-drop`; sin siembra |

Propiedades comunes: `server.servlet.session.timeout=30m`, `spring.jpa.open-in-view=false`, zona horaria `America/Bogota`.

**DataSeeder** (`dev` y `cloud`): crea un usuario por rol con correos `@bakerstock.test`, algunos insumos y lotes de demostración (incluye un lote vencido y uno próximo a vencer). La contraseña viene de `BAKERSTOCK_SEED_PASSWORD`; si falta, se genera una aleatoria y se imprime **una sola vez** en el log.

## 4. Modelo de datos

### Stock total y stock utilizable

- **Stock total:** suma de `cantidad_actual` de todos los lotes del insumo, incluidos los vencidos no retirados.
- **Stock utilizable:** suma de `cantidad_actual` de los lotes no vencidos (RN-04).
- Alertas, conteo físico y producción usan el stock utilizable.
- El detalle del insumo y el kardex muestran ambos valores.

```mermaid
erDiagram
    USUARIO ||--o{ EVENTO_AUDITORIA : genera
    USUARIO ||--o{ TOKEN_RECUPERACION : solicita
    PROVEEDOR ||--o{ LOTE : suministra
    INSUMO ||--o{ LOTE : tiene
    INSUMO ||--o{ RECETA_INSUMO : "se usa en"
    RECETA ||--|{ RECETA_INSUMO : contiene
    PRODUCTO ||--|| RECETA : "se elabora con"
    PRODUCTO ||--o{ PRODUCCION : resulta
    MOVIMIENTO }o--|| USUARIO : registra
```

### Tablas del Sprint 1

**usuario**: `id`, `nombre`, `correo` (UNIQUE, minúsculas), `contrasena_hash`, `rol` (ENUM ADMINISTRADOR, COMPRADOR, ALMACENISTA, PANADERO, CAJERO), `activo`, `creado_en`.

**token_recuperacion**: `id`, `usuario_id` (FK), `token_hash` (SHA-256 del token), `expira_en`, `usado`.

**insumo**: `id`, `nombre` (UNIQUE sin distinguir mayúsculas), `unidad_base` (ENUM G, ML, UNIDAD), `categoria` (ENUM, D-04), `stock_minimo` (DECIMAL(14,3), CHECK ≥ 0), `activo`.

**proveedor**: `id`, `nombre`, `nit` (UNIQUE), `telefono`, `correo`, `direccion`, `activo`.

**lote** (lectura en Sprint 1; se crea en la recepción del Sprint 2): `id`, `insumo_id` (FK), `proveedor_id` (FK, nullable), `numero_lote`, `cantidad_inicial`, `cantidad_actual` (CHECK ≥ 0), `costo_unitario`, `fecha_recepcion`, `fecha_vencimiento`.

**evento_auditoria**: `id`, `fecha_hora`, `usuario_correo` (texto; permite registrar intentos de correos que no existen), `accion` (ENUM: LOGIN_OK, LOGIN_FALLIDO, LOGOUT, ACCESO_DENEGADO, USUARIO_CREADO, USUARIO_DESACTIVADO, USUARIO_ACTIVADO, RECUPERACION_SOLICITADA, CONTRASENA_RESTABLECIDA, INSUMO_CREADO, PROVEEDOR_CREADO), `resultado` (OK, RECHAZADO), `detalle`. **Solo inserción** (sin `UPDATE`/`DELETE`).

### Tablas de Sprints 2 y 3 (resumen, se detallan al empezar cada sprint)

`orden_compra` + `orden_compra_linea`, `receta` + `receta_insumo`, `producto` (D-05), `produccion`, `movimiento` (inmutable; `tipo`, `motivo`, `cantidad`, `usuario`, `fecha_hora`, `lote_id`), `conteo_fisico`, `venta` + `venta_linea`.

## 5. Seguridad y rutas del Sprint 1

Autenticación por formulario (`/login`), sesión HTTP, CSRF activado, contraseñas BCrypt (coste por defecto), `UserDetailsService` sobre `UsuarioRepository`, rol como autoridad `ROLE_<ROL>`. Cuenta desactivada → `DisabledException`, tratada igual que credenciales inválidas en el mensaje.

| Ruta | Método | Roles | Requisito |
|------|--------|-------|-----------|
| `/login`, `/recuperar`, `/restablecer` | GET/POST | público | 015, 016, 018 |
| `/logout` | POST | autenticado | 017 |
| `/` | GET | autenticado | 021 |
| `/admin/usuarios` (+ `/nuevo`, `/{id}/desactivar`, `/{id}/activar`) | GET/POST | ADMINISTRADOR | 019, 020, 028 |
| `/proveedores` | GET | COMPRADOR, ADMINISTRADOR | 024 (D-03) |
| `/proveedores/nuevo` | GET/POST | COMPRADOR | 024 |
| `/insumos`, `/insumos/{id}` | GET | ADMINISTRADOR, COMPRADOR, ALMACENISTA, PANADERO | 025, 026 (D-02) |
| `/insumos/nuevo` | GET/POST | ALMACENISTA | 022, 023 |
| `/acceso-denegado` | GET | autenticado | 008 |

**Auditoría (sin capa service):** un `@EventListener` en `seguridad` escucha `AuthenticationSuccessEvent`, `AbstractAuthenticationFailureEvent`, `LogoutSuccessEvent` y `AuthorizationDeniedEvent` y escribe en `EventoAuditoriaRepository`. Los controladores guardan los eventos de negocio (`USUARIO_CREADO`, `INSUMO_CREADO`…) con el mismo repositorio.

## 6. Vistas (Thymeleaf + Bootstrap)

`fragmentos/menu.html` (menú con `sec:authorize`), `login.html`, `recuperar.html`, `restablecer.html`, `inicio.html`, `admin/usuarios/{lista,form}.html`, `proveedores/{lista,form}.html`, `insumos/{lista,detalle,form}.html`, `error/403.html`.

## 7. Estrategia de pruebas

| Tipo | Herramienta | Qué cubre |
|------|-------------|-----------|
| Dominio | JUnit 5 | `Lote.estaVencido`, `Insumo.stockTotal`, `Insumo.stockUtilizable` (AC-026.x) |
| Repositorio | `@DataJpaTest` (MySQL de pruebas) | Búsqueda sin mayúsculas, unicidad, orden FEFO |
| Web y seguridad | `@SpringBootTest` + `MockMvc` + `@WithMockUser`/`spring-security-test` | AC-008, 015…028 |
| Configuración | `@SpringBootTest` | AC-N003.1 |

Cada prueba lleva el ID del criterio en `@DisplayName` (por ejemplo `@DisplayName("AC-016.1 contraseña incorrecta")`) y se registra en `docs/trazabilidad.md`.

## 8. Despliegue

`Dockerfile` en dos etapas (Maven build → JRE 21), perfil `cloud`, puerto desde `PORT`. Render no ofrece MySQL: la aplicación se despliega allí y se conecta a un MySQL en línea de otro proveedor mediante variables de entorno (ADR-005). El despliegue espera a tener esa base.

## 9. Decisiones (ADR)

| ADR | Decisión | Estado |
|-----|----------|--------|
| ADR-001 | Aplicación única modular | Propuesta |
| ADR-002 | Base de datos relacional | Propuesta |
| ADR-003 | Stock no negativo con transacciones, bloqueo y restricción | Propuesta |
| ADR-004 | Sin capa service | Propuesta (D-07) |
| ADR-005 | Perfiles de base de datos y despliegue en Render | Propuesta (D-06) |
| ADR-011 | Decisiones del delta CR-002 (dinero, compras, productos sin precio, conteos y mensajes) | Propuesta; aprobación pendiente |
| ADR-012 | Decisiones de las mejoras MEJ-06 a MEJ-10 | Propuesta; aprobación pendiente |

## 10. Riesgos del Sprint 1

| Riesgo | Mitigación |
|--------|------------|
| SpecFall | La especificación se cierra en 2 días; el esqueleto Spring y el login arrancan antes de la Puerta 2 en paralelo |
| Reglas de acceso inconsistentes | Una sola configuración de rutas en `SecurityConfig` y pruebas por rol (AC-008, AC-021) |
| Datos de demostración con contraseñas débiles | Contraseña por variable de entorno o aleatoria impresa una vez |
| Las pruebas dependen de un MySQL local activo | README con el paso de crear `bakerstock_test`; si molesta, se evalúa Testcontainers con el PO (dependencia nueva) |
| Plazo: el Sprint 1 termina el 17 de noviembre | Calendario sugerido en `tasks.md`; los HU-06, 07 y 08 son los primeros candidatos a pasar al Sprint 2 si se acaba el tiempo (decisión con el PO en la Review) |

## 11b. Motivos de `MovimientoInventario`

`MovimientoInventario.motivo` es un texto libre, no un enum. El código usa, al menos, los siguientes valores:

| Motivo | Tipo asociado | Significado |
|---|---|---|
| `RECEPCION` | `ENTRADA` | Recepción de una orden de compra; crea/suma un lote. |
| `PRODUCCION` | `SALIDA` | Descuento de insumos por FEFO al registrar una producción. |
| `CONTEO` | `AJUSTE` | Ajuste generado por un conteo físico con diferencia. |
| `RETIRO` | `AJUSTE` | Retiro de un lote vencido; la causa se registra en `referencia` como `CAUSA:VENCIMIENTO`. |
| `SALDO_INICIAL` | `ENTRADA` | Saldo inicial sembrado por `DataSeeder` para cada lote de ejemplo. |
| `CORRECCION` | `AJUSTE` o `ENTRADA`/`SALIDA` | Movimiento contrario que corrige un movimiento previo (RN-06). |

Los valores se amplían cuando una HU lo requiere. La inmutabilidad se garantiza en la entidad y en la base de datos (solo inserción).

## 11. Diseño congelado del Sprint 2 (sin código)

Las rutas, entidades y reglas de este apartado quedan congeladas para el Sprint 2. No se implementan en esta tarea. La decisión se registra en `docs/adr/ADR-006-sprint2.md` y el guion manual es `docs/pruebas-manuales-sprint2.md`.

### 11.1 Rutas y permisos del Sprint 2

| Ruta | Método | Roles | Requisito |
|------|--------|-------|-----------|
| `/compras` | GET | COMPRADOR, ADMINISTRADOR | REQ-BAK-002 (consulta) |
| `/compras/nueva` | GET/POST | COMPRADOR | REQ-BAK-002 |
| `/compras/{id}` | GET | COMPRADOR, ADMINISTRADOR, ALMACENISTA | REQ-BAK-002 |
| `/compras/{id}/recepcion` | GET/POST | ALMACENISTA | REQ-BAK-002 |
| `/recetas` | GET | PANADERO, ADMINISTRADOR | REQ-BAK-003 |
| `/recetas/nueva` | GET/POST | PANADERO | REQ-BAK-003 |
| `/produccion/nueva` | GET/POST | PANADERO | REQ-BAK-003, REQ-BAK-004, REQ-BAK-005 |
| `/produccion` | GET | PANADERO, ADMINISTRADOR | REQ-BAK-003 |
| `/insumos/{id}/kardex` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-009 |
| `/inventario/conteos` | GET | ALMACENISTA, ADMINISTRADOR | REQ-BAK-012 |
| `/inventario/conteos/nuevo` | GET/POST | ALMACENISTA | REQ-BAK-012, REQ-BAK-013 |
| `/lotes/vencidos` | GET | ALMACENISTA, ADMINISTRADOR | REQ-BAK-013 |
| `/lotes/{id}/retiro` | POST | ALMACENISTA | REQ-BAK-013 |

Todo rol no listado recibe `403` y se registra `ACCESO_DENEGADO` (REQ-BAK-008). Un visitante sin sesión se redirige a `/login`.

### 11.2 Modelo de datos del Sprint 2

- **orden_compra**: `id`, `proveedor_id` (FK), `fecha`, `estado` (`PENDIENTE`, `RECIBIDA`), `creada_por` (FK usuario).
- **detalle_orden_compra**: `id`, `orden_compra_id` (FK), `insumo_id` (FK), `cantidad` (DECIMAL(14,3)), `costo_unitario` (DECIMAL(14,3)).
- **lote** (ya existente): se crea en la recepción con `insumo_id`, `proveedor_id`, `numero_lote`, `cantidad_inicial`, `cantidad_actual`, `costo_unitario`, `fecha_recepcion`, `fecha_vencimiento`.
- **receta**: `id`, `nombre`, `rendimiento` (DECIMAL(14,3)), `unidad_rendimiento`.
- **receta_insumo**: `id`, `receta_id` (FK), `insumo_id` (FK), `cantidad` (DECIMAL(14,3)).
- **producto** (D-05): `id`, `nombre`, `precio_venta` (DECIMAL(14,3)), `stock` (DECIMAL(14,3)), `receta_id` (FK UNIQUE, relación 1:1).
- **produccion**: `id`, `receta_id` (FK), `cantidad_obtenida` (DECIMAL(14,3)), `fecha`, `usuario_id` (FK).
- **movimiento_inventario**: `id`, `insumo_id` (FK), `lote_id` (FK, nullable), `tipo` (`ENTRADA`, `SALIDA`, `AJUSTE`), `motivo` (`RECEPCION`, `PRODUCCION`, `CONTEO`, `VENCIMIENTO`, `CORRECCION`), `cantidad` (DECIMAL(14,3)), `saldo_resultante` (DECIMAL(14,3)), `fecha`, `referencia`, `usuario_id` (FK). Solo inserción.
- **conteo_fisico**: `id`, `insumo_id` (FK), `cantidad_sistema` (DECIMAL(14,3)), `cantidad_contada` (DECIMAL(14,3)), `diferencia` (DECIMAL(14,3)), `causa`, `fecha`, `usuario_id` (FK).

### 11.3 Reglas aplicables

- RN-02: las salidas de producción consumen por FEFO entre lotes vigentes.
- RN-03: el stock de insumo y de producto nunca queda negativo.
- RN-04: un lote vencido se excluye de producción y se retira con ajuste y causa.
- RN-05: todo ajuste exige causa.
- RN-06: los movimientos son inmutables; las correcciones crean movimientos contrarios.
- RN-07: la receta define el rendimiento; la producción registra la cantidad realmente obtenida (`cantidad_obtenida`), no un valor derivado.
- El stock utilizable de un insumo es la suma de `cantidad_actual` de los lotes no vencidos.
- La recepción suma la cantidad recibida al stock del insumo y registra un movimiento `ENTRADA` / `RECEPCION`.
- La producción descuenta los insumos de la receta aplicando FEFO y suma `cantidad_obtenida` al stock del producto vinculado a la receta.
- El conteo físico genera un `AJUSTE` solo si hay diferencia; si la diferencia es cero no se crea movimiento.

### 11.4 Ajustes a la propuesta original

- Se incluye `Producto` (D-05) aunque la venta (REQ-BAK-010) se implementa en el Sprint 3, porque la producción debe sumar stock de producto terminado (REQ-BAK-003).
- `Produccion` usa `cantidad_obtenida` en lugar de `tandas` para cumplir RN-07 y AC-003.2.
- `MovimientoInventario` conserva `motivo` además de `tipo`, porque la especificación exige el motivo de cada movimiento (REQ-BAK-001).

## 12. Diseño congelado del Sprint 3 (sin código)

Las rutas, entidades y reglas de este apartado quedan congeladas para el Sprint 3. No se implementan en esta tarea. La decisión se registra en `docs/adr/ADR-008-decisiones-sprint3.md`.

### 12.1 Rutas y permisos del Sprint 3

| Ruta | Método | Roles | Requisito |
|------|--------|-------|-----------|
| `/productos` | GET | ADMINISTRADOR, PANADERO, CAJERO | REQ-BAK-010 (consulta de stock de producto terminado) |
| `/productos/{id}/precio` | GET/POST | ADMINISTRADOR | D-09 |
| `/ventas` | GET | CAJERO, ADMINISTRADOR | REQ-BAK-010 |
| `/ventas/nueva` | GET/POST | CAJERO | REQ-BAK-010, REQ-BAK-014 |
| `/ventas/{id}` | GET | CAJERO, ADMINISTRADOR | REQ-BAK-010 |
| `/ventas/pendientes` | GET | ADMINISTRADOR | REQ-BAK-014 |
| `/ventas/{id}/autorizacion` | POST | ADMINISTRADOR | REQ-BAK-014 |
| `/alertas` | GET | Todos los roles | REQ-BAK-006, REQ-BAK-007 |
| `/produccion` | GET | ADMINISTRADOR, PANADERO | REQ-BAK-011 (costo visible) |
| `/produccion/{id}` | GET | ADMINISTRADOR, PANADERO | REQ-BAK-011 (costo visible) |

Todo rol no listado recibe `403` y se registra `ACCESO_DENEGADO` (REQ-BAK-008). Un visitante sin sesión se redirige a `/login`.

### 12.2 Modelo de datos del Sprint 3

- **producto** (ya existe): `id`, `nombre`, `precio_venta` (DECIMAL(14,3)), `stock` (DECIMAL(14,3), CHECK >= 0), `receta_id` (FK UNIQUE, 1:1). La validación `precio_venta > 0` se hace en el controlador; no hay restricción `CHECK` en la base de datos.
- **venta**: `id`, `fecha`, `cajero_id` (FK usuario), `estado` (`REGISTRADA`, `PENDIENTE_AUTORIZACION`, `RECHAZADA`), `descuento_porcentaje` (DECIMAL(5,2)), `total` (DECIMAL(14,3)).
- **venta_linea**: `id`, `venta_id` (FK), `producto_id` (FK), `cantidad` (DECIMAL(14,3), CHECK > 0), `precio_unitario` (DECIMAL(14,3), copiado del producto al vender), `subtotal` (DECIMAL(14,3)).
- **produccion** (ya existe): se amplía con `costo_total` (DECIMAL(14,3)) y `costo_unitario` (DECIMAL(14,3)). Las producciones anteriores sin costo se muestran con un guion.

### 12.3 Reglas aplicables

- RN-03: el stock de producto terminado nunca queda negativo.
- RN-08: un descuento mayor al 10 % requiere autorización del Administrador; hasta el 10 % inclusive se registra directo; 0 % permitido; 100 % o más se rechaza.
- Una venta `PENDIENTE_AUTORIZACION` no descuenta stock.
- Si se autoriza una venta y ya no hay stock suficiente, se rechaza con `STOCK_INSUFICIENTE`.
- Si no alcanza el stock para una venta directa, se rechaza con `STOCK_INSUFICIENTE` sin cambiar nada (transacción atómica).
- El stock de producto se descuenta al registrar o autorizar la venta; la `VentaLinea` conserva el `precio_unitario` copiado del producto.
- Las alertas no son entidad: se calculan. Stock bajo si `stockTotal() <= stock_minimo`, solo con lotes no vencidos (RN-04). Por vencer si faltan 3 días o menos, hoy incluido; los ya vencidos no entran.
- Alertas del Cajero: solo productos terminados con stock 0 o menor o igual a 5 unidades (constante configurable); sin insumos ni lotes.
- Costo de producción: `costo_total = suma(cantidad consumida × costo_unitario del lote)` calculado al producir; `costo_unitario = costo_total ÷ cantidad_obtenida`. Con AC-011.1 debe dar 400 COP.
- El precio de venta lo fija el Administrador; con precio 0 el producto no se puede vender.

### 12.4 Ajustes a la propuesta original

- `Venta` y `VentaLinea` se añaden para Sprint 3, junto con el estado de autorización de descuentos.
- `Produccion` se amplía con costos; las producciones anteriores sin costo se muestran con un guion.
- Las alertas se calculan, no se persisten.
## 13. Mejoras (extras) — sin puntos de sprint

Estas mejoras son opcionales y no alteran los 37 puntos de los Sprints 1 a 3.

### 13.1 Lo que ya existe

- Gestión de usuarios: `UsuarioAdminController` en `/admin/usuarios`, con listado, alta, desactivación y activación.
- Seguridad por rol y auditoría: `EventoAuditoria`, `EventoAuditoriaRepository` y listeners de Spring Security.
- Recuperación de contraseña: `RecuperacionController`, `TokenRecuperacion`, `/recuperar` y `/restablecer`.
- Página de inicio por rol: `AccesoController` e `inicio.html`.
- Roles, menú por rol y rutas protegidas en `SecurityConfig`.

### 13.2 Rutas y permisos de las mejoras

| Ruta | Método | Roles | Requisito |
|------|--------|-------|-----------|
| `/auditoria` | GET | ADMINISTRADOR | REQ-BAK-M01 |
| `/admin/usuarios` | GET | ADMINISTRADOR | Ya existe; MEJ-02 lo amplía |
| `/admin/usuarios/nuevo` | GET/POST | ADMINISTRADOR | Ya existe; MEJ-02 lo amplía |
| `/admin/usuarios/{id}/editar` | GET/POST | ADMINISTRADOR | MEJ-02 |
| `/admin/usuarios/{id}/activar` | POST | ADMINISTRADOR | Ya existe |
| `/admin/usuarios/{id}/desactivar` | POST | ADMINISTRADOR | Ya existe |
| `/perfil` | GET/POST | Todos los roles | MEJ-02 |
| `/` | GET | Todos los roles | MEJ-03 |
| `/inventario/valorizado` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-M04 |
| `/inventario/valorizado.csv` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-M04 |
| `/insumos/{id}/kardex.csv` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-M04 |
| `/compras.csv` | GET | COMPRADOR, ADMINISTRADOR | REQ-BAK-M04 |
| `/ventas.csv` | GET | CAJERO, ADMINISTRADOR | REQ-BAK-M04 |

### 13.3 Modelo de datos de las mejoras

- No se añaden entidades nuevas para MEJ-01 ni MEJ-03.
- MEJ-02 amplía `Usuario` con `debe_cambiar_contrasena`, `contrasena_temporal` (opcional) y `actualizado_en`.
- MEJ-04 no añade entidad; calcula costo promedio ponderado y valor total a partir de `Lote`, `Insumo` y `MovimientoInventario`.
- Las exportaciones CSV se generan en memoria y se descargan como archivo.

### 13.4 Reglas aplicables

- RN-06: la auditoría es de solo lectura y no se edita ni borra.
- La contraseña inicial temporal obliga a cambiarla en el primer ingreso.
- Siempre debe quedar al menos un Administrador activo.
- El Cajero no ve insumos, lotes ni costos en el dashboard.
- El inventario valorizado usa stock utilizable y costo promedio ponderado de lotes no vencidos.
- Los CSV se generan en UTF-8 con BOM.
## 14. Mejora MEJ-02 — Administración de usuarios y "Mi perfil" (sin código)

### 14.1 Rutas y permisos

| Ruta | Método | Roles | Descripción |
|------|--------|-------|-------------|
| `/admin/usuarios` | GET | ADMINISTRADOR | Listado con filtros por rol, estado y búsqueda |
| `/admin/usuarios/nuevo` | GET/POST | ADMINISTRADOR | Alta con contraseña temporal |
| `/admin/usuarios/{id}/editar` | GET/POST | ADMINISTRADOR | Edición de nombre y rol |
| `/admin/usuarios/{id}/estado` | POST | ADMINISTRADOR | Activar o desactivar |
| `/admin/usuarios/{id}/activar` | POST | ADMINISTRADOR | Activar (compatibilidad) |
| `/admin/usuarios/{id}/desactivar` | POST | ADMINISTRADOR | Desactivar (compatibilidad) |
| `/perfil` | GET | Todos los roles | Perfil de solo lectura |
| `/perfil/contrasena` | GET/POST | Todos los roles | Cambio de contraseña |

### 14.2 Modelo

- `Usuario` se amplía con `debe_cambiar_contrasena` (boolean, no nulo, por defecto false) y `actualizado_en` (LocalDateTime, nullable).
- La contraseña temporal se genera en el controlador y solo se muestra una vez; no se guarda en texto plano.

### 14.3 Auditoría

- `USUARIO_CREADO`, `USUARIO_EDITADO`, `USUARIO_ACTIVADO`, `USUARIO_DESACTIVADO` y `CONTRASENA_CAMBIADA`.
- Nunca se guardan contraseñas ni hashes en el detalle.

### 14.4 Forzado de cambio de contraseña

- Se implementa con un `HandlerInterceptor` de Spring MVC, aislado en una sola clase.
- Permite recursos estáticos, login, logout, recuperación y la pantalla de cambio de contraseña.
## 15. Mejora MEJ-03 — Dashboard por rol (sin código)

### 15.1 Rutas y permisos

- `GET /` (ya existe): muestra el dashboard según el rol autenticado.
- No se añaden rutas nuevas.

### 15.2 Modelo de datos

- No se añaden entidades nuevas.
- Los indicadores se calculan con consultas agregadas (`COUNT`, `SUM`, `GROUP BY`) sobre `Insumo`, `Lote`, `OrdenCompra`, `Receta`, `Produccion`, `Producto` y `Venta`.

### 15.3 Reglas aplicables

- El Administrador ve valor del inventario, insumos con stock bajo, lotes por vencer, producciones del mes, ventas del mes (cantidad y total, solo `REGISTRADA`) y ventas pendientes.
- El Comprador ve órdenes pendientes y recibidas, e insumos con stock bajo.
- El Almacenista ve lotes por vencer, lotes vencidos por retirar, conteos del mes y valor del inventario.
- El Panadero ve producciones del mes, costo por unidad de la última producción y stock de productos terminados.
- El Cajero ve solo sus ventas del día y del mes y el stock de producto terminado; nunca insumos, lotes ni costos.
- Las fechas del mes y de los últimos 7 días se calculan con la fecha local del servidor y con un `Clock` inyectable.
- Las gráficas son SVG o CSS propios, sin CDN ni librerías externas.
- Cada gráfica tiene título, descripción accesible y tabla textual alternativa.
- Se respeta `prefers-reduced-motion`.
- El estado vacío amable se muestra cuando no hay datos.
- Las tarjetas de alertas y el resumen existentes se integran en el nuevo diseño.

### 15.4 Consultas agregadas

- Valor del inventario: suma de stock utilizable × costo promedio ponderado de lotes no vencidos.
- Stock bajo: insumos con stock utilizable <= stock mínimo.
- Lotes por vencer: lotes con vencimiento en 3 días o menos y cantidad > 0.
- Lotes vencidos por retirar: lotes vencidos con cantidad > 0.
- Producciones del mes: `COUNT` y `SUM(cantidad_obtenida)` de `Produccion` del mes actual.
- Ventas del mes: `COUNT` y `SUM(total)` de `Venta` en estado `REGISTRADA` del mes actual.
- Ventas pendientes: `COUNT` de `Venta` en estado `PENDIENTE_AUTORIZACION`.
- Ventas por día de los últimos 7 días: `GROUP BY fecha`.
- Unidades obtenidas por receta en el mes: `GROUP BY receta`.

## 13. Mejoras (extras) — sin puntos de sprint
## 16. Mejora MEJ-05 — Navegación lateral agrupada (sin código)

### 16.1 Estructura

- Barra lateral izquierda con logo, secciones plegables y opción activa.
- Barra superior delgada con título, campana, tema y menú de usuario.
- En pantallas pequeñas se convierte en panel deslizable con capa oscura.

### 16.2 Reglas

- Cada rol ve únicamente las secciones y opciones que ya tiene.
- Una sección sin opciones visibles no se muestra.
- El Cajero no ve insumos, lotes, costos ni su nombre en ningún enlace.
- El estado de colapso y de secciones abiertas se guarda en `localStorage`.
- Se respeta `prefers-reduced-motion`.
- En impresión se oculta la barra lateral y la superior.

## 17. Delta CR-002 — ajustes de la validación cruzada (sin código)

**Estado:** propuesta de diseño; **Aprobación del PO: [pendiente de registrar fecha y evidencia]**. No se implementa hasta cerrar la Puerta del delta. El detalle de impacto, tareas y pruebas está en `docs/cambios/CR-002-delta.md`.

### 17.1 Rutas y permisos del delta

| Ruta | Método | Roles | Requisito | Cambio |
|------|--------|-------|-----------|--------|
| `/productos/{id}/precio` | GET/POST | ADMINISTRADOR | REQ-BAK-M11, M13 | Valida precio entero > 0 |
| `/ventas/nueva` | GET/POST | CAJERO | REQ-BAK-M11, M13 | Lista productos sin precio como no disponibles; total entero |
| `/compras` | GET | COMPRADOR, ADMINISTRADOR, ALMACENISTA | REQ-BAK-M12 | Muestra estado de autorización y contadores por rol |
| `/compras/por-autorizar` | GET | ADMINISTRADOR | REQ-BAK-M12 | Bandeja de órdenes por autorizar |
| `/compras/{id}/autorizacion` | POST | ADMINISTRADOR | REQ-BAK-M12 | Decisión AUTORIZAR o RECHAZAR con motivo |
| `/compras/{id}/recepcion` | GET/POST | ALMACENISTA | REQ-BAK-M12 | Solo para órdenes `AUTORIZADA` |
| `/produccion/nueva` | GET/POST | PANADERO | REQ-BAK-M13 | Aviso si el producto no tiene precio |
| `/alertas` | GET | ADMINISTRADOR | REQ-BAK-M13 | Incluye «Productos con stock y sin precio» |
| `/inventario/conteos/{id}` | GET | ALMACENISTA, ADMINISTRADOR | REQ-BAK-M14 | Detalle del conteo y sus movimientos |
| `/inventario/conteos/nuevo` | GET/POST | ALMACENISTA | REQ-BAK-M14 | Causas nuevas sin VENCIMIENTO |

Todo rol no listado recibe `403` y se registra `ACCESO_DENEGADO` (REQ-BAK-008). No se añaden rutas para REQ-BAK-M15: es un cambio transversal de vistas y mensajes.

### 17.2 Modelo de datos y reglas del delta

- **Producto.precio_venta:** entero (DECIMAL(14,0) o equivalente) mayor que 0. El precio 0 sigue representando «sin precio» para el aviso de M13.
- **Venta.total:** entero (DECIMAL(14,0)); se calcula como `sum(subtotal) × (1 − descuento/100)` y se redondea HALF_UP a pesos. `VentaLinea.precio_unitario` es entero; el subtotal interno conserva precisión para el cálculo.
- **OrdenCompra:** se amplía `EstadoOrdenCompra` con `PENDIENTE_AUTORIZACION`, `AUTORIZADA`, `RECHAZADA` y `RECIBIDA`. Se guardan `monto_total` (BigDecimal 2 decimales), `decidida_por`, `fecha_decision` y `motivo_rechazo`.
- **Producto sin precio:** no se añaden campos; se consulta `precioVenta == 0` y `stock > 0` para la alerta y para la lista de no disponibles.
- **ConteoFisico:** la causa sigue siendo texto para no romper históricos; el formulario solo ofrece MERMA, ERROR_DE_CONTEO, DANO y OTRA y el controlador rechaza VENCIMIENTO en registros nuevos.
- **Mensajes:** los códigos de negocio se conservan en `EventoAuditoria` y en las pruebas; las vistas reciben mensajes en español construidos desde Bean Validation o desde el controlador.
- **Menú:** una sección con una sola opción visible se renderiza como enlace directo; los contadores se calculan con consultas `COUNT` por rol.

### 17.3 Pruebas y documentación afectadas

| Requisito | Pruebas nuevas o ajustadas | Documentos |
|---|---|---|
| REQ-BAK-M11 | `DineroPesosTest`, ajustes a `ProductoPrecioTest`, `VentaRegistroTest`, `VentaDescuentoTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md` |
| REQ-BAK-M12 | `OrdenCompraAutorizacionTest`, ajustes a `OrdenCompraRegistroTest`, `RecepcionCompraTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, ADR-011 |
| REQ-BAK-M13 | `ProductoSinPrecioTest`, ajustes a `VentaRegistroTest`, `AlertasTest`, `ProduccionTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md` |
| REQ-BAK-M14 | `ConteoDetalleTest`, ajustes a `ConteoFisicoTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md` |
| REQ-BAK-M15 | `MensajesErrorTest`, `MenuSeccionUnicaTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md` |

### 17.4 Impacto en lo ya construido

- Cambian validaciones de precio y cálculo de total en productos/ventas.
- Cambia el ciclo de vida de las órdenes de compra y la recepción.
- Cambian el formulario de venta, producción, alertas, conteos y el menú.
- Las pruebas existentes de esos módulos deberán actualizarse; no se eliminan criterios anteriores.
- No se añaden dependencias ni capa `service`.

## 18. Mejoras MEJ-06 a MEJ-10 (extras; MEJ-06 implementada)

**Estado:** propuesta documental; **Aprobación del PO: [pendiente de registrar fecha y evidencia]**. No alteran los 37 puntos de los Sprints 1 a 3. Todas son de solo lectura y no cambian stock ni datos, salvo la preparación de una orden sugerida, que no se guarda hasta confirmar el flujo normal de compras de la HU de órdenes.

### 18.1 Rutas y permisos

| Ruta | Método | Roles | Requisito |
|------|--------|-------|-----------|
| `/compras/sugerida` | GET | COMPRADOR, ADMINISTRADOR | REQ-BAK-M06 |
| `/compras/nueva` | GET/POST | COMPRADOR | REQ-BAK-M06 (reutiliza el flujo existente; la precarga no guarda) |
| `/insumos`, `/insumos/{id}`, `/alertas` | GET | ADMINISTRADOR, COMPRADOR, ALMACENISTA, PANADERO | REQ-BAK-M07 (cobertura; el Cajero no la ve) |
| `/` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-M07 (pérdidas por vencimiento) |
| `/lotes/{id}/trazabilidad` | GET | ADMINISTRADOR, ALMACENISTA | REQ-BAK-M08 |
| `/lotes/calendario` | GET | ADMINISTRADOR, ALMACENISTA, COMPRADOR | REQ-BAK-M09 |
| `/buscar` | GET | Todos los roles autenticados; insumos solo ADMINISTRADOR, COMPRADOR, ALMACENISTA y PANADERO | REQ-BAK-M10 |
| `/ventas/{id}/ticket` | GET | CAJERO (solo ventas propias), ADMINISTRADOR (todas) | REQ-BAK-M10 |

Todo rol no listado recibe `403` y se registra `ACCESO_DENEGADO` (REQ-BAK-008). El Cajero no ve insumos, lotes ni costos en la búsqueda rápida.

### 18.1.1 MEJ-06 — Compra sugerida

- **Propiedad:** `bakerstock.compras.factor-objetivo=2` en `application.properties`; se inyecta con `@Value` en `CompraSugeridaController`.
- **Candidatos:** reutiliza `AlertaController.esStockBajo(insumo, hoy)` (RN-04, stock utilizable ≤ mínimo) y excluye `stockMinimo <= 0` e insumos inactivos.
- **Cantidad:** `mínimo × factor − stock utilizable`, con `BigDecimal` y `RoundingMode.CEILING` al entero.
- **Proveedor y costo:** del lote más reciente por `fechaRecepcion DESC, id DESC`, obtenido en una sola consulta con proveedor precargado; sin lotes, grupo «Sin proveedor» y sin costo.
- **Bloqueo:** órdenes `PENDIENTE_AUTORIZACION` y `AUTORIZADA` marcan «Ya hay una orden en curso (#N)» y excluyen el insumo; `RECHAZADA` y `RECIBIDA` no cuentan.
- **Vista:** tarjetas por proveedor con chips de urgencia (`chip--rojo` para stock 0), tablas y totales estimados con `Dinero.pesos`.
- **Precarga:** «Preparar orden» construye `/compras/nueva?proveedorId=…&insumoId=…&cantidad=…&costoUnitario=…` (parámetros repetidos por línea); `OrdenCompraController.nuevo` los enlaza al formulario sin guardar ni auditar.
- **Enlaces:** menú de Comprador y Administrador, dashboard del Comprador y página `/alertas` solo para esos dos roles.
- **Sin N+1:** `findAllByOrderByNombreAsc()` con `@EntityGraph("lotes")`, consulta agregada de últimos lotes y consulta agregada de órdenes en curso.

### 18.2 Modelo y consultas

- No se añaden entidades nuevas.
- **Compra sugerida:** se calcula desde `Insumo`, `Lote` y `OrdenCompra`. El proveedor y el costo sugeridos salen del lote más reciente del insumo; sin lotes, quedan vacíos. La orden se crea solo con el POST normal de `/compras/nueva`.
- **Cobertura:** stock utilizable ÷ (suma de `MovimientoInventario.cantidad` con tipo `SALIDA` y motivo `PRODUCCION` de los últimos 30 días ÷ 30). Se excluyen ajustes y retiros.
- **Pérdidas por vencimiento:** suma de `cantidad × costoUnitario` de los movimientos de retiro con causa `VENCIMIENTO` del mes actual, usando el `Clock` de `America/Bogota`; se cuenta la cantidad de lotes distintos.
- **Trazabilidad:** se construye con los movimientos del lote y la orden de compra de la recepción; no se persiste una vista nueva.
- **Calendario:** consulta de lotes con `cantidadActual > 0` y vencimiento dentro del mes; la cuadrícula y los chips se generan en Thymeleaf/CSS.
- **Búsqueda y ticket:** no añaden tablas; reutilizan `InsumoRepository` y los datos de `Venta`.

### 18.3 Reglas aplicables

- Las cinco mejoras son de solo lectura; no descuentan stock ni crean movimientos.
- La compra sugerida no guarda nada hasta que el Comprador confirma el formulario normal de compras.
- La cobertura y las pérdidas usan consultas agregadas, sin N+1.
- El Cajero nunca ve insumos, lotes, coberturas ni costos.
- Las fechas y el mes actual se calculan con el `Clock` inyectado (`America/Bogota`).
- La búsqueda rápida y el calendario respetan el rol y no usan librerías externas.
- El ticket de venta es imprimible en 80 mm y solo para Cajero (sus ventas) y Administrador (todas).
- Se respeta `prefers-reduced-motion` en transiciones y contadores.

### 18.4 Pruebas y documentación afectadas

| Requisito | Pruebas nuevas o ajustadas | Documentos |
|---|---|---|
| REQ-BAK-M06 | `CompraSugeridaTest`; ajustes a `OrdenCompraRegistroTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, `pruebas-manuales-mejoras.md` |
| REQ-BAK-M07 | `CoberturaStockTest`, `PerdidasVencimientoTest`; ajustes a `DashboardTest`, `AlertasTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, `pruebas-manuales-mejoras.md` |
| REQ-BAK-M08 | `TrazabilidadLoteTest`; ajustes a `InsumoKardexTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, `pruebas-manuales-mejoras.md` |
| REQ-BAK-M09 | `CalendarioVencimientosTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, `pruebas-manuales-mejoras.md` |
| REQ-BAK-M10 | `PulidoInteraccionTest`, `TicketVentaTest`, `BusquedaRapidaTest` | `spec.md`, `plan.md`, `tasks.md`, `trazabilidad.md`, `pruebas-manuales-mejoras.md` |

### 18.5 Impacto

- Se añaden rutas de solo lectura y una vista de ticket.
- Se agregan consultas agregadas y un helper de búsqueda; no se crea capa `service`.
- Se tocan plantillas de insumos, alertas, dashboard, detalle de venta y menú.
- Las pruebas existentes de esos módulos deben seguir en verde; no se elimina ningún criterio anterior.

### 18.6 ADR

Las decisiones se registran en `docs/adr/ADR-012-mejoras-06-10.md`. El identificador ADR-011 ya está ocupado por CR-002; por eso no se reutiliza.
