# ADR-009 — Mejoras opcionales (MEJ-01 a MEJ-05)

## MEJ-05 — Navegación lateral agrupada

**Rutas:** no se añaden rutas nuevas.

**Decisión:** se reemplaza el menú horizontal por una barra lateral agrupada, con secciones plegables, opción activa, colapso a solo íconos y panel deslizable en móvil. El estado se guarda en `localStorage` envuelto en `try/catch`.

**Accesibilidad:** `<nav aria-label>`, `aria-expanded`, `aria-current="page"`, foco visible, teclado y `prefers-reduced-motion`.

**Impresión:** se oculta la barra lateral y la superior; el contenido ocupa todo el ancho.

## MEJ-03 — Dashboard por rol

**Ruta:** `GET /` (ya existe).

**Reglas:**
- El dashboard se calcula con consultas agregadas, sin cargar entidades completas ni provocar N+1.
- Las fechas del mes y de los últimos 7 días se calculan con la fecha local del servidor y con un `Clock` inyectable.
- Las gráficas son SVG o CSS propios, sin CDN ni librerías externas.
- Cada gráfica tiene título, descripción accesible y tabla textual alternativa.
- Se respeta `prefers-reduced-motion`.
- El estado vacío amable se muestra cuando no hay datos.
- El Cajero solo ve sus ventas y el stock de producto terminado; nunca insumos, lotes ni costos.

## MEJ-02 — Administración de usuarios y "Mi perfil"

**Rutas congeladas:** `/admin/usuarios` (listado con filtros), `/admin/usuarios/nuevo`, `/admin/usuarios/{id}/editar`, `/admin/usuarios/{id}/estado`, `/admin/usuarios/{id}/activar`, `/admin/usuarios/{id}/desactivar`, `/perfil` y `/perfil/contrasena`.

**Modelo:** `Usuario` se amplía con `debe_cambiar_contrasena` (boolean, no nulo, por defecto false) y `actualizado_en` (LocalDateTime, nullable). La contraseña temporal se genera en el controlador, se muestra una sola vez mediante flash attribute y solo se guarda su hash BCrypt.

**Auditoría:** `USUARIO_CREADO`, `USUARIO_EDITADO`, `USUARIO_ACTIVADO`, `USUARIO_DESACTIVADO` y `CONTRASENA_CAMBIADA`. Nunca se guardan contraseñas ni hashes en el detalle.

**Interceptor:** el forzado de cambio de contraseña se implementa con un `HandlerInterceptor` de Spring MVC, aislado en una sola clase (`ContrasenaTemporalInterceptor`), porque Spring Security no ofrece un punto simple para redirigir tras el login según un atributo del usuario sin tocar el filtro de autenticación. El interceptor permite recursos estáticos, login, logout, recuperación y la propia pantalla de cambio de contraseña.

**Estado:** MEJ-01 implementada; MEJ-02 a MEJ-04 pendientes · **Fecha:** 2026-11-20

## Contexto

Las mejoras opcionales no son historias del docente y no alteran los 37 puntos de los Sprints 1 a 3. Se definen como un paquete separado para no mezclarlas con el backlog académico.

## Decisión

- No se añaden librerías nuevas: las gráficas se harán con SVG o CSS propios.
- Los CSV se exportan en UTF-8 con BOM para que Excel respete las tildes.
- El visor de auditoría es de solo lectura, con filtros y paginación.
- La administración de usuarios amplía la funcionalidad ya existente y mantiene la regla de al menos un Administrador activo.
- "Mi perfil" permite el cambio de contraseña para todos los roles.
- El inventario valorizado se calcula a partir de lotes no vencidos, con costo promedio ponderado.
- Las mejoras se identifican como MEJ-01 a MEJ-04 y REQ-BAK-M01 a M04, sin puntos de sprint.

## Consecuencias

- Las mejoras quedan separadas de los sprints académicos.
- Su implementación futura deberá respetar la arquitectura sin capa `service` y las rutas definidas en `plan.md` §13.