# ADR-008 — Decisiones del equipo para el Sprint 3

**Estado:** Aceptado (decisiones firmes del equipo) · **Fecha:** 2026-11-19

## Contexto

El docente dejó libertad al equipo para cerrar tres decisiones del Sprint 3 que aparecían como pendientes o reservadas: el umbral de descuento que requiere autorización (CR-001 / RN-08), el alcance de las alertas para el Cajero y la fijación del precio de venta del producto. Estas decisiones sustituyen cualquier mención de puntos pendientes de confirmar con el docente y se consideran firmes para el diseño del Sprint 3.

## Decisión

### 1. Descuentos en ventas (CR-001 / RN-08)

- Un descuento mayor al 10 % del valor de la venta requiere autorización del Administrador.
- Un descuento de hasta el 10 % inclusive se registra directamente.
- Un descuento del 0 % está permitido.
- Un descuento del 100 % o más se rechaza.

### 2. Alertas para el Cajero

- El Cajero no ve insumos ni lotes.
- Sus alertas se limitan a productos terminados con stock 0 o menor o igual a 5 unidades.
- El umbral de 5 unidades se define como una constante configurable.

### 3. Precio de venta del producto

- El precio de venta del `Producto` lo fija el Administrador.
- Un producto con precio de venta 0 no se puede vender.

## Justificación

- El umbral del 10 % mantiene un control simple y auditable sobre descuentos excepcionales sin bloquear las ventas habituales.
- Limitar las alertas del Cajero a productos terminados con stock crítico evita exponer información de insumos y lotes a un rol de mostrador.
- Dejar el precio en 0 como valor inicial evita vender productos sin precio definido y obliga a que el Administrador cierre ese dato antes de la venta.

## Consecuencias

- La venta (REQ-BAK-010), las alertas (REQ-BAK-006, REQ-BAK-007) y el costo de producción (REQ-BAK-011) se diseñarán con estas reglas.
- CR-001 (REQ-BAK-014) y RN-08 quedan definidos por estas decisiones, sin depender de una confirmación posterior del docente.
- El Sprint 3 deberá implementar la autorización de descuentos, las alertas por rol y la validación de precio de venta mayor que 0.

## HU-15: productos y ventas

Decisiones adicionales:

- El umbral de descuento directo se configura con `bakerstock.descuento-maximo-directo=10`.
- El umbral de stock bajo de producto terminado se configura con `bakerstock.alertas.stock-bajo-producto=5`.
- El cambio de precio se audita con la acción `PRECIO_PRODUCTO_ACTUALIZADO`.
- Estados de venta: `REGISTRADA`, `PENDIENTE_AUTORIZACION` y `RECHAZADA`.
- En esta etapa la venta se registra sin campo de descuento en el formulario; `descuento_porcentaje` queda en 0 y la autorización se implementará en CR-001.

## Diseño congelado del Sprint 3

Las rutas, entidades y reglas del Sprint 3 quedan congeladas en `plan.md` §12 y en `spec.md` (AC-010.x, AC-006.x, AC-007.x, AC-011.1, AC-014.x). No se implementan en esta tarea. El guion manual es `docs/pruebas-manuales-sprint3.md`.