# BakerStock — Tareas del Sprint 1

**Sprint 1:** 11 al 17 de noviembre de 2026 · **Puntos:** 13 (HU-01 a HU-08)
**Estado:** BORRADOR para la Puerta 3 · **Fecha:** 2026-11-13

**Sprint Goal:** Al terminar el sprint, la especificación v1.0 de BakerStock está aprobada con su plan y tareas, y cada uno de los 5 roles puede iniciar sesión, recuperar su contraseña y ver solo sus opciones, mientras el Almacenista registra insumos y el Comprador registra proveedores en el entorno de pruebas.

**Tablero Kanban:** Por hacer · En curso (máx. 2) · En revisión (máx. 1) · Bloqueado · Hecho.
**Regla:** quien hace la tarea nunca es quien la valida. El código puede empezar tras la Puerta 0, pero ninguna historia se da por terminada hasta que la especificación tenga su aprobación en la Puerta 1.

## Tarjetas (16)

| ID | Tarea | HU / REQ | Hace | Valida | Depende de | Horas |
|----|-------|----------|------|--------|------------|:-----:|
| S1-01 | Sprint Planning (2 h) y tablero Kanban con las 16 tarjetas | — | Ana (SM) | David | — | 2 |
| S1-02 | Constitución, `AGENTS.md`, contexto, actores y reglas de la especificación (**Puerta 0**) | Spec §0-4 | Ana | David | S1-01 | 4 |
| S1-03 | Requisitos EARS (mínimo 15) y marcadores de decisiones D-01…D-08 | REQ-BAK-001…028, NFR | Ana | David | S1-02 | 3 |
| S1-04 | Criterios Given/When/Then (mínimo 30, con casos de borde) y **Puerta 1** con el PO | AC-xxx | Ana | David | S1-03 | 3 |
| S1-05 | `plan.md` y ADR-001 a ADR-005 (**Puerta 2**) | Plan | David | Ana | S1-04 | 3 |
| S1-06 | `tasks.md`, tablero y matriz de trazabilidad inicial (**Puerta 3**) | Tasks | Ana | David | S1-05 | 1 |
| S1-07 | Esqueleto Spring Boot, perfiles `dev`/`cloud`/`test`, `DataSeeder`, `Dockerfile` y esquema MySQL de pruebas | Plan §1-3, 8 | David | Ana | S1-02 | 4 |
| S1-08 | HU-01: inicio y cierre de sesión con Spring Security (BCrypt, mensaje único, auditoría) | REQ-015, 016, 017, 027; NFR-002, 003 | David | Ana | S1-07 | 4 |
| S1-09 | HU-04: menú por rol, 403 y auditoría de accesos denegados | REQ-008, 021, 027 | Ana | David | S1-08 | 2 |
| S1-10 | HU-03: crear usuarios con rol, desactivar/activar cuentas y protección del propio Administrador | REQ-019, 020, 028; NFR-004 | Ana | David | S1-08 | 3 |
| S1-11 | HU-02: recuperación de contraseña con token de un solo uso | REQ-018 | David | Ana | S1-08 | 3 |
| S1-12 | HU-05: registrar insumos con unidad, categoría y stock mínimo | REQ-022, 023 | David | Ana | S1-09 | 3 |
| S1-13 | HU-06: registrar y consultar proveedores | REQ-024 | Ana | David | S1-09 | 3 |
| S1-14 | HU-07: buscar insumos por nombre o categoría | REQ-025 | Ana | David | S1-12 | 3 |
| S1-15 | HU-08: consultar stock de un insumo y sus lotes | REQ-026; NFR-001 | David | Ana | S1-12 | 3 |
| S1-16 | Sprint Review (1 h), Retrospective (45 min), actas y decisión del PO | — | Ana (SM) | David | S1-15 | 2 |

### Horas por persona (coinciden con la Tabla 15 del documento)

