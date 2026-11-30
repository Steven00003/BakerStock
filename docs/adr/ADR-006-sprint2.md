# ADR-006 — Diseño congelado del Sprint 2 (inventario, producción y ajustes)

**Estado:** Propuesta (congelada para el Sprint 2, sin código implementado) · **Fecha:** 2026-11-18

## Contexto

El Sprint 1 dejó congeladas solo las rutas y entidades de acceso, catálogos y consulta. Antes de implementar el Sprint 2 (recepción de compras, producción con FEFO, kardex, conteo físico y retiro de lotes vencidos) era necesario cerrar las rutas, el modelo de datos y las reglas de negocio que faltaban, y resolver los marcadores `[NECESITA ACLARACIÓN]` del guion manual `docs/pruebas-manuales-sprint2.md`. La especificación v1.0 (`spec.md`) define los requisitos y criterios de aceptación del Sprint 2, pero no las rutas ni el detalle de tablas.

## Decisión

### 1. Rutas y permisos

Se congelan las rutas de `plan.md` §11.1. El Comprador gestiona órdenes de compra; el Almacenista registra recepciones, conteos y ajustes; el Panadero registra recetas y producciones; el kardex lo consultan Administrador y Almacenista. Todo rol no autorizado recibe `403` y se registra `ACCESO_DENEGADO`.

### 2. Modelo de datos

Se congelan las entidades de `plan.md` §11.2. Se reutiliza `Lote` existente y se añaden `OrdenCompra`, `DetalleOrdenCompra`, `Receta`, `RecetaInsumo`, `Producto`, `Produccion`, `MovimientoInventario` y `ConteoFisico`.

### 3. Inclusión de `Producto` en el Sprint 2

Aunque la venta (REQ-BAK-010) se implementa en el Sprint 3, `Producto` se incluye ya en el Sprint 2 porque REQ-BAK-003 exige sumar la cantidad obtenida al stock de producto terminado. Esto sigue la decisión D-05 de `spec.md`.

### 4. `Produccion.cantidad_obtenida`

La producción registra la cantidad realmente obtenida (`cantidad_obtenida`), no un número derivado de tandas, para cumplir RN-07 y AC-003.2.

### 5. `MovimientoInventario`

Se conserva `motivo` además de `tipo`, porque REQ-BAK-001 exige registrar el motivo de cada movimiento. La entidad es de solo inserción (RN-06).

### 6. Reglas de negocio

Se aplican RN-02 a RN-07, el cálculo de stock utilizable (lotes no vencidos) y las reglas de recepción, producción, conteo y retiro de vencidos descritas en `plan.md` §11.3.

## Consecuencias

- El guion `docs/pruebas-manuales-sprint2.md` queda actualizado con las rutas definitivas y sin marcadores `[NECESITA ACLARACIÓN]`.
- La matriz de trazabilidad registra el diseño congelado del Sprint 2.
- El Sprint 2 se implementará sobre este diseño; cualquier cambio posterior deberá registrarse como delta en `spec.md` y en este ADR.
- No se añaden dependencias ni se modifica código de producción en esta tarea.
- Durante la implementación de la recepción se ajustó el acceso de lectura de `/compras/{id}` para incluir al Almacenista, porque el botón «Registrar recepción» se muestra desde el detalle de la orden.
- En el conteo físico, el sobrante se aplica al lote vigente con vencimiento más lejano; si no hay lotes vigentes, se rechaza con mensaje claro.
- El retiro de lotes vencidos se ejecuta por el Almacenista (el Administrador solo consulta), en `GET /lotes/vencidos` y `POST /lotes/{id}/retiro`. Un lote que vence hoy no se considera vencido. El movimiento se registra como `AJUSTE` con motivo `RETIRO` y causa `VENCIMIENTO`.