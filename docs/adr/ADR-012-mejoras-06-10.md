# ADR-012 — Mejoras MEJ-06 a MEJ-10

**Estado:** propuesta; **Aprobación del PO: [pendiente de registrar fecha y evidencia]**.
**Nota de identificador:** el pedido mencionaba «ADR-011», pero ese identificador ya está ocupado por `ADR-011-cr002.md` (delta CR-002). Para no sobrescribir una decisión existente, estas mejoras se registran como ADR-012.

## Contexto

La validación cruzada y la revisión funcional dejaron cinco mejoras opcionales de solo lectura. No alteran los 37 puntos de los Sprints 1 a 3 y no requieren dependencias nuevas.

## Decisiones

1. **MEJ-06 Compra sugerida.** Se calcula en el controlador con repositorios y consultas agregadas; no se crea una entidad de sugerencia. El Comprador puede preparar una orden, pero la precarga no se persiste hasta el POST normal de `/compras/nueva`. El Administrador solo consulta. El proveedor y el costo salen del lote más reciente; sin lotes se usa «Sin proveedor». Las órdenes `PENDIENTE` y `PENDIENTE_AUTORIZACION` bloquean la sugerencia del insumo.
2. **MEJ-07 Cobertura y pérdidas.** La cobertura usa solo movimientos `SALIDA` con motivo `PRODUCCION` de los últimos 30 días. Las pérdidas usan retiros con causa `VENCIMIENTO` del mes actual y el `Clock` de `America/Bogota`. Ambas se calculan con consultas agregadas, sin N+1. El Cajero no las ve.
3. **MEJ-08 Trazabilidad de lote.** Es una vista calculada, no una entidad nueva. La línea de tiempo se arma con los movimientos del lote y la orden de compra de la recepción; el saldo se reconstruye evento a evento. Solo Administrador y Almacenista.
4. **MEJ-09 Calendario.** La cuadrícula se genera en Thymeleaf/CSS, sin librerías de calendario. Solo lotes con cantidad actual mayor que 0. Un mes inválido cae al mes actual. Administrador, Almacenista y Comprador; el enlace a trazabilidad se muestra solo si el rol la tiene.
5. **MEJ-10 Pulido.** La búsqueda rápida usa una paleta accesible y `/buscar?q=` limitado por rol; el Cajero solo busca pantallas. Las transiciones usan CSS View Transitions con respaldo silencioso y se desactivan con `prefers-reduced-motion`. El ticket de venta es una vista de impresión de 80 mm. No se añaden librerías.

## Consecuencias

- (+) Mejoras de solo lectura, sin riesgo para el stock ni para los movimientos.
- (+) Se reutilizan consultas y entidades existentes; no hay capa `service` ni dependencias nuevas.
- (−) Hay que cuidar el rendimiento de las consultas agregadas y el orden de la línea de tiempo.
- (−) La búsqueda y el calendario deben respetar el rol en el servidor, no solo en la plantilla.
- (−) El ticket y las transiciones requieren pruebas de impresión y de `prefers-reduced-motion`.

## Decisiones abiertas

1. Confirmar el nombre y valor por defecto de `bakerstock.compras.factor-objetivo` (propuesto: 2).
2. Confirmar si la ventana de consumo es de 30 días calendario incluyendo hoy.
3. Confirmar si el ticket de venta debe incluir el descuento y el desglose por línea o solo el total.
4. Confirmar si el Administrador puede abrir el ticket de una venta rechazada o solo de ventas registradas o pendientes.
5. Confirmar si la búsqueda rápida debe incluir proveedores además de pantallas e insumos.