| Persona | Tarjetas | Horas |
|---------|----------|:-----:|
| Ana Gómez (Scrum Master) | S1-01, S1-16 | 4 |
| Ana Gómez (Developer) | S1-02, 03, 04, 06, 09, 10, 13, 14 | 22 |
| David Patiño (Developer) | S1-05, 07, 08, 11, 12, 15 | 20 |

## Lista de verificación por tarjeta

**S1-02**
- [ ] `constitution.md` y `AGENTS.md` en la raíz del repositorio
- [ ] Spec §0-4 completas (contexto, actores, glosario, RN)
- [ ] David lee y comenta (Puerta 0 con al menos un comentario por escrito)

**S1-03 / S1-04**
- [ ] ≥ 15 requisitos EARS con patrón correcto y sin palabras vagas
- [ ] ≥ 30 criterios Given/When/Then y al menos un caso de borde por regla RN-03
- [ ] Cada REQ tiene al menos un AC (script de cruce)
- [ ] Decisiones D-01…D-08 llevadas al PO y resueltas; ningún `[NECESITA ACLARACIÓN]` abierto
- [ ] Spec aprobada por el PO (Puerta 1) y registrada en el historial

**S1-05**
- [ ] Plan coherente con la spec aprobada (rutas, roles, tablas)
- [ ] ADR-001 a ADR-005 revisados; ADR-004 confirmado por el PO
- [ ] Ana lee el diff completo contra el alcance (Puerta 2)

**S1-06**
- [ ] 16 tarjetas con responsable, validador, dependencias, horas y checklist
- [ ] `docs/trazabilidad.md` con una fila por requisito
- [ ] Puerta 3 revisada

**S1-07**
- [ ] `./mvnw test` pasa con un contexto vacío
- [ ] Arranca con perfil `dev` (MySQL local); `./mvnw test` usa el esquema `bakerstock_test`
- [ ] `DataSeeder` crea 5 usuarios, insumos y lotes de demostración sin contraseña en el repositorio
- [ ] Imagen Docker construida (el despliegue en Render espera a tener MySQL en línea, ADR-005)
- [ ] PR revisado por Ana, entrada en la bitácora de IA

**S1-08 a S1-15 (patrón común)**
- [ ] Pruebas de los AC escritas **antes** del código y vistas en rojo
- [ ] Pruebas en verde, toda la suite en verde
- [ ] Diff sin funcionalidad ni dependencias no pedidas ni capa `service`
- [ ] PR enlaza la tarea y los REQ, revisado por la otra persona
- [ ] Matriz de trazabilidad y bitácora de IA actualizadas
- [ ] Desplegado en pruebas

## Calendario sugerido (4 días y medio de sprint)

| Día | Plan |
|-----|------|
| Vie 13 | S1-02, S1-03 y S1-04 (borrador). Ana y David revisan la spec y preparan las 8 decisiones para el PO |
| Sáb 14 | Ajustes, **Puerta 1** con el PO si está disponible, S1-05 y S1-06. David arranca S1-07 en paralelo (no depende de la aprobación del contenido funcional) |
| Dom 15 | S1-07 y S1-08 (David); S1-09 y S1-10 (Ana) |
| Lun 16 | S1-11, S1-12 (David); S1-13 (Ana). Verifica si el lunes 16 es festivo (el 11 de noviembre se traslada al lunes) y ajusta |
| Mar 17 | S1-14 y S1-15, revisión cruzada de PR, despliegue de prueba, S1-16 (Review y Retrospective) |

Si el 15 se ve apretado, las tarjetas S1-14 y S1-15 (HU-07 y HU-08) son las primeras candidatas a pasar al Sprint 2: se decide con el PO en la Review, nunca a mitad del sprint sin pasar por el Product Backlog.

## Sprint 2 — Inventario, producción y ajustes (completado en local)

**Estado:** completado en local, sin commit ni push. **Puntos del sprint:** 13 (según el documento del docente, tabla de sprints).

