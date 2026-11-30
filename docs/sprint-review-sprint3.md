# Sprint Review — Sprint 3

**Proyecto:** BakerStock  
**Sprint:** Sprint 3 — Ventas, alertas y costos  
**Estado:** Completado en local, sin commit ni push  
**Suite completa:** 190 pruebas, 0 fallos, 0 errores

## Objetivo del sprint

Completar el Sprint 3 con la venta de producto terminado, el control de descuentos con autorización, las alertas por rol y el costo de producción, manteniendo las reglas de roles, auditoría, stock no negativo y movimientos inmutables.

## Historias de usuario completadas

| HU | Nombre | Requisitos | Criterios de aceptación cubiertos | Prueba asociada |
|---|---|---|---|---|
| HU-15 | Productos y ventas | REQ-BAK-010 | AC-010.1, AC-010.2, AC-010.3, AC-010.4, AC-010.5, AC-010.6, AC-010.7, AC-010.8, AC-010.9 | `ProductoPrecioTest`, `VentaRegistroTest` |
| HU-17 | Costo de producción | REQ-BAK-011 | AC-011.1 | `CostoProduccionTest` |
| HU-16 | Alertas por rol | REQ-BAK-006, REQ-BAK-007 | AC-006.1, AC-006.2, AC-006.3, AC-006.4, AC-007.1, AC-007.2, AC-007.3 | `AlertasTest` |
| CR-001 | Descuentos con autorización | REQ-BAK-014, RN-08 | AC-014.1, AC-014.2, AC-014.3, AC-014.4 | `VentaDescuentoTest` |

Puntos del sprint: 11 según el documento del docente. No hay desglose por HU en los documentos disponibles.

## Guion de demo (10 minutos, por rol)

1. **Administrador** (3 min): fija el precio de `Pan francés`, consulta ventas, autoriza una venta con descuento mayor al 10 % y revisa el costo de producción.
2. **Panadero** (2 min): consulta productos, recetas y el costo por unidad de una producción.
3. **Almacenista** (1 min): consulta alertas y verifica que no aparecen insumos ni lotes para el Cajero.
4. **Cajero** (3 min): registra una venta directa, una venta con descuento del 10 % y una venta con descuento del 10,01 % que queda pendiente.
5. **Comprador** (1 min): inicia sesión y comprueba que solo ve las opciones de su rol.

## Decisiones tomadas

- ADR-008: descuentos, alertas del Cajero y precio de venta.
- ADR-006 y ADR-007 siguen vigentes para Sprint 2 y el acceso rápido de demostración.
- La venta pendiente no descuenta stock; la autorización valida stock en ese momento.
- El rechazo de una venta pendiente exige motivo.
- El precio unitario se copia del producto al crear la venta.
- El costo se calcula con los lotes realmente consumidos por FEFO.

## Deuda técnica conocida

- El precio de venta se fija manualmente por el Administrador; no hay catálogo de precios ni historial.
- Las alertas se calculan en cada consulta; no se persisten.
- CR-001 solo implementa la autorización básica; no incluye flujos adicionales de aprobación.
- El costo de productos anteriores a HU-17 se muestra con un guion.
- El panel de acceso rápido es solo para demostración y debe estar desactivado fuera de la sustentación.

## Lo que queda para el Sprint 4 o cierre

- Revisión final, despliegue y documentación de cierre.
- Posibles ajustes de UX y validaciones adicionales si el Product Owner lo solicita.

## Validación cruzada

Ana Sofía Gómez Arguello validó el Sprint 3 ejecutando `docs/pruebas-manuales-sprint3.md` el 20 de noviembre de 2026, de acuerdo con la regla de que quien construye no valida.

Observaciones de Ana (espacio para anotar):

- ________________________________________________
- ________________________________________________
- ________________________________________________