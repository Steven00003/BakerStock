# BakerStock — Especificación v1.3 (borrador con CR-002 y mejoras MEJ-06 a MEJ-10)

**Estado:** BORRADOR para la Puerta del delta CR-002 y para la revisión de las mejoras; no aprobado todavía
**Fecha:** 2026-11-28 · **Nivel SDD:** spec-anchored
**Product Owner:** Julián Barney · **Redacta y valida:** Ana Sofía Gómez Arguello (redacta), David Steven Patiño Rueda (valida)

> Esta especificación responde al **qué** y al **porqué**. El **cómo** está en `plan.md` y el **en qué orden** en `tasks.md`. La versión v1.1 fue la v1.0 más el delta de CR-001; la v1.2 añade el delta de CR-002 (`docs/cambios/CR-002-delta.md`); la v1.3 añade las mejoras MEJ-06 a MEJ-10.

---

## 0. Decisiones para la Puerta 1

Estos puntos estaban abiertos al redactar. Cada uno lleva una propuesta por defecto en la que se basan los requisitos de abajo; el Product Owner la acepta o la cambia. **Ningún marcador `[NECESITA ACLARACIÓN]` puede quedar abierto al aprobar.**

| ID | Tema | Por qué es una duda | Propuesta por defecto |
|----|------|---------------------|------------------------|
| D-01 | Recuperación de contraseña (HU-02) | No se define cómo llega el enlace; enviar correo exige una biblioteca de correo y un servidor SMTP | Token de un solo uso con vencimiento de 30 minutos; el enlace se escribe en el log de la aplicación (sin SMTP) |
| D-02 | Quién consulta insumos, lotes y kardex (HU-07, HU-08, HU-13) | Las HU dicen «cualquier rol», pero la Tabla 8 limita al Cajero al stock de producto terminado y asigna el kardex al Almacenista | El Cajero **no** consulta insumos ni lotes; el kardex lo ven Almacenista y Administrador |
| D-03 | Quién consulta proveedores | La Tabla 8 solo asigna el registro al Comprador | Comprador registra y consulta; Administrador consulta (regla de «todas las consultas») |
| D-04 | Categorías de insumo | HU-05 pide categoría sin decir si es lista fija o catálogo editable | Lista fija: HARINAS, LACTEOS_Y_HUEVOS, GRASAS, LEVADURAS_Y_AGENTES, AZUCARES, RELLENOS_Y_FRUTAS, EMPAQUES, OTROS |
| D-05 | Producto terminado y precio de venta | El dominio del documento no lista la entidad Producto y las ventas y CR-001 (10 % del valor de la venta) necesitan un precio | Incluir la entidad `Producto` (nombre, precio de venta, stock) ligada 1:1 a su `Receta` desde el modelo de datos de v1.0; se programa en Sprint 2 |
| D-06 | Base de datos en la nube | Render no ofrece MySQL y no se usará H2 | MySQL en todos los perfiles (decisión del equipo): `dev` y `test` en MySQL local; `cloud` con un MySQL en línea de otro proveedor al que se conecta la aplicación desplegada en Render |
| D-07 | Capa de servicios | El documento describe controladores → servicios → repositorios; el docente indicó el 4 de noviembre que con JPA no debe haber capa service | Sin capa service (ADR-004); las reglas viven en el dominio y en transacciones |
| D-08 | Días para alerta de vencimiento (REQ-BAK-007) | El documento ya lo marca «por confirmar» | 3 días o menos |
| D-09 | Descuentos, alertas del Cajero y precio de venta (Sprint 3) | CR-001/RN-08, alertas por rol y precio del producto quedaban abiertos | Descuento mayor al 10 % requiere autorización del Administrador; hasta 10 % inclusive se registra directo; 0 % permitido; 100 % o más se rechaza. El Cajero solo ve alertas de productos terminados con stock 0 o menor o igual a 5 unidades. El precio de venta lo fija el Administrador y un producto con precio 0 no se puede vender |

---

## 1. Contexto y objetivo

Una panadería pequeña lleva el inventario en cuaderno u hoja de cálculo. Eso genera saldos que no coinciden con la bodega, insumos perecederos que se vencen porque nadie sabe qué lote usar primero y costos calculados «a ojo». BakerStock es un sistema de **movimientos auditables**: sabe qué entró, de qué proveedor, en qué lote, cuándo vence, en qué receta se consumió y quién lo registró.

**Product Goal:** Que ningún insumo ni producto de la panadería se mueva sin registro: toda entrada, producción y venta queda registrada por la persona que su rol autoriza, el stock nunca es negativo y cada operación queda auditada.

### 1.1 Alcance

Gestión de insumos y proveedores, compras con recepción por lotes, recetas, producción, producto terminado, ventas de mostrador, alertas, costos de producción y auditoría.

### 1.2 No-objetivos

Facturación electrónica ante la DIAN, contabilidad, pago en línea, domicilios, aplicación móvil, pruebas de carga y microservicios.

---

## 2. Actores y permisos

| Capacidad | Admin. | Comprador | Almacenista | Panadero | Cajero |
|-----------|:------:|:---------:|:-----------:|:--------:|:------:|
| Iniciar/cerrar sesión, recuperar contraseña | ✔ | ✔ | ✔ | ✔ | ✔ |
| Gestionar usuarios y roles | ✔ | | | | |
| Registrar proveedores | | ✔ | | | |
| Consultar proveedores (D-03) | ✔ | ✔ | | | |
| Registrar insumos | | | ✔ | | |
| Consultar insumos, stock y lotes (D-02) | ✔ | ✔ | ✔ | ✔ | |
| Registrar órdenes de compra | | ✔ | | | |
| Autorizar o rechazar órdenes de compra | ✔ | | | | |
| Recibir órdenes de compra autorizadas | | | ✔ | | |
| Ver alerta de productos con stock y sin precio | ✔ | | | | |
| Recepciones, lotes, conteos y ajustes | | | ✔ | | |
| Consultar kardex | ✔ | | ✔ | | |
| Registrar recetas y producciones | | | | ✔ | |
| Consultar costo de producción | ✔ | | | ✔ | |
| Registrar ventas | | | | | ✔ |
| Consultar stock de producto terminado | ✔ | | | ✔ | ✔ |
| Consultar alertas | ✔ | ✔ | ✔ | ✔ | ✔ |
| Consultar auditoría | ✔ | | | | |

*Nota.* «Administrador… puede realizar todas las consultas» no le da permiso de registrar movimientos; solo de consultarlos. El kardex lo consultan el Almacenista y el Administrador; los demás roles ven el stock, pero no el detalle de movimientos.

---

## 3. Glosario

Insumo, lote, FEFO, stock mínimo, receta, kardex y conteo físico tienen las definiciones de la Tabla 2 del documento del docente. Términos propios de esta especificación:

- **Stock total de un insumo:** suma de `cantidad_actual` de todos sus lotes, incluidos los vencidos que aún no se han retirado.
- **Stock utilizable:** suma de `cantidad_actual` de los lotes **no vencidos**. Producción, venta, conteo y alertas usan el stock utilizable; el detalle del insumo y el kardex muestran ambos valores.
- **Lote vencido:** lote cuya fecha de vencimiento es **anterior** a la fecha actual. Un lote que vence hoy aún es utilizable.

---

## 4. Reglas de negocio

| ID | Regla |
|----|-------|
| RN-01 | Toda cantidad se maneja en la unidad base del insumo (gramos, mililitros o unidades); las conversiones se hacen al registrar |
| RN-02 | Los insumos salen por FEFO: se consume primero el lote con vencimiento más próximo |
| RN-03 | El stock de un insumo o producto nunca puede quedar negativo |
| RN-04 | Un lote vencido no se puede usar en producción ni en venta; se retira del inventario con un ajuste y su causa |
| RN-05 | Toda salida distinta de producción o venta (ajuste) exige una causa registrada |
| RN-06 | Un movimiento de inventario no se edita ni se elimina; se corrige con un movimiento contrario |
| RN-07 | Cada receta define su rendimiento; la producción registra la cantidad realmente obtenida |
| RN-08 | Un descuento mayor al 10 % requiere autorización del Administrador; hasta el 10 % inclusive se registra directo; un descuento del 0 % está permitido y uno del 100 % o más se rechaza |
| RN-09 | El precio de venta del producto es un entero mayor que 0. El total de una venta se redondea a pesos enteros con HALF_UP y ese entero es el valor que se guarda y se muestra. Los costos unitarios de insumos y lotes pueden conservar hasta 2 decimales y se muestran con decimales solo cuando los tienen |
| RN-10 | Una orden de compra queda `PENDIENTE_AUTORIZACION` si su monto total supera `bakerstock.compras.monto-sin-autorizacion`; si es menor o igual, queda `AUTORIZADA` sin pasar por el Administrador. Con el valor por defecto 0, toda orden requiere autorización. Solo las órdenes `AUTORIZADA` se pueden recibir; las `RECHAZADA` no se reciben ni se editan |
| RN-11 | Un producto con precio 0 no se puede vender. Si tiene stock y no tiene precio, aparece como no disponible en la venta con la razón «Sin precio: el Administrador debe fijarlo». El Administrador ve una alerta de productos con stock y sin precio, y el formulario de producción avisa si el producto no tiene precio |
| RN-12 | Las causas nuevas de conteo son MERMA, ERROR_DE_CONTEO, DANO y OTRA. VENCIMIENTO deja de ofrecerse para conteos nuevos; los conteos históricos con esa causa se siguen mostrando. Los lotes vencidos se retiran en «Lotes vencidos» |
| RN-13 | Todo error de validación o de negocio muestra al usuario un mensaje específico en español que indica el campo o la regla y cómo corregirlo. Los códigos `DATO_INVALIDO`, `STOCK_INSUFICIENTE`, `LOTE_VENCIDO`, `DATO_DUPLICADO`, `ACCESO_DENEGADO` y similares quedan para auditoría y pruebas, no para la interfaz |