| HU / REQ | Nombre | Rol | Puntos por HU | Hace / Valida | Prueba asociada | Estado |
|---|---|---|---:|---|---|---|
| HU-09 / REQ-BAK-002 | Órdenes de compra | COMPRADOR | Por confirmar por HU | David / Ana | `OrdenCompraRegistroTest` | Completado |
| HU-10 / REQ-BAK-002 | Recepción de compra | ALMACENISTA | Por confirmar por HU | David / Ana | `RecepcionCompraTest` | Completado |
| HU-11 / REQ-BAK-003 | Recetas | PANADERO | Por confirmar por HU | Ana / David | `RecetaRegistroTest` | Completado |
| HU-12 / REQ-BAK-003, 004, 005 | Producción con descuento FEFO | PANADERO | Por confirmar por HU | David / Ana | `ProduccionTest` | Completado |
| HU-13 / REQ-BAK-009 | Kardex por insumo | ADMINISTRADOR, ALMACENISTA | Por confirmar por HU | Ana / David | `InsumoKardexTest` | Completado |
| HU-14 / REQ-BAK-012 | Conteo físico y ajuste | ALMACENISTA | Por confirmar por HU | Ana / David | `ConteoFisicoTest` | Completado |
| HU-14 / REQ-BAK-013 | Retiro de lotes vencidos | ALMACENISTA | Por confirmar por HU | Ana / David | `RetiroLoteVencidoTest` | Completado |

El documento del docente define 13 puntos para el Sprint 2 en total, pero no desglosa los puntos por HU. El reparto de personas (tabla del documento) es: Ana (Developer) 14 h y David (Developer) 12 h en el Sprint 2.

## Sprint 3 — Ventas, alertas y costos (completado en local)

**Estado:** completado en local, sin commit ni push. **Puntos del sprint:** 11 (según el documento del docente, tabla de sprints).

| HU / REQ | Nombre | Rol | Puntos por HU | Hace / Valida | Prueba asociada | Estado |
|---|---|---|---:|---|---|---|
| HU-15 / REQ-BAK-010 | Productos y ventas | CAJERO, ADMINISTRADOR, PANADERO | Por confirmar por HU | David / Ana | `ProductoPrecioTest`, `VentaRegistroTest` | Completado |
| HU-16 / REQ-BAK-006, 007 | Alertas por rol | Todos los roles | Por confirmar por HU | Ana / David | `AlertasTest` | Completado |
| HU-17 / REQ-BAK-011 | Costo de producción | ADMINISTRADOR, PANADERO | Por confirmar por HU | David / Ana | `CostoProduccionTest` | Completado |
| CR-001 / REQ-BAK-014, RN-08 | Descuentos con autorización | CAJERO, ADMINISTRADOR | Por confirmar por HU | Ana / David | `VentaDescuentoTest` | Completado |

## Mejoras (extras) — sin puntos de sprint

Estas mejoras son opcionales y no alteran los 37 puntos de los Sprints 1 a 3.

| ID | Nombre | Rol | Puntos | Prueba asociada | Estado |
|---|---|---|---:|---|---|
| MEJ-01 / REQ-BAK-M01 | Visor de auditoría | ADMINISTRADOR | Extra (sin puntos) | `AuditoriaVisorTest` | Completado |
| MEJ-02 / REQ-BAK-M02 | Administración de usuarios | ADMINISTRADOR | Extra (sin puntos) | Por definir | Pendiente |
| MEJ-03 / REQ-BAK-M03 | Dashboard por rol | Todos los roles | Extra (sin puntos) | Por definir | Pendiente |
| MEJ-04 / REQ-BAK-M04 | Exportaciones e inventario valorizado | ADMINISTRADOR, ALMACENISTA | Extra (sin puntos) | Por definir | Pendiente |
| MEJ-05 / REQ-BAK-M05 | Navegación lateral agrupada | Todos los roles | Extra (sin puntos) | `MenuLateralTest` | Completado |
| MEJ-06 / REQ-BAK-M06 | Compra sugerida | COMPRADOR, ADMINISTRADOR | Extra (sin puntos) | `CompraSugeridaTest` | Implementada y probada — pendiente de aprobación del PO |
| MEJ-07 / REQ-BAK-M07 | Cobertura de stock y pérdidas por vencimiento | ADMINISTRADOR, COMPRADOR, ALMACENISTA, PANADERO | Extra (sin puntos) | `CoberturaStockTest`, `PerdidasVencimientoTest` | Implementada y probada — pendiente de aprobación del PO |
| MEJ-08 / REQ-BAK-M08 | Trazabilidad de lote | ADMINISTRADOR, ALMACENISTA | Extra (sin puntos) | `TrazabilidadLoteTest` | Implementada y probada — pendiente de aprobación del PO |
| MEJ-09 / REQ-BAK-M09 | Calendario de vencimientos | ADMINISTRADOR, ALMACENISTA, COMPRADOR | Extra (sin puntos) | `CalendarioVencimientosTest` | Implementada y probada — pendiente de aprobación del PO |
| MEJ-10 / REQ-BAK-M10 | Pulido de interacción | Todos los roles autenticados | Extra (sin puntos) | `PulidoInteraccionTest`, `TicketVentaTest`, `BusquedaRapidaTest` | Implementada y probada — pendiente de aprobación del PO |

