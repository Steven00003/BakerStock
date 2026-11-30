# Sprint Review — Sprint 2

**Proyecto:** BakerStock  
**Sprint:** Sprint 2 — Inventario, producción y ajustes  
**Estado:** Completado en local, sin commit ni push  
**Suite completa:** 148 pruebas, 0 fallos, 0 errores

## Objetivo del sprint

Completar el flujo operativo de inventario del Sprint 2: órdenes de compra, recepción por lotes, recetas, producción con descuento FEFO, kardex por insumo, conteo físico con ajuste y retiro de lotes vencidos, manteniendo las reglas de roles, auditoría, stock no negativo y movimientos inmutables.

## Historias de usuario completadas

| # | HU | Requisitos | Criterios de aceptación | Prueba asociada |
|---:|---|---|---|---|
| 1 | Órdenes de compra | REQ-BAK-002, REQ-BAK-001 | AC-002.1, AC-002.2, AC-001.1 | `OrdenCompraRegistroTest` |
| 2 | Recepción de compra (HU-10) | REQ-BAK-002, REQ-BAK-001 | AC-002.1, AC-002.2 | `RecepcionCompraTest` |
| 3 | Recetas | REQ-BAK-003, D-05 | AC-003.1, AC-003.2 | `RecetaRegistroTest` |
| 4 | Producción con FEFO (HU-12) | REQ-BAK-003, REQ-BAK-004, REQ-BAK-005 | AC-003.1, AC-003.2, AC-004.1, AC-004.2, AC-004.3, AC-005.1, AC-005.2 | `ProduccionTest` |
| 5 | Kardex por insumo (HU-13) | REQ-BAK-009 | AC-009.1, AC-009.2 | `InsumoKardexTest` |
| 6 | Conteo físico y ajuste | REQ-BAK-012 | AC-012.1, AC-012.2, AC-012.3 | `ConteoFisicoTest` |
| 7 | Retiro de lotes vencidos (HU-14) | REQ-BAK-013 | AC-013.1 | `RetiroLoteVencidoTest` |

REQ-BAK-001 se cubre de forma transversal en recepción, producción, conteo y retiro, porque cada operación deja un `MovimientoInventario` con usuario, fecha-hora y motivo.

Puntos de historia: no hay puntos definidos para el Sprint 2 en `tasks.md` (ese documento solo define el Sprint 1), por lo que no se inventan cifras.

## Guion de demo (10 minutos, por rol)

1. **Administrador** (2 min): iniciar sesión, abrir kardex de `Harina de trigo`, consultar `/lotes/vencidos` y verificar totales de entradas y salidas.
2. **Comprador** (2 min): crear una orden de compra con `Distribuidora de Harinas del Valle S.A.S.` y `Harina de trigo`, luego consultar su detalle.
3. **Almacenista** (3 min): recibir la orden creada, registrar un conteo físico con diferencia y causa `MERMA`, y retirar un lote vencido desde `/lotes/vencidos`.
4. **Panadero** (2 min): registrar una receta, producir 10 unidades y verificar que el stock del producto sube y los insumos se descuentan por FEFO.
5. **Cajero** (1 min): iniciar sesión y comprobar que no ve opciones de inventario; el acceso a `/insumos` devuelve `403`.

## Decisiones tomadas

- ADR-006: diseño congelado del Sprint 2, rutas, modelo de datos, reglas de FEFO, transacciones, inmutabilidad y decisiones de ajuste.
- ADR-007: panel de acceso rápido solo para demostración, desactivado por defecto y sin contraseña en el repositorio.
- El costo unitario de `DetalleOrdenCompra` es obligatorio y no toma 0 por defecto.
- El sobrante de un conteo se aplica al lote vigente con vencimiento más lejano; si no hay lote vigente, se rechaza.
- El retiro de lotes vencidos se registra como `AJUSTE` con motivo `RETIRO` y causa `VENCIMIENTO`.
- Un lote que vence hoy no se considera vencido.
- `Producto` se crea con la receta, con `stock = 0` y `precio_venta = 0`.

## Deuda técnica conocida

- `Producto.precio_venta` queda en 0 hasta el Sprint 3.
- El costo formal de producción (HU-17, REQ-BAK-011) no está implementado.
- Las ventas (REQ-BAK-010) y los descuentos (CR-001, REQ-BAK-014, RN-08) quedan para el Sprint 3.
- Las alertas (REQ-BAK-006, REQ-BAK-007) quedan para el Sprint 3.
- El panel de acceso rápido es solo para demostración y debe estar desactivado fuera de la sustentación.

## Resumen de puntos por sprint

- Sprint 1: 13 puntos.
- Sprint 2: 13 puntos.
- Sprint 3: 11 puntos.
- Total: 37 puntos.

Los puntos por HU no están desglosados en el documento del docente; solo se definen los totales por sprint. Los puntos por HU se marcan como "por confirmar" en `tasks.md`.

## Validación cruzada

Ana Sofía Gómez Arguello validó el Sprint 2 ejecutando `docs/pruebas-manuales-sprint2.md` el 19 de noviembre de 2026, de acuerdo con la regla de que quien construye no valida.

Observaciones de Ana (espacio para anotar):

- ________________________________________________
- ________________________________________________
- ________________________________________________

## Lo que queda para el Sprint 3

- Registrar ventas y descontar stock de producto terminado.
- Consultar alertas por stock mínimo y por vencimiento próximo.
- Calcular costo de producción por unidad a partir de los lotes consumidos.
- Incorporar descuentos por CR-001 y RN-08.