*Reservada:* RN-08 (descuentos en ventas) entra por CR-001 en Sprint 3. RN-09 a RN-13 entran por CR-002 y están pendientes de la Puerta del delta.

---

## 5. Requisitos (EARS)

*Nota.* REQ-BAK-014 está reservado para CR-001 (delta del Sprint 3).

### 5.1 Requisitos de inventario, producción y ventas

| ID | Patrón | Requisito | HU | Sprint |
|----|--------|-----------|----|:------:|
| REQ-BAK-001 | Ubicuo | El sistema deberá registrar usuario, fecha-hora y motivo de cada movimiento de inventario | HU-10, 12, 14, 15 | 2 |
| REQ-BAK-002 | Evento | Cuando el Almacenista registra la recepción de una compra, el sistema deberá crear un lote con cantidad, costo y fecha de vencimiento, y sumar la cantidad al stock del insumo | HU-10 | 2 |
| REQ-BAK-003 | Evento | Cuando el Panadero registra una producción, el sistema deberá descontar los insumos de la receta aplicando FEFO y sumar al stock la cantidad obtenida del producto terminado | HU-12 | 2 |
| REQ-BAK-004 | No deseado | Si el stock de un insumo es insuficiente para una producción, entonces el sistema deberá rechazarla e indicar el insumo y la cantidad faltante | HU-12 | 2 |
| REQ-BAK-005 | No deseado | Si un lote está vencido, entonces el sistema deberá excluirlo de la producción y de la venta | HU-12, 15 | 2 |
| REQ-BAK-006 | Estado | Mientras el stock de un insumo sea menor o igual a su stock mínimo, el sistema deberá mostrarlo en la lista de alertas | HU-16 | 3 |
| REQ-BAK-007 | Evento | Cuando un lote esté a 3 días o menos de vencer, el sistema deberá mostrarlo en la lista de alertas por vencimiento (D-08) | HU-16 | 3 |
| REQ-BAK-009 | Ubicuo | El sistema deberá impedir la edición y eliminación de movimientos de inventario ya registrados | HU-13 | 2 |
| REQ-BAK-010 | Evento | Cuando el Cajero registra una venta, el sistema deberá descontar las unidades vendidas del stock de producto terminado. Si la venta tiene descuento superior al umbral del 10 %, se registra `PENDIENTE_AUTORIZACION` y no descuenta stock hasta que el Administrador la autorice o la rechace | HU-15 | 3 |
| REQ-BAK-011 | Opcional | Donde el producto tenga receta con costos, el sistema deberá calcular su costo de producción por unidad con el costo de los lotes consumidos | HU-17 | 3 |
| REQ-BAK-012 | Evento | Cuando el Almacenista registra un conteo físico con diferencia, el sistema deberá generar un ajuste con su causa | HU-14 | 2 |
| REQ-BAK-013 | Evento | Cuando el Almacenista retira un lote vencido mediante un ajuste, el sistema deberá descontar la cantidad del lote y registrar la causa | HU-14 | 2 |
| REQ-BAK-014 | Evento | Cuando el Cajero registra una venta con un descuento superior al 10 %, el sistema deberá dejarla en estado `PENDIENTE_AUTORIZACION` hasta que el Administrador la autorice o la rechace | HU-15, CR-001 | 3 |

### 5.2 Requisitos de acceso, catálogos y consulta (Sprint 1)

| ID | Patrón | Requisito | HU | Sprint |
|----|--------|-----------|----|:------:|
| REQ-BAK-008 | No deseado | Si un usuario intenta una operación que su rol no permite, entonces el sistema deberá rechazarla y registrar el intento | HU-04 | 1 |
| REQ-BAK-015 | Evento | Cuando un usuario con cuenta activa envía su correo y contraseña válidos, el sistema deberá iniciar su sesión y mostrar el menú de su rol | HU-01 | 1 |
| REQ-BAK-016 | No deseado | Si el correo no existe, la contraseña no coincide o la cuenta está desactivada, entonces el sistema deberá rechazar el acceso con un mensaje único que no revele cuál dato falló, y registrar el intento | HU-01 | 1 |
| REQ-BAK-017 | Evento | Cuando el usuario cierra sesión, el sistema deberá invalidar su sesión | HU-01 | 1 |
| REQ-BAK-018 | Evento | Cuando un usuario solicita recuperar su contraseña con su correo, el sistema deberá mostrar siempre el mismo mensaje y, si la cuenta existe y está activa, generar un token de un solo uso que vence a los 30 minutos (D-01) | HU-02 | 1 |
| REQ-BAK-019 | Evento | Cuando el Administrador crea un usuario, el sistema deberá guardarlo con exactamente uno de los 5 roles y con la contraseña cifrada con BCrypt | HU-03 | 1 |
| REQ-BAK-020 | Evento | Cuando el Administrador desactiva una cuenta, el sistema deberá impedir su inicio de sesión y conservar su historial | HU-03 | 1 |
| REQ-BAK-021 | Estado | Mientras haya una sesión activa, el sistema deberá mostrar en el menú solo las opciones permitidas para el rol del usuario | HU-04 | 1 |
| REQ-BAK-022 | Evento | Cuando el Almacenista registra un insumo con nombre, unidad base, categoría y stock mínimo válidos, el sistema deberá crearlo con stock 0 | HU-05 | 1 |
| REQ-BAK-023 | No deseado | Si el nombre del insumo ya existe, la unidad no es g, ml o unidad, o el stock mínimo es negativo, entonces el sistema deberá rechazar el registro e indicar el motivo | HU-05 | 1 |
| REQ-BAK-024 | Evento | Cuando el Comprador registra un proveedor con nombre, NIT y un dato de contacto, el sistema deberá guardarlo y rechazar un NIT repetido | HU-06 | 1 |
| REQ-BAK-025 | Evento | Cuando un usuario autorizado busca insumos por nombre o categoría, el sistema deberá mostrar las coincidencias parciales sin distinguir mayúsculas | HU-07 | 1 |
| REQ-BAK-026 | Evento | Cuando un usuario autorizado consulta un insumo, el sistema deberá mostrar su stock total, su stock utilizable y sus lotes ordenados por vencimiento | HU-08 | 1 |
| REQ-BAK-027 | Ubicuo | El sistema deberá registrar en la auditoría usuario, fecha-hora, acción y resultado de los inicios y cierres de sesión, los cambios de cuentas, las altas de insumos y proveedores, y las operaciones rechazadas | HU-04 | 1 |
| REQ-BAK-028 | No deseado | Si el Administrador intenta desactivar su propia cuenta o quitarse su propio rol, entonces el sistema deberá rechazarlo | HU-03 | 1 |

### 5.3 Requisitos no funcionales

| ID | Atributo (ISO/IEC 25010) | Requisito |
|----|--------------------------|-----------|
| NFR-BAK-001 | Eficiencia | El sistema deberá responder la consulta de stock de un insumo en menos de 2 segundos, medidos en el navegador |
| NFR-BAK-002 | Seguridad | El sistema deberá almacenar las contraseñas cifradas con BCrypt |
| NFR-BAK-003 | Seguridad | El sistema deberá cerrar la sesión tras 30 minutos de inactividad |
| NFR-BAK-004 | Seguridad | El sistema deberá exigir contraseñas de al menos 8 caracteres con al menos una letra y un número |

### 5.4 Mejoras (extras) — no son historias del docente

Estas mejoras son opcionales y no alteran los puntos de los Sprints 1 a 3 (13 + 13 + 11 = 37).