## Puertas SDD del Sprint 1

| Puerta | Revisa | Quién aprueba | Duración |
|--------|--------|---------------|----------|
| 0 | Constitución y `AGENTS.md` | Ana y David | 20 min |
| 1 | Especificación v1.0 y decisiones D-01…D-08 | Product Owner | 45 min |
| 2 | Plan técnico y ADR | Ana y David (ADR-004 con el PO) | 30 min |
| 3 | Tareas y trazabilidad | Ana y David | 20 min |

## CR-002 — Delta de la validación cruzada (solo documentación)

**Estado:** propuesta; **Aprobación del PO: [pendiente de registrar fecha y evidencia]**. No se implementa código hasta cerrar la Puerta del delta. Detalle en `docs/cambios/CR-002-delta.md`.

| ID | Tarea | REQ | Depende de | Hace / Valida | Estado real |
|---|---|---|---|---|---|
| CR-002-T1 | Análisis de impacto, delta de spec y Puerta del delta | Todos | Validación de Ana (2026-11-28) | David / Ana | Completada como documentación; aprobación pendiente |
| CR-002-T2 | Dinero en pesos enteros: precio entero > 0, total de venta redondeado HALF_UP y formato `$2.000` | REQ-BAK-M11 | T1 | David / Ana | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T3 | Autorización de órdenes de compra: estados, umbral, decisión, motivo y recepción solo de autorizadas | REQ-BAK-M12 | T1 | Ana / David | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T4 | Productos vendibles: no disponibles sin precio, alerta del Administrador y aviso en producción | REQ-BAK-M13 | T1 | David / Ana | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T5 | Detalle de conteo y causas nuevas sin VENCIMIENTO | REQ-BAK-M14 | T1 | Ana / David | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T6 | Mensajes de error específicos, espaciado consistente y sección de menú con una sola opción como enlace | REQ-BAK-M15 | T1 | David / Ana | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T7 | Pruebas de los criterios AC-M11…AC-M15 y actualización de pruebas existentes | Todos | T2, T3, T4, T5, T6 | Ana / David | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |
| CR-002-T8 | Actualizar trazabilidad, manuales y bitácora con el resultado | Todos | T7 | David / Ana | Implementado y probado — pendiente de aprobación del PO (Puerta del delta) |

### Orden sugerido de implementación

1. T2 (dinero) porque toca productos, ventas y varias vistas.
2. T3 (compras) porque cambia el ciclo de vida de la orden y la recepción.
3. T4 (productos sin precio), que depende de T2.
4. T5 (conteos) y T6 (mensajes/menú), que son más transversales.
5. T7 y T8 al final, con la suite completa en verde.

### Criterio de cierre

- Cada AC-M11.x a AC-M15.x tiene prueba automatizada.
- No se muestran códigos internos al usuario.
- La suite completa sigue en verde y la Puerta del delta queda aprobada con fecha y evidencia.
