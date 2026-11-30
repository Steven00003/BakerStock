# CR-002 — Delta de la validación cruzada

**Entrada al backlog:** validación cruzada de Ana Sofía Gómez Arguello, 28 de noviembre de 2026.
**Estado:** Implementado y probado — pendiente de aprobación del PO (Puerta del delta) para CR-002-T2 a CR-002-T8.
**Suite completa:** 300 pruebas, 0 fallos, 0 errores, 0 omitidas.
**Aprobación del PO:** [pendiente de registrar fecha y evidencia].

Este documento sigue la regla de oro del proyecto: Product Backlog → análisis de impacto → delta de la especificación → Puerta del delta → ajuste del plan → tareas delta → pruebas → trazabilidad. La Puerta del delta sigue abierta: por decisión del equipo de desarrollo se ajustó la especificación derivada de la validación cruzada de Ana Sofía; el código se implementó y probó en el árbol de trabajo, sin commit, push ni despliegue, y queda sujeto a revisión y aprobación del docente (PO). Las decisiones del equipo no sustituyen esa aprobación.

## 1. Resumen de los cambios

| ID | Cambio | Origen |
|---|---|---|
| REQ-BAK-M11 | Dinero en pesos enteros | Validación cruzada de Ana |
| REQ-BAK-M12 | Orden de compra con autorización | Validación cruzada de Ana |
| REQ-BAK-M13 | Productos vendibles y productos sin precio | Validación cruzada de Ana |
| REQ-BAK-M14 | Detalle de conteo y causas nuevas | Validación cruzada de Ana |
| REQ-BAK-M15 | Mensajes de error específicos, espaciado y menú | Validación cruzada de Ana |

## 2. Product Backlog

Los cinco cambios entran como requisitos M11 a M15. No alteran los 37 puntos de los Sprints 1 a 3; se gestionan como delta de mejora sobre lo ya construido. La prioridad propuesta es: M11 (dinero) → M12 (compras) → M13 (productos sin precio) → M14 (conteos) → M15 (mensajes y menú).

## 3. Análisis de impacto

### 3.1 REQ-BAK-M11 — Dinero en pesos enteros

**Impacto funcional.** El precio de venta deja de aceptar decimales y debe ser un entero mayor que 0. El total de la venta se calcula desde sus líneas y se redondea a pesos enteros con HALF_UP antes de guardarse; el total de la orden de compra se calcula desde sus detalles y se persiste en `monto_total` con escala 0. La interfaz muestra el dinero de venta con separador de miles y sin decimales; los costos unitarios de insumos y lotes conservan hasta 2 decimales y solo los muestran cuando los tienen.

**Rutas afectadas.** `/productos/{id}/precio`, `/ventas/nueva`, `/ventas/{id}`, `/ventas`, `/productos`, `/alertas`, `/produccion/{id}` y las exportaciones/impresiones que muestran dinero.

**Entidades y datos.** `Producto.precioVenta`, `Venta.total` y `OrdenCompra.montoTotal` usan `BigDecimal` con escala 0; `VentaLinea.precioUnitario` se copia como entero. Los totales se derivan de los detalles, no se capturan. Los costos de `Lote` y `DetalleOrdenCompra` conservan hasta 2 decimales y en CSV se escriben con `Dinero.numeroPlano()` (sin separador de miles ni símbolo de moneda).

**Pruebas afectadas.** `ProductoPrecioTest`, `VentaRegistroTest`, `VentaDescuentoTest`, `CostoProduccionTest`, `InventarioValorizadoExportacionTest` y nuevas pruebas `DineroPesosTest`.

**Documentos afectados.** `spec.md` (REQ-M11, RN-09, AC-M11.x), `plan.md` §17, `tasks.md`, `trazabilidad.md`, `docs/ia/bitacora.md` y este delta.

**Riesgos.** `ddl-auto=update` no garantiza reducir la escala de columnas existentes en MySQL. No se crean scripts de migración: en `dev` la base se recrea con `DROP DATABASE` y en nube el despliegue parte de una base vacía, por lo que el esquema se genera desde las entidades (ADR-011).

### 3.2 REQ-BAK-M12 — Orden de compra con autorización

**Impacto funcional.** La orden nace `PENDIENTE_AUTORIZACION` o `AUTORIZADA` según el `montoTotal`, calculado desde sus detalles y comparado con el umbral configurable. Con el umbral por defecto 0, toda orden con total > 0 nace pendiente. El Administrador autoriza o rechaza; el rechazo exige motivo. Solo las órdenes `AUTORIZADA` se pueden recibir. Las `RECHAZADA` no se reciben ni se editan. Se guarda quién decidió, cuándo y el motivo. El menú y el inicio muestran contadores por rol.

**Rutas afectadas.** `/compras`, `/compras/por-autorizar` (nueva), `/compras/por-recibir` (nueva), `/compras/{id}`, `/compras/{id}/autorizacion` (nueva), `/compras/{id}/recepcion`.