| ID | Patrón | Requisito | HU | Sprint |
|----|--------|-----------|----|:------:|
| REQ-BAK-M01 | Evento | Cuando el Administrador consulta la auditoría, el sistema deberá permitir filtrar por usuario, acción y rango de fechas, ordenar del más reciente al más antiguo y paginar los resultados | MEJ-01 | Extra |
| REQ-BAK-M02 | Evento | Cuando el Administrador gestiona usuarios, el sistema deberá permitir listar, crear, editar nombre y rol, y activar o desactivar cuentas, manteniendo correo único, al menos un Administrador activo y una contraseña inicial temporal que obligue a cambiarla en el primer ingreso | MEJ-02 | Extra |
| REQ-BAK-M03 | Ubicuo | El sistema deberá mostrar en la página de inicio un dashboard por rol con indicadores y gráficas propias, sin librerías externas de gráficos | MEJ-03 | Extra |
| REQ-BAK-M04 | Evento | Cuando el Administrador o el Almacenista consulte el inventario valorizado, el sistema deberá mostrar el stock utilizable, el costo promedio ponderado de los lotes no vencidos y el valor total, y permitir exportar CSV con UTF-8 y BOM | MEJ-04 | Extra |
| REQ-BAK-M05 | Ubicuo | El sistema deberá mostrar una navegación lateral agrupada por módulo, con secciones plegables, opción activa resaltada y estado persistido, respetando el rol del usuario | MEJ-05 | Extra |
| REQ-BAK-M06 | Evento | Cuando el Comprador abra la compra sugerida, el sistema deberá listar los insumos con stock utilizable menor o igual al mínimo, calcular la cantidad sugerida como objetivo menos stock utilizable (objetivo = mínimo × `bakerstock.compras.factor-objetivo`, por defecto 2, redondeado hacia arriba), agrupar por proveedor del lote más reciente y permitir preparar una orden precargada sin guardarla hasta confirmar el flujo normal de compras | MEJ-06 | Extra |
| REQ-BAK-M07 | Estado | Mientras un insumo tenga stock utilizable, el sistema deberá mostrar su cobertura en días (stock utilizable ÷ consumo diario promedio de los últimos 30 días, solo salidas por producción) y, para el mes actual, las pérdidas por vencimiento (cantidad retirada × costo unitario del lote), con consultas agregadas y sin N+1 | MEJ-07 | Extra |
| REQ-BAK-M08 | Evento | Cuando el Administrador o el Almacenista consulten la trazabilidad de un lote, el sistema deberá mostrar su encabezado y la línea de tiempo de recepción, consumos en producción, ajustes y retiros, con el saldo después de cada evento y las producciones que usaron el lote | MEJ-08 | Extra |
| REQ-BAK-M09 | Evento | Cuando el Administrador, el Almacenista o el Comprador consulten el calendario de vencimientos de un mes, el sistema deberá mostrar una cuadrícula mensual con los lotes vigentes que vencen cada día, resaltar hoy, permitir navegar entre meses y abrir la lista de lotes del día | MEJ-09 | Extra |
| REQ-BAK-M10 | Ubicuo | El sistema deberá ofrecer búsqueda rápida con teclado, transiciones suaves con respaldo, contadores animados, ticket de venta imprimible de 80 mm y accesibilidad de diálogo, respetando el rol y las preferencias de movimiento reducido | MEJ-10 | Extra |

### 5.5 Cambios CR-002 (validación cruzada del 2026-11-28)

Estos requisitos nacen de la validación cruzada de Ana Sofía Gómez Arguello. Están **pendientes de la Puerta del delta** y no modifican los puntos de los Sprints 1 a 3.

| ID | Patrón | Requisito | Origen |
|----|--------|-----------|--------|
| REQ-BAK-M11 | Ubicuo | El sistema deberá manejar el dinero de venta en pesos enteros: el precio de venta del producto será un entero mayor que 0; el total de una venta con descuento se redondeará a pesos enteros con HALF_UP y será el valor guardado; el dinero se mostrará con separador de miles y sin decimales. Los costos de insumos y lotes podrán conservar hasta 2 decimales y se mostrarán con decimales solo cuando los tengan | Validación cruzada Ana, CR-002 |
| REQ-BAK-M12 | Evento | Cuando el Comprador cree una orden de compra, el sistema deberá dejarla `PENDIENTE_AUTORIZACION` si su monto total supera `bakerstock.compras.monto-sin-autorizacion` (por defecto 0) o `AUTORIZADA` si es menor o igual. El Administrador podrá autorizarla o rechazarla con motivo obligatorio; solo las `AUTORIZADA` se podrán recibir; las `RECHAZADA` no se podrán recibir ni editar; se guardará quién decidió, cuándo y el motivo | Validación cruzada Ana, CR-002 |
| REQ-BAK-M13 | Estado | Mientras un producto tenga stock y precio 0, el sistema deberá mostrarlo como no disponible en el formulario de venta con la razón «Sin precio: el Administrador debe fijarlo», mostrar al Administrador la alerta «Productos con stock y sin precio» y avisar en el formulario de producción si el producto no tiene precio | Validación cruzada Ana, CR-002 |
| REQ-BAK-M14 | Evento | Cuando el Almacenista o el Administrador consulte un conteo físico, el sistema deberá mostrar su detalle con stock del sistema, cantidad contada, diferencia con signo y chip, causa, usuario, fecha y movimientos de ajuste generados. Las causas nuevas serán MERMA, ERROR_DE_CONTEO, DANO y OTRA; VENCIMIENTO no se ofrecerá en conteos nuevos y los históricos se seguirán mostrando | Validación cruzada Ana, CR-002 |
| REQ-BAK-M15 | Ubicuo | El sistema deberá mostrar mensajes de error específicos en español que indiquen el campo o la regla y cómo corregirlo, mantener un espaciado consistente entre campos y títulos, y mostrar como enlace directo una sección del menú que tenga una sola opción visible | Validación cruzada Ana, CR-002 |

---

## 6. Criterios de aceptación (Given/When/Then)

Formato: **Given** contexto · **When** acción · **Then** resultado observable. Los casos de borde se marcan con ◆.

### 6.1 Inventario, producción y ventas (Sprints 2 y 3)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-001.1 | El Panadero está autenticado y hay stock suficiente | Registra una producción | Cada movimiento queda con usuario, fecha-hora y motivo `PRODUCCION` |
| AC-001.2 | El Almacenista registra un ajuste | Deja la causa vacía | El sistema rechaza con «La causa es obligatoria» y no crea el movimiento (RN-05) |
| AC-002.1 | Orden de compra de 5 000 g de harina a 3,20 COP/g; stock actual de harina 0 g | El Almacenista registra la recepción con vencimiento 2027-01-15 | Se crea un lote de 5 000 g con costo 3,20 y vencimiento 2027-01-15, y el stock de harina queda en 5 000 g |
| AC-002.2 ◆ | Orden de compra abierta | El Almacenista registra una recepción con cantidad 0 | El sistema rechaza y no crea lote |
| AC-003.1 | Dos lotes de harina: A vence el 20 de diciembre y B el 10 de diciembre | Se registra una producción que consume harina | El sistema descuenta primero del lote B |
| AC-003.2 | Receta de pan: 1 000 g de harina y 20 g de levadura, con stock suficiente de ambos | El Panadero registra la producción con 10 unidades obtenidas | Se descuentan ambos insumos y el stock del producto sube 10 unidades |
| AC-004.1 | Hay 2 000 g de harina y la receta exige 2 500 g | El Panadero registra la producción | El sistema rechaza con el código `STOCK_INSUFICIENTE` y muestra «Faltan 500 g de harina» |
| AC-004.2 ◆ | Hay 2 500 g de harina y la receta exige 2 500 g | El Panadero registra la producción | El sistema la acepta y el stock de harina queda en 0 g |
| AC-004.3 ◆ | Hay 2 500 g de harina y 0 g de levadura; la receta exige ambos | El Panadero registra la producción | El sistema rechaza por la levadura y la harina sigue en 2 500 g (la operación es atómica) |
| AC-005.1 | Un lote de levadura venció ayer y tiene 500 g | Se registra una producción que usa levadura | El sistema no descuenta del lote vencido e indica que está vencido |
| AC-005.2 ◆ | El único lote de levadura venció ayer y la receta exige 20 g | El Panadero registra la producción | El sistema rechaza con `STOCK_INSUFICIENTE` porque el stock utilizable es 0 |
| AC-006.1 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 000 g | Se consulta la lista de alertas | El insumo aparece en las alertas |
| AC-006.2 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 001 g | Se consulta la lista de alertas | El insumo no aparece |
| AC-007.1 ◆ | Un lote vence dentro de 3 días | Se consulta la lista de alertas por vencimiento | El lote aparece |
| AC-007.2 ◆ | Un lote vence dentro de 4 días | Se consulta la lista de alertas por vencimiento | El lote no aparece |
| AC-009.1 | Existe un movimiento registrado | Cualquier usuario intenta editarlo o eliminarlo (incluso con una petición manual) | El sistema rechaza y el movimiento queda intacto |
| AC-009.2 | Existe un movimiento de salida erróneo de 100 g | El Almacenista lo corrige | Se crea un movimiento contrario de +100 g con causa y el original permanece |
| AC-010.1 | Hay 20 panes en stock de producto terminado | El Cajero registra una venta de 5 | El stock queda en 15 |
| AC-010.2 ◆ | Hay 3 panes en stock | El Cajero intenta vender 4 | El sistema rechaza con `STOCK_INSUFICIENTE` y el stock sigue en 3 |
| AC-011.1 | Producción que consumió 1 000 g de harina a 3,20 COP/g y 20 g de levadura a 40 COP/g, con 10 unidades obtenidas | Se consulta el costo del producto | El costo por unidad es 400 COP ((3 200 + 800) / 10) |
| AC-012.1 | El sistema dice 1 000 g de harina | El Almacenista registra un conteo físico de 950 g con causa «Merma» | Se crea un ajuste de −50 g con la causa y el stock queda en 950 g |
| AC-012.2 ◆ | El sistema dice 1 000 g de harina | El Almacenista registra un conteo físico de 1 000 g | No se crea ajuste |
| AC-012.3 | El sistema dice 1 000 g de harina | El Almacenista registra un conteo de 950 g sin causa | El sistema rechaza (RN-05) |
| AC-013.1 | Un lote de levadura vencido tiene 500 g | El Almacenista lo retira con causa `VENCIMIENTO` | El lote queda en 0 g y se crea el movimiento con la causa |

