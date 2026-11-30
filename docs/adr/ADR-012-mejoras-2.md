# ADR-012 — Mejoras MEJ-06 a MEJ-10 (registro operativo)

**Estado:** propuesta; MEJ-06 implementada y probada; **Aprobación del PO: [pendiente de registrar fecha y evidencia]**.

**Nota de identificador:** ADR-011 pertenece a CR-002. El repositorio ya contiene `ADR-012-mejoras-06-10.md` con el borrador original del paquete; este archivo es el registro operativo solicitado para las mejoras MEJ-06 a MEJ-10 y no sobrescribe aquel documento.

## Contexto

Las mejoras son extras dentro del borrador v1.3 de la especificación, derivadas de la validación cruzada y de la revisión funcional. No alteran los 37 puntos de los Sprints 1 a 3 ni añaden dependencias. MEJ-06 resuelve que el Comprador pierda tiempo buscando insumos que ya están en el mínimo.

## Decisiones

1. **MEJ-06 Compra sugerida.** Ruta `GET /compras/sugerida` para COMPRADOR y ADMINISTRADOR; los demás roles reciben 403. Se reutiliza `AlertaController.esStockBajo(insumo, hoy)` (RN-04: stock utilizable ≤ mínimo) y se exige `stockMinimo > 0` e `insumo.activo = true`. La cantidad sugerida es `mínimo × bakerstock.compras.factor-objetivo − stock utilizable`, con `factor-objetivo=2` por defecto y redondeo `RoundingMode.CEILING` al entero. El proveedor y el costo unitario sugeridos salen del lote más reciente (`fechaRecepcion DESC, id DESC`) mediante una consulta agregada que precarga proveedor; sin lotes se muestra «Sin proveedor» y «Elige proveedor al preparar la orden». Se agrupa por proveedor más el grupo «Sin proveedor»; cada grupo muestra insumo, stock, mínimo, cantidad, costo, subtotal y total estimado formateados con `Dinero` en pesos enteros. Un insumo en orden `PENDIENTE_AUTORIZACION` o `AUTORIZADA` se marca «Ya hay una orden en curso (#N)» y se excluye; las órdenes `RECHAZADAS` y `RECIBIDAS` no bloquean. «Preparar orden» abre `/compras/nueva` con proveedor y líneas precargados por parámetros de consulta, sin persistir nada; la orden solo se guarda con el POST normal, que conserva validaciones, autorización del Administrador y auditoría. El Administrador solo consulta, sin botón de preparación. No se crean entidades nuevas ni capa `service`.
2. **MEJ-07 Cobertura y pérdidas.** Cobertura con movimientos `SALIDA` por `PRODUCCION` de los últimos 30 días; pérdidas con retiros por `VENCIMIENTO` del mes actual usando el `Clock` de `America/Bogota`. Consultas agregadas, sin N+1, y el Cajero no las ve.
3. **MEJ-08 Trazabilidad de lote.** Vista calculada con movimientos y orden de recepción, sin entidad nueva; saldo reconstruido evento a evento. Solo Administrador y Almacenista.
4. **MEJ-09 Calendario de vencimientos.** Cuadrícula generada en Thymeleaf/CSS, sin librerías; solo lotes con cantidad actual mayor que 0 y mes inválido igual al mes actual. Administrador, Almacenista y Comprador.
5. **MEJ-10 Pulido.** Búsqueda rápida por rol, transiciones CSS con respaldo y respeto de `prefers-reduced-motion`, y ticket de venta de 80 mm como vista de impresión. Sin librerías nuevas.

## Consecuencias

- (+) El Comprador ve una lista accionable y puede preparar compras sin escribir datos conocidos.
- (+) El cálculo reutiliza la regla de alertas y no duplica la definición de stock utilizable.
- (+) La precarga no crea órdenes ni auditorías de negocio; el flujo existente sigue siendo la única escritura.
- (−) Hay que mantener sincronizados los enlaces de menú, alertas y dashboard con los permisos del servidor.
- (−) El total del grupo es estimado: puede cambiar al editar cantidades o costos antes de confirmar.

## Decisiones abiertas

- MEJ-06 queda resuelta en la spec: nombre `bakerstock.compras.factor-objetivo` y valor por defecto `2`.
- Permanecen las decisiones abiertas de MEJ-07 a MEJ-10 registradas en `ADR-012-mejoras-06-10.md`.
- Ninguna mejora se considera aprobada por el PO hasta que registre fecha y evidencia.