**Entidades y datos.** `EstadoOrdenCompra` se amplía con `PENDIENTE_AUTORIZACION`, `AUTORIZADA`, `RECHAZADA` y `RECIBIDA`. `OrdenCompra` añade `monto_total`, `decidida_por`, `fecha_decision` y `motivo_rechazo`. La recepción valida el estado antes de crear lotes.

**Pruebas afectadas.** `OrdenCompraRegistroTest`, `RecepcionCompraTest`, `AccesoPorRolTest`, `MenuLateralTest`, `DashboardTest` y nueva `OrdenCompraAutorizacionTest`.

**Documentos afectados.** `spec.md` (REQ-M12, RN-10, AC-M12.x), `plan.md` §17, `tasks.md`, `trazabilidad.md`, `docs/ia/bitacora.md`, ADR-011 y el guion manual del Sprint 2.

**Riesgos.** Las órdenes históricas en estado `PENDIENTE` deben migrarse a `PENDIENTE_AUTORIZACION` o tratarse como autorizadas según la decisión del PO; no se creó ningún script para ello. El umbral por defecto 0 obliga a autorizar todas las órdenes nuevas.

### 3.3 REQ-BAK-M13 — Productos vendibles

**Impacto funcional.** Un producto con stock y precio 0 no se puede vender. El formulario de venta lo lista como no disponible con la razón «Sin precio: el Administrador debe fijarlo». El Administrador ve la alerta «Productos con stock y sin precio». El formulario de producción avisa si el producto de la receta no tiene precio. Cuando el Administrador fija un precio, el producto con stock aparece disponible.

**Rutas afectadas.** `/ventas/nueva`, `/productos`, `/productos/{id}/precio`, `/alertas`, `/produccion/nueva`, `/`.

**Entidades y datos.** No se añaden campos: se consulta `precioVenta == 0` y `stock > 0`. La validación de venta se refuerza en el controlador para impedir precios 0 incluso por petición manual.

**Pruebas afectadas.** `VentaRegistroTest`, `ProductoPrecioTest`, `AlertasTest`, `ProduccionTest`, `DashboardTest` y nueva `ProductoSinPrecioTest`.

**Documentos afectados.** `spec.md` (REQ-M13, RN-11, AC-M13.x), `plan.md` §17, `tasks.md`, `trazabilidad.md`, `docs/ia/bitacora.md`.

**Riesgos.** Un producto con stock y sin precio podría quedar oculto si el filtro se aplica solo en la plantilla; la validación debe existir también en el controlador.

### 3.4 REQ-BAK-M14 — Conteos

**Impacto funcional.** Se añade el detalle de un conteo con stock del sistema, cantidad contada, diferencia con signo y chip (faltante/sobrante/sin diferencia), causa, usuario, fecha y los movimientos de ajuste generados. Las causas nuevas son MERMA, ERROR_DE_CONTEO, DANO y OTRA. VENCIMIENTO deja de ofrecerse en conteos nuevos, con el aviso «Los lotes vencidos se retiran en Lotes vencidos». Los conteos históricos con VENCIMIENTO se siguen mostrando.

**Rutas afectadas.** `/inventario/conteos` (listado), `/inventario/conteos/nuevo` (formulario), `/inventario/conteos/{id}` (nueva).

**Entidades y datos.** `ConteoFisico` no cambia de estructura; la causa sigue siendo texto para no romper históricos. La validación de causas permitidas se hace en el controlador para registros nuevos.

**Pruebas afectadas.** `ConteoFisicoTest`, `InsumoKardexTest`, `MenuLateralTest` y nueva `ConteoDetalleTest`.

**Documentos afectados.** `spec.md` (REQ-M14, RN-12, AC-M14.x), `plan.md` §17, `tasks.md`, `trazabilidad.md`, `docs/ia/bitacora.md` y el guion manual del Sprint 2.

**Riesgos.** Si se convierte la causa en enum, los registros históricos con VENCIMIENTO fallarían. Por eso se mantiene como texto con validación en el alta.

### 3.5 REQ-BAK-M15 — Mensajes de error, espaciado y menú

**Impacto funcional.** Los errores de validación y de negocio muestran mensajes en español que indican el campo o la regla y cómo corregirlo. Los códigos `DATO_INVALIDO`, `STOCK_INSUFICIENTE`, `LOTE_VENCIDO`, `DATO_DUPLICADO`, `ACCESO_DENEGADO`, etc. quedan para auditoría y pruebas. El espaciado entre campos y títulos es consistente. Una sección del menú con una sola opción visible se muestra como enlace directo.

**Rutas afectadas.** Todas las vistas con formularios, errores y menú.

**Entidades y datos.** Sin cambios de entidades. Los códigos se conservan en `EventoAuditoria` y en las pruebas.