### 6.2 Acceso, catálogos y consulta (Sprint 1)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-008.1 | El Cajero está autenticado | Intenta registrar un insumo (`POST /insumos/nuevo`) | El sistema responde 403, muestra «Acceso denegado» y guarda un evento `ACCESO_DENEGADO` con usuario, fecha-hora y recurso |
| AC-008.2 | Un visitante sin sesión | Abre `/insumos` | El sistema lo redirige a `/login` |
| AC-015.1 | Existe un Almacenista activo con contraseña válida | Inicia sesión con su correo y contraseña | Entra a `/` y el menú muestra Insumos y no muestra Usuarios ni Proveedores |
| AC-016.1 | Un usuario activo | Inicia sesión con contraseña incorrecta | El sistema muestra «Correo o contraseña incorrectos» y guarda un evento `LOGIN_FALLIDO` |
| AC-016.2 | Una cuenta desactivada con contraseña correcta | Intenta iniciar sesión | El sistema muestra el mismo mensaje «Correo o contraseña incorrectos» |
| AC-016.3 | Un correo que no existe | Intenta iniciar sesión | El sistema muestra el mismo mensaje «Correo o contraseña incorrectos» y guarda un evento `LOGIN_FALLIDO` |
| AC-017.1 | Un usuario con sesión iniciada | Cierra sesión y luego vuelve atrás o abre `/` | El sistema lo redirige a `/login` |
| AC-018.1 | Una cuenta activa | Solicita recuperar la contraseña con su correo | El sistema muestra el mensaje neutro, crea un token que vence a los 30 minutos y escribe el enlace en el log |
| AC-018.2 | Un correo que no existe | Solicita recuperar la contraseña | El sistema muestra el mismo mensaje neutro y no crea token |
| AC-018.3 ◆ | Un token usado o vencido | Intenta restablecer la contraseña con él | El sistema lo rechaza y la contraseña no cambia |
| AC-018.4 | Un token válido | Envía una contraseña nueva válida | La contraseña cambia (BCrypt), el token queda invalidado y se guarda el evento |
| AC-019.1 | El Administrador autenticado | Crea un usuario con rol PANADERO | El usuario existe con ese único rol y su contraseña guardada empieza con `$2` (BCrypt) |
| AC-019.2 | Ya existe un usuario con ese correo | El Administrador crea otro con el mismo correo | El sistema rechaza con `DATO_DUPLICADO` |
| AC-020.1 | Una cuenta activa con historial | El Administrador la desactiva | La cuenta no puede iniciar sesión y su historial permanece |
| AC-021.1 | Un Comprador autenticado | Abre `/` | El menú muestra Proveedores e Insumos y no muestra Usuarios |
| AC-021.2 | El Administrador autenticado | Abre `/` | El menú muestra Usuarios, Proveedores e Insumos (consulta) |
| AC-022.1 | El Almacenista autenticado | Registra «Harina de trigo», unidad `g`, categoría HARINAS, stock mínimo 5 000 | El insumo se crea con stock 0 |
| AC-022.2 ◆ | El Almacenista autenticado | Registra un insumo con stock mínimo −1 | El sistema rechaza con `DATO_INVALIDO` |
| AC-022.3 ◆ | Existe «Harina de trigo» | El Almacenista registra «harina de TRIGO» | El sistema rechaza con `DATO_DUPLICADO` (sin distinguir mayúsculas) |
| AC-023.1 | El Almacenista autenticado | Registra un insumo con unidad `kg` | El sistema rechaza con «Use g, ml o unidad» (RN-01) |
| AC-024.1 | El Comprador autenticado | Registra el proveedor «Distribuidora Ficticia S.A.S.» con NIT 900000001-1 y teléfono | El proveedor se guarda |
| AC-024.2 ◆ | Existe un proveedor con NIT 900000001-1 | El Comprador registra otro con el mismo NIT | El sistema rechaza con `DATO_DUPLICADO` |
| AC-025.1 | Existen «Harina de trigo», «Harina integral» y «Azúcar» | Un usuario autorizado busca «har» | Aparecen las dos harinas y no el azúcar |
| AC-025.2 | Existen insumos de varias categorías | Un usuario autorizado filtra por LACTEOS_Y_HUEVOS sin texto | Aparecen solo los de esa categoría |
| AC-025.3 ◆ | Ningún insumo contiene «zzz» | Un usuario autorizado busca «zzz» | El sistema muestra «No se encontraron insumos» |
| AC-026.1 | Harina con lote A (20 dic, 1 000 g) y lote B (10 dic, 1 500 g), ambos vigentes | Un usuario autorizado consulta la harina | Muestra stock total 2 500 g y el lote B antes que el A |
| AC-026.2 ◆ | Harina con un lote vencido de 500 g y un lote vigente de 1 000 g | Un usuario autorizado consulta la harina | Stock total 1 500 g, stock utilizable 1 000 g y el lote vencido marcado «Vencido» |
| AC-026.3 ◆ | Un insumo sin lotes | Un usuario autorizado lo consulta | Muestra stock 0 y «Sin lotes registrados» |
| AC-027.1 | Un usuario activo | Inicia sesión con éxito | Se guarda un evento `LOGIN_OK` con usuario y fecha-hora |
| AC-028.1 ◆ | El único Administrador autenticado | Intenta desactivar su propia cuenta | El sistema rechaza y la cuenta sigue activa |

### 6.4 Ventas, alertas y costos (Sprint 3)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-010.1 | Hay 20 panes en stock de producto terminado | El Cajero registra una venta de 5 | El stock queda en 15 |
| AC-010.2 ◆ | Hay 3 panes en stock | El Cajero intenta vender 4 | El sistema rechaza con `STOCK_INSUFICIENTE` y el stock sigue en 3 |
| AC-010.3 ◆ | Una venta con descuento exactamente del 10 % | El Cajero la registra | Se registra directamente y descuenta stock |
| AC-010.4 ◆ | Una venta con descuento del 10,01 % | El Cajero la registra | Queda `PENDIENTE_AUTORIZACION` y no descuenta stock |
| AC-010.5 ◆ | Una venta con descuento del 0 % | El Cajero la registra | Se registra directamente |
| AC-010.6 ◆ | Una venta con descuento del 100 % o más | El Cajero la registra | El sistema la rechaza |
| AC-010.7 ◆ | Hay 5 panes en stock | El Cajero registra una venta de 5 | Se acepta y el stock queda en 0 |
| AC-010.8 ◆ | El Cajero autenticado | Registra una venta con cantidad 0 o negativa | El sistema rechaza con `DATO_INVALIDO` |
| AC-010.9 ◆ | Un producto con precio de venta 0 | El Cajero intenta venderlo | El sistema rechaza la venta |
| AC-006.1 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 000 g | Se consulta la lista de alertas | El insumo aparece en las alertas |
| AC-006.2 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 001 g | Se consulta la lista de alertas | El insumo no aparece |
| AC-006.3 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 000 g | Se consulta la lista de alertas | El insumo aparece por stock bajo |
| AC-006.4 ◆ | Insumo con stock mínimo 5 000 g y stock total 5 001 g | Se consulta la lista de alertas | El insumo no aparece por stock |
| AC-007.1 ◆ | Un lote vence dentro de 3 días | Se consulta la lista de alertas por vencimiento | El lote aparece |
| AC-007.2 ◆ | Un lote vence dentro de 4 días | Se consulta la lista de alertas por vencimiento | El lote no aparece |
| AC-007.3 ◆ | Un lote vencido | Se consulta la lista de alertas por vencimiento | No entra en las alertas por vencimiento |
| AC-011.1 | Producción que consumió 1 000 g de harina a 3,20 COP/g y 20 g de levadura a 40 COP/g, con 10 unidades obtenidas | Se consulta el costo del producto | El costo por unidad es 400 COP ((3 200 + 800) / 10) |
| AC-014.1 | Venta con descuento superior al 10 % | El Cajero la registra | Queda `PENDIENTE_AUTORIZACION` y no descuenta stock |
| AC-014.2 | Venta pendiente con stock suficiente | El Administrador la autoriza | Se descuenta stock y queda `REGISTRADA` |
| AC-014.3 | Venta pendiente sin stock suficiente | El Administrador la autoriza | Se rechaza con `STOCK_INSUFICIENTE` |
| AC-014.4 | Venta pendiente | El Administrador la rechaza | Queda `RECHAZADA` y no descuenta stock |

### 6.4 Mejoras (extras)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M01.1 | Eventos de auditoría existentes | El Administrador filtra por usuario, acción y rango de fechas | Se muestran solo los eventos que cumplen los filtros, del más reciente al más antiguo, con paginación |
| AC-M01.2 ◆ | Un rango de fechas sin resultados | El Administrador consulta la auditoría | Se muestra un estado vacío amable |
| AC-M01.3 ◆ | Más de 25 eventos que cumplen los filtros | El Administrador cambia de página | La paginación conserva usuario, acción, desde y hasta |
| AC-M01.4 ◆ | `desde` posterior a `hasta` | El Administrador envía el filtro | Se muestra un mensaje claro y no se consulta la base |
| AC-M01.5 | Un rol distinto de Administrador autenticado | Abre `/auditoria` | Recibe 403 |
| AC-M01.6 | Eventos con datos de operación | El Administrador consulta la auditoría | No se muestran contraseñas ni hashes en el detalle |
| AC-M02.1 | El Administrador autenticado | Crea un usuario con correo nuevo | El usuario se guarda con contraseña temporal y queda obligado a cambiarla en el primer ingreso |
| AC-M02.2 ◆ | Ya existe un usuario con ese correo | El Administrador crea otro con el mismo correo | El sistema rechaza con `DATO_DUPLICADO` |
| AC-M02.3 ◆ | El único Administrador activo | Intenta desactivarse o quitarse el rol | El sistema rechaza la operación |
| AC-M02.4 | Un usuario autenticado | Cambia su contraseña desde "Mi perfil" | La nueva contraseña queda cifrada con BCrypt |
| AC-M02.5 ? | El Administrador crea un usuario | Se guarda el usuario | La contrase?a temporal se muestra una sola vez en pantalla y no se guarda en claro |
| AC-M02.6 ? | Una cuenta desactivada con contrase?a correcta | Intenta iniciar sesi?n | El sistema muestra ?Correo o contrase?a incorrectos? y guarda `LOGIN_FALLIDO` |
| AC-M02.7 ? | Un usuario con contrase?a temporal pendiente | Inicia sesi?n | Se redirige a `/perfil/contrasena` y no puede usar otras pantallas hasta cambiarla |
| AC-M02.8 | Los usuarios sembrados por `DataSeeder` | Se inspecciona su estado | No quedan obligados a cambiar la contrase?a |
| AC-M02.9 ? | Un usuario en "Mi perfil" | Env?a una contrase?a nueva inv?lida o igual a la actual | El sistema rechaza con `DATO_INVALIDO` |
| AC-M02.10 | Un usuario autenticado | Accede a `/admin/usuarios` o `/perfil` | Solo el Administrador gestiona usuarios; los dem?s reciben 403; todos acceden a su perfil |
| AC-M03.1 | Un Administrador autenticado | Abre la p?gina de inicio | Ve indicadores de inventario, stock bajo, lotes por vencer, producciones del mes, ventas del mes y ventas pendientes, con gr?ficas propias |
| AC-M03.2 | Un Comprador autenticado | Abre la p?gina de inicio | Ve ?rdenes pendientes y recibidas, e insumos con stock bajo |
| AC-M03.3 | Un Almacenista autenticado | Abre la p?gina de inicio | Ve lotes por vencer, lotes vencidos por retirar, conteos del mes y valor del inventario |
| AC-M03.4 | Un Panadero autenticado | Abre la p?gina de inicio | Ve producciones del mes, costo por unidad de la ?ltima producci?n y stock de productos terminados |
| AC-M03.5 | Un Cajero autenticado | Abre la p?gina de inicio | Ve solo sus ventas del d?a y del mes y el stock de producto terminado; no ve insumos, lotes ni costos |
| AC-M03.6 ? | Un usuario sin datos del mes | Abre el dashboard | Todas las cifras aparecen en 0 y no hay error |
| AC-M03.7 ? | Una venta del ?ltimo d?a del mes anterior | Se calculan las ventas del mes | No cuenta en el mes actual |
| AC-M03.8 ? | Una venta `PENDIENTE_AUTORIZACION` o `RECHAZADA` | Se calculan las ventas del mes | No suma a ventas del mes |
| AC-M03.9 ? | Un usuario con preferencia de movimiento reducido | Abre el dashboard | Las gr?ficas no usan animaciones |
| AC-M03.10 | Una gr?fica sin datos | Se renderiza el dashboard | Muestra "A?n no hay datos para mostrar" |
| AC-M03.11 | Un Comprador autenticado | Abre la p?gina de inicio | Ve ?rdenes pendientes, ?rdenes recibidas e insumos con stock bajo |
| AC-M03.12 | Un Almacenista autenticado | Abre la p?gina de inicio | Ve lotes por vencer, lotes vencidos por retirar, conteos del mes y valor del inventario |
| AC-M03.13 | Un Panadero autenticado | Abre la p?gina de inicio | Ve producciones del mes, costo por unidad de la ?ltima producci?n y stock de productos terminados |
| AC-M03.14 | Un Cajero autenticado | Abre la p?gina de inicio | Ve solo sus ventas del d?a y del mes y el stock de producto terminado; no ve insumos, lotes ni costos |
| AC-M03.15 ? | Un usuario sin datos del per?odo | Abre el dashboard | Todas las cifras aparecen en 0 y no hay error |
| AC-M03.16 ? | Una venta del ?ltimo d?a del mes anterior | Se calculan las ventas del mes | No cuenta en el mes actual |
| AC-M03.17 ? | Una venta `PENDIENTE_AUTORIZACION` o `RECHAZADA` | Se calculan las ventas del mes | No suma a ventas del mes |
| AC-M03.18 ? | Un usuario con preferencia de movimiento reducido | Abre el dashboard | Las gr?ficas no usan animaciones |
| AC-M04.1 | Insumos con lotes no vencidos | El Administrador o Almacenista consulta el inventario valorizado | Se muestra stock utilizable, costo promedio ponderado y valor total |
| AC-M04.2 ? | Un insumo sin lotes vigentes | Se consulta el inventario valorizado | Su valor es 0 y no rompe el c?lculo |
| AC-M04.3 | Datos con tildes y comas | Se exporta un CSV | El archivo se descarga en UTF-8 con BOM y abre correctamente en Excel |
| AC-M04.4 | Un rol sin permiso | Intenta exportar o consultar inventario valorizado | Recibe 403 |
| AC-M04.5 | Un kardex con movimientos y filtros activos | Se exporta su CSV | El CSV respeta el rango de fechas y el tipo, y trae encabezado m?s una fila por movimiento |
| AC-M04.6 ? | Un kardex sin movimientos | Se exporta su CSV | El archivo solo trae el encabezado |
| AC-M04.7 | Un listado de ?rdenes con datos | Se exporta su CSV | El archivo trae una fila por l?nea de orden y respeta el rol |
| AC-M04.8 | Un listado de ventas | Se exporta su CSV | El Cajero exporta solo sus ventas y el Administrador exporta todas |
| AC-M04.9 | Un texto que comienza con `=`, `+`, `-` o `@` | Se exporta un CSV | La celda queda protegida con comilla simple inicial |
| AC-M04.10 | Una vista imprimible | Se pulsa "Imprimir" | Se ocultan men?, botones y filtros; aparece encabezado BakerStock, t?tulo, fecha y usuario; las tablas no se cortan |

### 6.5 Navegación lateral (MEJ-05)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M05.1 | Un usuario autenticado | Abre una página autenticada | Ve la barra lateral con solo las secciones y opciones de su rol |
| AC-M05.2 | El Cajero autenticado | Abre el menú | No ve insumos, lotes, costos ni sus nombres en ningún enlace |
| AC-M05.3 | Una opción del menú corresponde a la página actual | Se renderiza la página | La opción tiene `aria-current="page"` y queda resaltada |
| AC-M05.4 | Una sección contiene la opción activa | Se renderiza la página | La sección aparece abierta |
| AC-M05.5 | Un usuario colapsa la barra o abre una sección | Recarga la página | Se conserva el estado guardado |
| AC-M05.6 | Un usuario con preferencia de movimiento reducido | Usa el menú | No hay animaciones de despliegue |