**Pruebas afectadas.** Pruebas de formularios y mensajes existentes; nuevas `MensajesErrorTest` y `MenuSeccionUnicaTest`.

**Documentos afectados.** `spec.md` (REQ-M15, RN-13, AC-M15.x), `plan.md` §17, `tasks.md`, `trazabilidad.md`, `docs/ia/bitacora.md`.

**Riesgos.** Cambiar textos puede romper pruebas que buscan códigos. Se deben actualizar las pruebas para buscar el mensaje visible y mantener el código solo en la auditoría o en el `DisplayName`.

## 4. Delta de la especificación

- Nuevos requisitos: REQ-BAK-M11 a REQ-BAK-M15 en `spec.md` §5.5.
- Nuevas reglas: RN-09 a RN-13 en `spec.md` §4.
- Nuevos criterios: AC-M11.1 a AC-M15.4 en `spec.md` §6.6.
- Nuevos permisos: autorización de compras (Administrador), recepción solo de autorizadas (Almacenista), alerta de productos sin precio (Administrador).
- Historia: `spec.md` pasa a v1.2 borrador; la aprobación queda pendiente.

## 5. Puerta del delta

**Aprobación del PO: [pendiente de registrar fecha y evidencia]**

Para cerrar la puerta se necesita:

1. Que el PO confirme los cinco requisitos y sus criterios.
2. Que confirme las decisiones abiertas de la sección 8.
3. Que registre fecha y evidencia de la aprobación en este documento o en el acta del sprint.

Mientras la puerta no esté cerrada, las tareas CR-002-T2 a CR-002-T8 quedan en estado **Implementado y probado — pendiente de aprobación del PO (Puerta del delta)**.

## 6. Ajuste del plan

El diseño propuesto está en `plan.md` §17:

- Rutas nuevas: `/compras/por-autorizar`, `/compras/por-recibir`, `/compras/{id}/autorizacion`, `/inventario/conteos/{id}`.
- Rutas ajustadas: `/productos/{id}/precio`, `/ventas/nueva`, `/compras/{id}/recepcion`, `/produccion/nueva`, `/alertas`, menú.
- Entidades ajustadas: `Producto`, `Venta`, `VentaLinea`, `OrdenCompra`, `EstadoOrdenCompra`; `ConteoFisico` sin cambio estructural.
- Sin dependencias nuevas ni capa `service`.

## 7. Tareas delta

| ID | Tarea | REQ | Estado real |
|---|---|---|---|
| CR-002-T1 | Análisis de impacto, delta de spec y Puerta del delta | Todos | Completada como documentación; aprobación pendiente |
| CR-002-T2 | Dinero en pesos enteros | REQ-BAK-M11 | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T3 | Autorización de órdenes de compra | REQ-BAK-M12 | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T4 | Productos vendibles y alerta de productos sin precio | REQ-BAK-M13 | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T5 | Detalle de conteo y causas nuevas | REQ-BAK-M14 | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T6 | Mensajes específicos, espaciado y menú | REQ-BAK-M15 | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T7 | Pruebas de AC-M11 a AC-M15 y ajuste de pruebas existentes | Todos | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T8 | Trazabilidad, manuales y bitácora de cierre | Todos | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |

## 8. Decisiones del equipo de desarrollo

Estas decisiones son del **equipo de desarrollo**; **no son la aprobación del PO**. La Puerta del delta de CR-002 sigue abierta hasta que el docente (PO) registre fecha y evidencia.

1. **Órdenes históricas `PENDIENTE`.** No se crea ninguna migración: la base de desarrollo se recrea y la nube parte de una base vacía. Por tanto, no hay órdenes históricas que convertir en esos entornos.
2. **Consulta de compras por el Almacenista.** Puede consultar `/compras` y `/compras/{id}` en modo lectura en cualquier estado de la orden, porque le sirve para planear. Solo puede registrar la recepción de órdenes `AUTORIZADAS`, tal como ya quedó probado en `RecepcionCompraTest`.

## 9. Decisiones abiertas

Quedan abiertas cuatro decisiones para el PO. Las dos anteriores ya fueron resueltas por el equipo y no requieren confirmación adicional, sin perjuicio de la aprobación general del delta.

1. **Escala de columnas de dinero:** confirmar si `producto.precio_venta` y `venta.total` se migran a `DECIMAL(14,0)` o se mantienen como `DECIMAL(14,3)` con validación de entero en la aplicación.
2. **Alcance del redondeo:** confirmar que el redondeo HALF_UP se aplica solo al total de la venta y no a cada línea.
3. **Umbral de compras:** confirmar el nombre exacto de la propiedad `bakerstock.compras.monto-sin-autorizacion` y que su valor por defecto sea 0.
4. **Alcance de M15:** confirmar si el cambio de mensajes aplica también a las pantallas de error 403/404 y a las exportaciones.