### 6.6 Cambios CR-002 (validación cruzada)

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M11.1 ◆ | El Administrador edita el precio de un producto | Envía 2 000,50 | El sistema rechaza con un mensaje que explica que el precio debe ser un peso entero |
| AC-M11.2 ◆ | El Administrador edita el precio de un producto | Envía 0 | El sistema rechaza con un mensaje que explica que el precio debe ser mayor que 0 |
| AC-M11.3 ◆ | Un producto cuesta 1 999 pesos | El Cajero vende 1 unidad con descuento del 10 % | El total es 1 799 pesos (1 799,1 redondeado HALF_UP) y se guarda 1 799 |
| AC-M11.4 | Un producto cuesta 2 000 pesos | El Cajero vende 3 unidades con descuento del 10 % | El total es 5 400 pesos y se muestra «$5.400», sin decimales |
| AC-M11.5 ◆ | Un costo unitario es 3,20 y otro es 3,00 | Se muestran en una pantalla | `Dinero.costo` muestra «3,20 COP» y «3,00 COP» (el formato conserva los decimales del valor); en CSV, `Dinero.numeroPlano` escribe «3.20» y «3.00» sin separador de miles ni símbolo de moneda |
| AC-M11.6 ◆ | El Administrador edita el precio | Envía 1 999,99 | El sistema rechaza y no guarda el cambio |
| AC-M12.1 ◆ | `bakerstock.compras.monto-sin-autorizacion` vale 0 | El Comprador crea una orden de cualquier monto | La orden queda `PENDIENTE_AUTORIZACION` |
| AC-M12.2 ◆ | El umbral vale 100 000 y la orden suma exactamente 100 000 | El Comprador crea la orden | Queda `AUTORIZADA` sin pasar por el Administrador |
| AC-M12.3 ◆ | El umbral vale 100 000 y la orden suma 100 001 | El Comprador crea la orden | Queda `PENDIENTE_AUTORIZACION` |
| AC-M12.4 ◆ | Una orden está `PENDIENTE_AUTORIZACION` | El Almacenista intenta recibirla | El sistema rechaza la recepción y no crea lotes |
| AC-M12.5 | Una orden está `PENDIENTE_AUTORIZACION` | El Administrador la autoriza | Queda `AUTORIZADA`, se guardan usuario y fecha de decisión, y el Almacenista ya puede recibirla |
| AC-M12.6 ◆ | Una orden está `PENDIENTE_AUTORIZACION` | El Administrador la rechaza con motivo | Queda `RECHAZADA`, se guardan usuario, fecha y motivo, y no se puede recibir ni editar |
| AC-M12.7 ◆ | Una orden está `PENDIENTE_AUTORIZACION` | El Administrador intenta rechazarla sin motivo | El sistema rechaza la decisión y la orden sigue pendiente |
| AC-M12.8 ◆ | Una orden ya fue autorizada o rechazada | El Administrador intenta decidirla otra vez | El sistema rechaza la segunda decisión |
| AC-M12.9 ◆ | Un usuario con rol Cajero, Panadero o Comprador | Intenta autorizar o rechazar una orden | Recibe 403 y se registra `ACCESO_DENEGADO` |
| AC-M12.10 ◆ | Una orden está `RECHAZADA` | El Almacenista intenta recibirla o el Comprador intenta editarla | El sistema rechaza la operación |
| AC-M12.11 | Hay órdenes pendientes o autorizadas sin recibir | El Administrador o el Almacenista abre el menú o el inicio | Ve «Órdenes por autorizar» o «Órdenes por recibir», según su rol |
| AC-M13.1 ◆ | Un producto tiene stock 10 y precio 0 | El Cajero abre el formulario de venta | El producto aparece como no disponible con la razón «Sin precio: el Administrador debe fijarlo» |
| AC-M13.2 ◆ | Hay productos con stock y precio 0 | El Administrador abre las alertas | Ve la alerta «Productos con stock y sin precio» |
| AC-M13.3 | Una producción deja un producto con stock y precio 0 | El Administrador le fija un precio mayor que 0 y el Cajero vuelve a la venta | El producto aparece disponible para vender |
| AC-M13.4 ◆ | Un producto tiene precio 0 y stock mayor que 0 | El Cajero intenta venderlo por una petición manual | El sistema rechaza la venta |
| AC-M13.5 ◆ | El Panadero abre el formulario de producción | El producto de la receta no tiene precio | El formulario muestra un aviso de que el producto no tiene precio |
| AC-M14.1 | Existe un conteo con diferencia | El Almacenista abre `GET /inventario/conteos/{id}` | Ve stock del sistema, cantidad contada, diferencia con signo y chip, causa, usuario, fecha y movimientos de ajuste |
| AC-M14.2 ◆ | El Almacenista abre el formulario de conteo nuevo | Se despliega la lista de causas | Solo aparecen MERMA, ERROR_DE_CONTEO, DANO y OTRA, con el aviso «Los lotes vencidos se retiran en Lotes vencidos» |
| AC-M14.3 ◆ | Existe un conteo histórico con causa VENCIMIENTO | Se consulta su detalle o el listado | El conteo se sigue mostrando con esa causa y no se rompe la pantalla |
| AC-M14.4 ◆ | Un conteo no tuvo diferencia | Se consulta su detalle | Se muestra «Sin diferencia» y no se listan movimientos de ajuste |
| AC-M14.5 ◆ | Un rol distinto de Almacenista o Administrador | Abre `GET /inventario/conteos/{id}` | Recibe 403 |
| AC-M15.1 ◆ | El Almacenista registra un insumo con stock mínimo negativo | Envía el formulario | Se muestra un mensaje en español que nombra el campo y explica que debe ser mayor o igual a 0; no se muestra `DATO_INVALIDO` |
| AC-M15.2 ◆ | El Panadero intenta producir sin stock suficiente | Envía el formulario | Se muestra un mensaje en español con el insumo, lo requerido, lo disponible y lo faltante; no se muestra `STOCK_INSUFICIENTE` |
| AC-M15.3 | Un formulario con varios campos y títulos | Se renderiza en escritorio y en móvil | El espaciado entre campos y títulos es consistente y no hay solapamientos |
| AC-M15.4 ◆ | Un rol tiene una sección del menú con una sola opción visible | Abre el menú | La sección se muestra como enlace directo, sin desplegable |

### 6.7 Mejoras MEJ-06 a MEJ-10 (extras)

#### MEJ-06 — Compra sugerida

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M06.1 | Un insumo tiene stock utilizable 1 000 g y mínimo 1 000 g; el factor objetivo vale 2 | El Comprador abre `GET /compras/sugerida` | Aparece con cantidad sugerida 1 000 g (2 000 − 1 000) y se agrupa por el proveedor de su lote más reciente |
| AC-M06.2 ◆ | Un insumo tiene stock 0, mínimo 500 g, factor 2 y no tiene lotes | El Comprador abre la compra sugerida | Aparece en el grupo «Sin proveedor», sin costo unitario, con cantidad sugerida 1 000 g y el aviso «Elige proveedor al preparar la orden» |
| AC-M06.3 ◆ | Un insumo tiene stock mínimo 0 | El Comprador abre la compra sugerida | No se sugiere |
| AC-M06.4 ◆ | Un insumo está en una orden `PENDIENTE_AUTORIZACION` o `AUTORIZADA` (#N); otras órdenes `RECHAZADAS` o `RECIBIDAS` también existen | El Comprador abre la compra sugerida | Se muestra marcado «Ya hay una orden en curso (#N)» y no se sugiere de nuevo; las órdenes rechazadas o recibidas no lo excluyen |
| AC-M06.5 ◆ | Un insumo tiene stock utilizable 1 001 g y mínimo 1 000 g | El Comprador abre la compra sugerida | No aparece, porque solo se sugieren los que están en el mínimo o por debajo |
| AC-M06.6 ◆ | Un insumo tiene dos lotes de proveedores distintos y el más reciente es del proveedor P con costo 3,20 | El Comprador abre la compra sugerida | Aparece en el grupo del proveedor P, con ese costo unitario, subtotal y total estimado del grupo con `Dinero` en pesos enteros |
| AC-M06.7 ◆ | Un insumo tiene mínimo 500 g, stock utilizable 123,456 g y factor 2 | El Comprador abre la compra sugerida | La cantidad sugerida es 877 g: objetivo 1 000 g menos stock, redondeado hacia arriba al entero |
| AC-M06.8 ◆ | El Comprador pulsa «Preparar orden» en un grupo | Se abre `/compras/nueva` | El proveedor y las líneas aparecen precargados y editables; no se guarda ninguna orden hasta confirmar el flujo normal de compras |
| AC-M06.9 ◆ | El Administrador abre `GET /compras/sugerida` | Consulta la página | Puede ver la sugerencia, pero no ve el botón «Preparar orden» |
| AC-M06.10 ◆ | Almacenista, Panadero o Cajero abre `GET /compras/sugerida` | Consulta la ruta | Recibe 403 |
| AC-M06.11 ◆ | No hay insumos con stock bajo | El Comprador abre la compra sugerida | Se muestra un estado vacío amable |
| AC-M06.12 ◆ | El factor objetivo se cambia a 3 | El Comprador abre la compra sugerida | La cantidad sugerida usa el nuevo factor y se redondea hacia arriba al entero |

#### MEJ-07 — Cobertura de stock y pérdidas por vencimiento

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M07.1 | Un insumo consumió 30 000 g en los últimos 30 días (1 000 g/día) y tiene 9 000 g utilizables | Se consulta el insumo en listado, detalle o alertas | Ve «Alcanza para ~9 días» en chip ámbar (de 7 a menos de 14) |
| AC-M07.2 ◆ | Un insumo tiene exactamente 7 días de cobertura | Se muestra la cobertura | El chip es ámbar |
| AC-M07.3 ◆ | Un insumo tiene exactamente 14 días de cobertura | Se muestra la cobertura | El chip es verde |
| AC-M07.4 ◆ | Un insumo no tuvo salidas por producción en 30 días | Se muestra la cobertura | Dice «Sin consumo reciente» y no se calcula |
| AC-M07.5 ◆ | En los últimos 30 días hay un ajuste de conteo y un retiro, pero no producción | Se calcula el consumo promedio | El ajuste y el retiro no cuentan |
| AC-M07.6 | En el mes actual se retiraron 5 kg de un lote a 3,20 y 2 kg de otro a 4,00 | El Administrador abre el dashboard | Ve pérdidas por vencimiento de $24.000 y 2 lotes |
| AC-M07.7 ◆ | En el mes actual no hubo retiros por vencimiento | Se consulta el dashboard | El valor es 0, la cantidad de lotes es 0 y se muestra un mensaje amable |
| AC-M07.8 ◆ | Un retiro por vencimiento fue el último día del mes anterior | Se consultan las pérdidas del mes actual | No se suma |
| AC-M07.9 | El Administrador, Comprador, Almacenista o Panadero consulta insumos, detalle o alertas | Se renderiza la vista | Ve la cobertura; el Cajero no la ve en ninguna pantalla ni ve insumos |
| AC-M07.10 ◆ | Muchos insumos con movimientos | Se consulta el listado | La cobertura se calcula con una sola consulta agregada (`SUM`, `GROUP BY`) por insumo, sin N+1, y ese mismo cálculo se reutiliza en detalle y alertas |
| AC-M07.11 ◆ | El stock utilizable es 0 y hay consumo reciente | Se muestra la cobertura | Dice «Alcanza para ~0 días» en chip rojo |
| AC-M07.12 ◆ | La cobertura exacta es menor que 7 días | Se redondea hacia abajo al día entero | El texto usa ese entero y el chip es rojo |
| AC-M07.13 ◆ | Hay una salida por producción 31 días atrás | Se calcula la cobertura | No entra en la ventana de 30 días calculada con el `Clock` inyectado (`America/Bogota`); el promedio es total ÷ 30 |
| AC-M07.14 | Se consultan los umbrales de color | Se leen las propiedades | `bakerstock.cobertura.dias-critico=7` y `bakerstock.cobertura.dias-alerta=14` deciden rojo/ámbar/verde |
| AC-M07.15 | El panel de pérdidas se renderiza para Administrador y Almacenista | Se abre el dashboard | Muestra el importe con `Dinero` en pesos enteros, la cantidad de lotes retirados y un enlace a `/lotes/vencidos` |
| AC-M07.16 ◆ | El `Clock` fijo cambia de mes | Se consultan las pérdidas | Solo cuentan los retiros con motivo `RETIRO`, causa `VENCIMIENTO` y fecha en el mes actual |
| AC-M07.17 | La cobertura y las pérdidas se ven en móvil y modo oscuro | Se renderizan las vistas | Los chips y la tarjeta conservan contraste y disposición adaptable |

#### MEJ-08 — Trazabilidad de lote

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M08.1 | Un lote tiene una recepción con proveedor y orden de compra | El Almacenista abre `GET /lotes/{id}/trazabilidad` | Ve insumo, número, vencimiento, cantidad inicial y actual, y la recepción con proveedor, orden, fecha, cantidad y costo |
| AC-M08.2 | El lote fue consumido por una producción | Se consulta su trazabilidad | La línea de tiempo muestra producción, receta, fecha, cantidad consumida y el saldo del lote después del evento |
| AC-M08.3 | El lote tiene ajustes de conteo y un retiro | Se consulta su trazabilidad | Aparecen los ajustes y el retiro con su saldo resultante |
| AC-M08.4 | El lote fue usado por varias producciones | Se consulta la sección «Producciones que usaron este lote» | Se muestra el total consumido y los productos obtenidos |
| AC-M08.5 ◆ | El lote sembrado por el seeder no tiene orden de compra | Se consulta su trazabilidad | La recepción se muestra como «Saldo inicial» |
| AC-M08.6 ◆ | Un lote no tiene movimientos | Se consulta su trazabilidad | Se muestra el encabezado y un estado vacío en la línea de tiempo |
| AC-M08.7 ◆ | El lote no existe | Se abre su trazabilidad | El sistema responde 404 |
| AC-M08.8 ◆ | Un rol distinto de Administrador o Almacenista | Abre la trazabilidad del lote | Recibe 403 |
| AC-M08.9 | Hay enlaces en el detalle del insumo y el kardex | El usuario autorizado pulsa «Trazabilidad» | Llega a la línea de tiempo del lote |
| AC-M08.10 ◆ | El lote tiene varios movimientos | Se recorre la línea de tiempo | El saldo después de cada evento coincide con la cantidad actual del lote |

#### MEJ-09 — Calendario de vencimientos

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M09.1 | El Administrador abre `GET /lotes/calendario?mes=2026-11` | Se renderiza el calendario | La cuadrícula va de lunes a domingo y el día de hoy aparece resaltado |
| AC-M09.2 | Un día tiene 2 lotes vigentes que vencen ese día | Se renderiza el calendario | El día muestra un chip con la cantidad 2 |
| AC-M09.3 ◆ | Hay un lote vencido, uno que vence en 3 días y uno que vence en 10 días | Se renderiza el calendario | Se muestran chips rojo, ámbar y verde, respectivamente |
| AC-M09.4 | Un día tiene lotes | El usuario pulsa el día | Se abre la lista de lotes con enlace a la trazabilidad si el rol la tiene, o al detalle del insumo |
| AC-M09.5 | El usuario está en un mes | Pulsa mes anterior o siguiente | Navega al mes correspondiente sin perder el rol |
| AC-M09.6 ◆ | El parámetro `mes` es inválido o falta | Se abre el calendario | Cae al mes actual |
| AC-M09.7 ◆ | Un lote tiene cantidad actual 0 | Se renderiza el calendario | No se cuenta ni se muestra |
| AC-M09.8 ◆ | Un mes no tiene lotes por vencer | Se renderiza el calendario | Se muestra un estado vacío amable |
| AC-M09.9 ◆ | Un rol distinto de Administrador, Almacenista o Comprador | Abre el calendario | Recibe 403 |
| AC-M09.10 | El usuario pulsa «Imprimir» | Se imprime el calendario | Se ocultan menú y botones; se muestra el título y el mes |
| AC-M09.11 | Se renderiza el calendario | Se revisan las dependencias | No se usan librerías externas de calendario |
| AC-M09.12 ◆ | Un lote vence hoy, otro en 3 días y otro en 4 días | Se renderiza el calendario | Hoy y 3 días son ámbar; 4 días es verde |
| AC-M09.13 ◆ | Hay un lote ya vencido con cantidad actual mayor que 0 | Se renderiza el calendario | Su día muestra chip rojo y el resumen cuenta 1 en «Ya vencidos» |
| AC-M09.14 ◆ | Hay un lote vencido con cantidad actual 0 | Se renderiza el calendario | No se cuenta, no aparece en el chip ni en la lista del día |
| AC-M09.15 | Dos lotes vigentes vencen el mismo día | Se abre ese día | El chip muestra 2 y la lista muestra ambos lotes |
| AC-M09.16 ◆ | El mes consultado no tiene lotes vigentes | Se renderiza el calendario | Se muestra «No hay lotes por vencer en este mes» y el resumen en 0 |
| AC-M09.17 ◆ | El usuario está en diciembre y pulsa mes siguiente | Navega al mes siguiente | Se muestra enero del año siguiente con sus lotes |
| AC-M09.18 ◆ | Se consulta febrero de un año bisiesto | Se renderiza el calendario | El 29 de febrero existe como día y muestra sus lotes |
| AC-M09.19 ◆ | Falta `mes` o vale `2026-13`, con `Clock` fijo de `America/Bogota` | Se abre el calendario | Se muestra el mes actual del reloj inyectado, sin error 400 |
| AC-M09.20 | Se abre la lista de un día | Se revisan las columnas y enlaces | Aparecen insumo, número de lote, cantidad actual y proveedor; Administrador y Almacenista ven «Trazabilidad», Comprador ve el detalle del insumo |
| AC-M09.21 | Se renderiza el calendario | Se revisa la accesibilidad | La cuadrícula es una tabla con encabezados de lunes a domingo, cada día tiene `aria-label` con fecha y cantidad, los días son enlaces enfocables y no hay animaciones con `prefers-reduced-motion` |
| AC-M09.22 | Se renderiza el calendario | Se revisan tema y tamaño | El calendario respeta el modo oscuro; en pantallas pequeñas pasa a lista por día y conserva la impresión de AC-M09.10 |
| AC-M09.23 | Un rol autorizado está en el menú, en `/lotes/vencidos` o en las alertas por vencimiento | Busca «Calendario» | Encuentra el enlace en el menú de Inventario de los tres roles y botones en ambas pantallas |
| AC-M09.24 ◆ | Se calcula el calendario de un mes | Se instrumenta el repositorio con Mockito | Se invoca una sola consulta agregada por mes y no se consultan lotes por día para contar |

#### MEJ-10 — Pulido de interacción

| ID | Given | When | Then |
|----|-------|------|------|
| AC-M10.1 | Un usuario autenticado está en una vista | Pulsa `Ctrl + K` | Se abre la paleta de búsqueda con el foco en el campo |
| AC-M10.2 ◆ | El usuario está fuera de un campo de texto | Pulsa `/` | Se abre la paleta; si está dentro de un campo, se escribe el carácter |
| AC-M10.3 | La paleta está abierta | Usa flechas, Enter o Escape | Se mueve por los resultados, abre el seleccionado o cierra la paleta |
| AC-M10.4 ◆ | El Cajero abre la paleta | Busca un insumo | Solo ve pantallas permitidas; nunca insumos ni lotes |
| AC-M10.5 ◆ | El Administrador, Comprador, Almacenista o Panadero busca un insumo | Escribe un texto | Se consulta `GET /buscar?q=`, con máximo 8 resultados y solo lo permitido por su rol |
| AC-M10.6 ◆ | La búsqueda no tiene texto o no hay coincidencias | Se abre la paleta | Se muestra un estado vacío amable |
| AC-M10.7 | El navegador soporta View Transitions | Se navega entre páginas | La transición es suave; si no lo soporta, la navegación funciona sin error |
| AC-M10.8 ◆ | El usuario tiene `prefers-reduced-motion` | Navega o ve los contadores del dashboard | No hay animación de transición ni de contadores |
| AC-M10.9 | El Cajero abre el detalle de una venta propia | Pulsa «Imprimir ticket» | Se genera un recibo angosto de 80 mm con los datos de la venta; el Administrador puede hacerlo con cualquier venta |
| AC-M10.10 ◆ | Un rol distinto de Cajero o Administrador | Intenta abrir el ticket de una venta | Recibe 403 |
| AC-M10.11 ◆ | El ticket se imprime | Se revisa la impresión | Se ocultan menú, botones y filtros; el contenido cabe en 80 mm y la regla `@page` vive solo en la plantilla del ticket |
| AC-M10.12 | La paleta está abierta | Se inspecciona el HTML | Tiene `role="dialog"`, `aria-modal`, foco atrapado y `aria-live` para los resultados |
| AC-M10.13 | La barra superior de cualquier rol autenticado | Se inspecciona la página | Hay un botón con icono de lupa (`data-busqueda-abrir`) y la paleta `role="dialog"` con `aria-modal="true"`, campo de búsqueda y lista de resultados |
| AC-M10.14 ◆ | El navegador no carga `bakerstock.js` o este falla | Se usan el menú y el dashboard | Las vistas, enlaces y valores reales siguen funcionando; la paleta permanece oculta y no hay errores bloqueantes |
| AC-M10.15 ◆ | El Cajero consulta `GET /buscar?q=harina` | Se inspecciona la respuesta | Recibe `403`; nunca se devuelven insumos, lotes ni costos |
| AC-M10.16 ◆ | Una persona no autenticada consulta `/buscar?q=harina` | Se inspecciona la respuesta | Es redirigida a `/login` y no obtiene JSON de insumos |
| AC-M10.17 ◆ | La consulta tiene menos de 2 caracteres | Se llama a `/buscar` | Se devuelve una lista vacía sin consultar la base; el JS tampoco pide antes de 2 caracteres |
| AC-M10.18 ◆ | Hay más de 8 insumos que coinciden | Se llama a `/buscar` | Se devuelven máximo 8, ordenados por nombre, con consulta paginada y sin cargar lotes |
| AC-M10.19 ◆ | El nombre de un insumo contiene `<script>` o comillas | Se muestra en la paleta | El cliente usa `textContent`, nunca `innerHTML`, y el texto se ve literal sin ejecutarse |
| AC-M10.20 ◆ | El usuario escribe varias pulsaciones seguidas | Se busca en la paleta | Se esperan 200 ms y se cancela la petición anterior con `AbortController` |
| AC-M10.21 | La paleta está abierta | Se pulsa Escape, Enter o Tab | Escape cierra y devuelve el foco al botón que la abrió; las flechas y Enter recorren y abren resultados; Tab no sale del diálogo |
| AC-M10.22 | Cambia el número de resultados | Se inspecciona la paleta | Un elemento `aria-live="polite"` anuncia «N resultados» o el estado vacío |
| AC-M10.23 ◆ | No hay coincidencias o el campo está vacío | Se abre o se busca en la paleta | Se muestra «Sin resultados para «x»» o «Escribe al menos 2 caracteres para buscar insumos», sin errores |
| AC-M10.24 | El navegador soporta View Transitions | Se navega entre páginas | El CSS declara `@view-transition { navigation: auto; }` con fundido corto; sin soporte la navegación sigue funcionando |
| AC-M10.25 ◆ | El usuario tiene `prefers-reduced-motion: reduce` | Navega o ve el dashboard | No hay animación de transición ni de contadores; la información sigue visible |
| AC-M10.26 | Se abre el dashboard sin JavaScript | Se inspeccionan las tarjetas | El valor real está en el HTML; con JS se anima desde 0 con `data-valor`, `data-formato`, `es-CO` y pesos enteros cuando es dinero |
| AC-M10.27 | El Cajero abre el detalle de una venta propia registrada | Pulsa «Imprimir ticket» | Se abre `/ventas/{id}/ticket` y se lanza la impresión del recibo |
| AC-M10.28 | Se abre el ticket | Se revisa el contenido y el papel | Aparecen BakerStock, número, fecha, cajero, líneas, subtotal, descuento, total con `Dinero` y «Gracias por su compra», en 80 mm monoespaciado, sin menú ni colores; la plantilla declara en su propio `<style>` `@page { size: 80mm auto; margin: 4mm; }` |
| AC-M10.29 ◆ | La venta está pendiente o rechazada | Se abre su ticket | Se muestra un mensaje claro en vez del recibo y no se imprimen líneas como venta válida |
| AC-M10.30 ◆ | El Cajero consulta el ticket de otro cajero | Se abre la ruta | Recibe `403` y no ve los datos de esa venta |
| AC-M10.31 | El Administrador consulta el ticket de cualquier venta registrada | Se abre la ruta | Ve el recibo completo; los demás roles reciben `403` |

### 6.3 No funcionales

| ID | Given | When | Then |
|----|-------|------|------|
| AC-N001.1 | Datos de prueba con 50 insumos y 200 lotes | Se consulta `/insumos/{id}` en el navegador | El tiempo hasta la respuesta completa es menor de 2 s (pestaña Red) |
| AC-N002.1 | Cualquier usuario creado o con contraseña cambiada | Se inspecciona la columna `contrasena_hash` | Empieza con `$2a$`, `$2b$` o `$2y$` y no contiene la contraseña en claro |
| AC-N003.1 | `server.servlet.session.timeout` de la aplicación | Se verifica la configuración | Vale 30 minutos |
| AC-N004.1 ◆ | El Administrador crea un usuario | Usa la contraseña «abc» | El sistema rechaza con `DATO_INVALIDO` |

---

## 7. Fuera del alcance de v1.0

- REQ-BAK-014 y RN-08 quedan definidos por CR-001 y por ADR-008.
- Envío real de correos, recuperación por SMS o doble factor.
- Importación masiva de insumos desde hojas de cálculo.

## 8. Historial

| Versión | Fecha | Cambio | Aprobó |
|---------|-------|--------|--------|
| 1.0 borrador | 2026-11-13 | Primera redacción con base en el documento del docente | Pendiente (Puerta 1) |
| 1.1 | 2026-11-19 | Delta CR-001: descuentos con autorización, alertas del Cajero y precio del producto | ADR-008 (decisión del equipo) |
| 1.2 borrador | 2026-11-28 | Delta CR-002: dinero en pesos enteros, autorización de compras, productos sin precio, detalle de conteos y mensajes específicos | **Aprobación del PO: [pendiente de registrar fecha y evidencia]** |
| 1.3 borrador | 2026-11-28 | Mejoras MEJ-06 a MEJ-10: compra sugerida, cobertura y pérdidas, trazabilidad de lote, calendario de vencimientos y pulido de interacción | **Aprobación del PO: [pendiente de registrar fecha y evidencia]** |
