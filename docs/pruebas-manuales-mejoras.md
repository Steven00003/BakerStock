# Guion de pruebas manuales — Mejoras (extras)

**Estado:** MEJ-10 implementada y probada (suite completa `370/0/0` el 2026-11-29); otras mejoras pendientes de aprobación del PO.

## 0. Arranque con demostración

Para que el dashboard y las ventas de demostración tengan datos:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/bakerstock_db"
$env:DB_USER = "root"
$env:DB_PASSWORD = ""
$env:BAKERSTOCK_SEED_PASSWORD = "<contraseña definida por el equipo>"
$env:BAKERSTOCK_DEMO_ACCESO = "true"
$env:BAKERSTOCK_CARGA_DEMO = "true"
$env:BAKERSTOCK_CARGA_VOLUMEN = "true"
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev -- --bakerstock.carga-demo=true
```

El `DataSeeder` siembra usuarios, insumos, lotes, la receta `Pan francés`, el producto terminado con precio 2000 y stock 20, y un historial de ventas de los últimos 14 días. El stock final del producto queda coherente con las ventas registradas. No se modifica el kardex de insumos.

La contraseña de los usuarios sembrados es la que se define en `BAKERSTOCK_SEED_PASSWORD`; si no se define, se genera una aleatoria y se imprime una sola vez en el log. No se escribe en el repositorio.

## 0. Arranque en local

Usar las mismas instrucciones del guion del Sprint 2: bases `bakerstock_db` y `bakerstock_test`, perfil `dev`, `BAKERSTOCK_SEED_PASSWORD` y, opcionalmente, `BAKERSTOCK_DEMO_ACCESO=true`.

## 1. Visor de auditoría (MEJ-01)

### TC-MEJ-01 — Filtrado por usuario, acción y fechas

- Usuario: `administrador@bakerstock.test`.
- Ruta: `GET /auditoria`.
- Datos de entrada: usuario `almacenista@bakerstock.test`, acción `RECEPCION_COMPRA`, rango de fechas.
- Resultado esperado: solo se muestran los eventos que cumplen los filtros, del más reciente al más antiguo, con paginación.

### TC-MEJ-02 — Rango sin resultados

- Usuario: `administrador@bakerstock.test`.
- Ruta: `GET /auditoria`.
- Resultado esperado: estado vacío amable.

## 2. Administración de usuarios (MEJ-02)

### TC-MEJ-03 — Alta con contraseña temporal

- Usuario: `administrador@bakerstock.test`.
- Ruta: `POST /admin/usuarios/nuevo`.
- Datos de entrada: usuario nuevo con rol PANADERO.
- Resultado esperado: el usuario se guarda con contraseña temporal y queda obligado a cambiarla en el primer ingreso.

### TC-MEJ-04 — Correo duplicado

- Usuario: `administrador@bakerstock.test`.
- Datos de entrada: correo ya existente.
- Resultado esperado: rechazo `DATO_DUPLICADO`.

### TC-MEJ-05 — Último Administrador activo

- Usuario: `administrador@bakerstock.test`.
- Acción: intentar desactivarse o quitarse el rol.
- Resultado esperado: rechazo de la operación.

### TC-MEJ-06 — Mi perfil

- Usuario: cualquier rol.
- Ruta: `GET/POST /perfil`.
- Acción: cambiar la contraseña.
- Resultado esperado: la nueva contraseña queda cifrada con BCrypt.

## 3. Dashboard por rol (MEJ-03)

### TC-MEJ-07 — Dashboard del Administrador

- Usuario: `administrador@bakerstock.test`.
- Ruta: `GET /`.
- Resultado esperado: indicadores de inventario, stock bajo, lotes por vencer, producciones del mes, ventas del mes y ventas pendientes, con gráficas propias.

### TC-MEJ-08 — Dashboard del Cajero

- Usuario: `cajero@bakerstock.test`.
- Ruta: `GET /`.
- Resultado esperado: solo sus ventas del día y del mes y el stock de producto terminado; no ve insumos, lotes ni costos.

## 3. Dashboard por rol (MEJ-03)

### TC-MEJ-13 — Dashboard del Administrador

- Usuario: `administrador@bakerstock.test`.
- Ruta: `GET /`.
- Resultado esperado: indicadores de inventario, stock bajo, lotes por vencer, producciones del mes, ventas del mes y ventas pendientes, con gráficas propias.

### TC-MEJ-14 — Dashboard del Cajero

- Usuario: `cajero@bakerstock.test`.
- Ruta: `GET /`.
- Resultado esperado: solo sus ventas del día y del mes y el stock de producto terminado; no ve insumos, lotes ni costos.

### TC-MEJ-15 — Sin datos

- Usuario: cualquier rol.
- Resultado esperado: todas las cifras en 0 y mensaje “Aún no hay datos para mostrar”.

## 4. Inventario valorizado y exportaciones (MEJ-04)

### TC-MEJ-09 — Inventario valorizado

- Usuario: `administrador@bakerstock.test` o `almacenista@bakerstock.test`.
- Ruta: `GET /inventario/valorizado`.
- Resultado esperado: stock utilizable, costo promedio ponderado y valor total por insumo.

### TC-MEJ-10 — Insumo sin lotes vigentes

- Usuario: `administrador@bakerstock.test` o `almacenista@bakerstock.test`.
- Resultado esperado: valor 0 y sin error.

### TC-MEJ-11 — Exportación CSV

- Usuario: rol autorizado.
- Ruta: `GET /inventario/valorizado.csv`, `/insumos/{id}/kardex.csv`, `/compras.csv` o `/ventas.csv`.
- Resultado esperado: descarga en UTF-8 con BOM, con tildes y comas respetadas.

### TC-MEJ-12 — Rol sin permiso

- Usuario: rol no autorizado.
- Resultado esperado: `403`.

## 5. Compra sugerida (MEJ-06)

### TC-MEJ-16 — Insumo en el mínimo

- Usuario: `comprador@bakerstock.test`.
- Ruta: `GET /compras/sugerida`.
- Datos: insumo con stock utilizable 1 000 g y mínimo 1 000 g; factor objetivo 2.
- Resultado esperado: aparece con cantidad sugerida 1 000 g, agrupado por el proveedor del lote más reciente.

### TC-MEJ-17 — Insumo sin lotes

- Usuario: `comprador@bakerstock.test`.
- Datos: insumo con stock 0, mínimo 500 g y sin lotes.
- Resultado esperado: aparece en el grupo «Sin proveedor», sin costo y con cantidad 1 000 g.

### TC-MEJ-16a — Proveedor del lote más reciente y redondeo

- Usuario: `comprador@bakerstock.test`.
- Datos: insumo con dos lotes de proveedores distintos; el más reciente es del proveedor P con costo 3,20; mínimo 500 g y stock utilizable 123,456 g con factor 2.
- Resultado esperado: aparece en el grupo de P con costo 3,20 COP, cantidad sugerida 877 g, subtotal y total del grupo en pesos enteros.

### TC-MEJ-18 — Insumo con orden en curso

- Usuario: `comprador@bakerstock.test`.
- Datos: insumo con stock bajo en una orden `PENDIENTE_AUTORIZACION` o `AUTORIZADA` (#N).
- Resultado esperado: se muestra marcado «Ya hay una orden en curso (#N)» y no se sugiere de nuevo. Las órdenes `RECHAZADAS` o `RECIBIDAS` no lo excluyen.

### TC-MEJ-19 — Preparar orden sin guardar

- Usuario: `comprador@bakerstock.test`.
- Acción: pulsar «Preparar orden» en un grupo y luego cancelar.
- Resultado esperado: `/compras/nueva` abre con proveedor y líneas precargados y editables; no se crea ninguna orden hasta confirmar el flujo normal.

### TC-MEJ-20 — Sin alertas y accesos

- Usuarios: `comprador@bakerstock.test`, `administrador@bakerstock.test`, `cajero@bakerstock.test`.
- Resultado esperado: sin insumos bajo el mínimo se muestra estado vacío; el Administrador consulta pero no ve «Preparar orden»; el Cajero recibe 403. El enlace «Compra sugerida» aparece en el menú y el dashboard del Comprador y en `/alertas` solo para Comprador y Administrador.

## 6. Cobertura de stock y pérdidas (MEJ-07)

### TC-MEJ-21 — Cobertura y chips

- Usuario: `administrador@bakerstock.test`.
- Datos: insumo con 1 000 g utilizables y consumo promedio de 100 g/día.
- Resultado esperado: cobertura de 10 días con chip ámbar; 7 días ámbar y 14 días verde.

### TC-MEJ-22 — Sin consumo reciente

- Usuario: `almacenista@bakerstock.test`.
- Datos: insumo sin movimientos `SALIDA` / `PRODUCCION` en 30 días.
- Resultado esperado: «Sin consumo reciente»; los ajustes y retiros no cuentan.

### TC-MEJ-23 — Pérdidas del mes

- Usuario: `administrador@bakerstock.test` o `almacenista@bakerstock.test`.
- Datos: retiros por `VENCIMIENTO` de 5 kg a 3,20 y 2 kg a 4,00 en el mes actual.
- Resultado esperado: 24 000 pesos y 2 lotes; un retiro del mes anterior no suma.

### TC-MEJ-24 — Cajero sin cobertura

- Usuario: `cajero@bakerstock.test`.
- Rutas: `/insumos`, `/alertas` y dashboard.
- Resultado esperado: no ve cobertura, lotes, insumos ni costos.

## 7. Trazabilidad de lote (MEJ-08)

### TC-MEJ-25 — Línea de tiempo completa

- Usuario: `almacenista@bakerstock.test`.
- Ruta: `GET /lotes/{id}/trazabilidad`.
- Datos: lote con recepción, dos producciones, un ajuste de conteo y un retiro por vencimiento.
- Resultado esperado (AC-M08.1 a AC-M08.4, AC-M08.7, AC-M08.10): encabezado con insumo, número, proveedor, recepción, vencimiento, cantidades inicial/actual y costo unitario; línea de tiempo cronológica con el saldo del lote tras cada evento; chips verde (entradas), rojo (producciones y retiros) y ámbar (ajustes); sección «Producciones que usaron este lote» con receta, fecha, cantidad consumida, unidades obtenidas, total consumido y costo en `Dinero.costo()`; el último saldo cuadra con la cantidad actual.
- Comprobación adicional: los enlaces «Ver orden #N», «Ver producción #N» y «Ver conteo #N» abren las pantallas correspondientes; el botón «Imprimir» genera una vista limpia sin menú ni botones.

### TC-MEJ-26 — Lote de saldo inicial

- Usuario: `administrador@bakerstock.test`.
- Datos: lote sembrado por el seeder sin orden de compra.
- Resultado esperado (AC-M08.5): la recepción se muestra como «Saldo inicial» y no aparece ningún texto de orden de compra para ese evento.

### TC-MEJ-27 — Lote vacío, inexistente y accesos

- Usuario: `almacenista@bakerstock.test`.
- Resultado esperado (AC-M08.6, AC-M08.8, AC-M08.9): un lote sin movimientos muestra el encabezado y «No hay movimientos para este lote»; un id inexistente responde 404; Comprador, Panadero y Cajero reciben 403 en la ruta.
- Acceso: desde el detalle del insumo y desde el kardex debe aparecer el enlace «Trazabilidad» en cada lote/movimiento con lote, y al abrirlo se muestra esta misma pantalla.

## 8. Calendario de vencimientos (MEJ-09)

### TC-MEJ-28 — Cuadrícula y chips

- Usuario: `comprador@bakerstock.test`.
- Ruta: `GET /lotes/calendario?mes=2026-11`.
- Datos: lotes vencidos, próximos a 3 días y con más de 3 días, y un lote con cantidad 0.
- Resultado esperado: cuadrícula lunes a domingo, hoy resaltado, chips rojo/ámbar/verde y el lote en 0 no aparece.
- Bordes (AC-M09.12, AC-M09.13): vence hoy o en 3 días es ámbar; en 4 días es verde; vencido con saldo es rojo y suma en «Ya vencidos».

### TC-MEJ-29 — Mes inválido y navegación

- Usuario: `almacenista@bakerstock.test`.
- Acción: abrir `?mes=2026-99` y usar mes anterior/siguiente.
- Resultado esperado: el mes inválido o ausente cae al actual; la navegación cambia de mes sin perder el rol.
- Casos adicionales (AC-M09.8, AC-M09.17, AC-M09.18): un mes sin lotes muestra «No hay lotes por vencer en este mes» y resumen en 0; de diciembre se pasa a enero del año siguiente; febrero bisiesto incluye el 29.

### TC-MEJ-30 — Día, impresión y accesos

- Usuario: `administrador@bakerstock.test`.
- Acción: pulsar un día y luego «Imprimir».
- Resultado esperado: lista de lotes con insumo, número, cantidad actual y proveedor; Administrador y Almacenista ven «Trazabilidad», Comprador ve el detalle del insumo; la impresión oculta menú y botones; Panadero y Cajero reciben 403.
- Accesibilidad y adaptación (AC-M09.21, AC-M09.22): tabla con encabezados de lunes a domingo, `aria-label` con fecha y cantidad, días enfocables con teclado; sin animaciones con `prefers-reduced-motion`; en móvil la cuadrícula pasa a lista por día y el modo oscuro conserva los chips.

## 9. Pulido de interacción (MEJ-10)

### TC-MEJ-03b — Dashboard por rol (corrección)

- Auditoría CSS: todas las clases propias usadas en las plantillas tienen regla en `bakerstock.css`; las clases de Bootstrap y Bootstrap Icons se documentan como excepciones.
- Gráficas: barras proporcionales con porcentaje 0-100 y mínimo visible 2%; importes con `Dinero`; fechas cortas; título en cada barra; tablas alternativas para lectores; "Ventas del mes" para Administrador y "Mis ventas" para Cajero.

- Usuario: cada rol.
- Ruta: `GET /`.
- Resultado esperado: cada rol ve solo sus tarjetas; el saludo usa el nombre del usuario; no aparece `null`; las tarjetas usan `dashboard__grid` y `tarjeta-metrica`; modo claro, oscuro y móvil funcionan; con `prefers-reduced-motion` no hay animaciones.

### TC-MEJ-31 — Búsqueda rápida

- Usuarios: `administrador@bakerstock.test`, `comprador@bakerstock.test`, `almacenista@bakerstock.test`, `panadero@bakerstock.test` y `cajero@bakerstock.test`.
- Acción: `Ctrl + K`, `/`, flechas, Enter y Escape.
- Resultado esperado: la paleta abre, navega y cierra con teclado; los cuatro primeros roles encuentran pantallas e insumos (máximo 8); el Cajero solo encuentra pantallas y nunca insumos ni lotes.

### TC-MEJ-32 — Movimiento reducido

- Usuario: cualquier rol con `prefers-reduced-motion`.
- Acción: navegar entre páginas y abrir el dashboard.
- Resultado esperado: no hay transición ni contadores animados; la navegación y las cifras funcionan.

### TC-MEJ-33 — Ticket de venta

- Usuario: `cajero@bakerstock.test` con una venta propia, y `administrador@bakerstock.test` con cualquier venta.
- Ruta: `GET /ventas/{id}/ticket`.
- Resultado esperado: recibo angosto de 80 mm con los datos de la venta; al imprimir se ocultan menú y botones.

### TC-MEJ-34 — Ticket sin permiso

- Usuarios: `comprador@bakerstock.test`, `almacenista@bakerstock.test` y `panadero@bakerstock.test`.
- Resultado esperado: 403 al intentar abrir el ticket de una venta.

### TC-MEJ-35 — Mensajes específicos y páginas de error

- Usuario: `almacenista@bakerstock.test`.
- Rutas: `/insumos/nuevo`, `/proveedores/nuevo`, `/produccion/nueva`, `/ventas/nueva`, `/inventario/conteos/nuevo`, `/compras/{id}/recepcion`, `/perfil/contrasena`, `/productos/{id}/precio`.
- Acción: enviar formularios con datos inválidos o insuficientes.
- Resultado esperado: cada error aparece junto al campo, el texto explica qué falló, por qué y cómo corregirlo; los números llevan separador de miles y unidad; no se muestra ningún código interno (`DATO_INVALIDO`, `STOCK_INSUFICIENTE`, etc.); al haber varios errores se muestra un resumen arriba; las páginas 403, 404 y 500 tienen mensaje claro y botón de retorno.

### TC-MEJ-36 — Dinero y menú

- Usuario: cada rol.
- Rutas: `/`, `/productos`, `/ventas`, `/produccion`, `/inventario/valorizado`.
- Resultado esperado: el dinero se muestra con separador de miles y sin decimales (`$2.000`); los costos unitarios muestran hasta 2 decimales solo cuando los tienen; las secciones del menú con una sola opción visible se muestran como enlace directo sin desplegable.

### TC-MEJ-37 � Productos con stock y sin precio

- Usuarios: panadero@bakerstock.test, dministrador@bakerstock.test y cajero@bakerstock.test.
- Acci�n: crear una receta, producir para generar stock y abrir /ventas/nueva como Cajero; despu�s fijar precio como Administrador y volver a abrir el formulario.
- Resultado esperado: la producci�n muestra el aviso �Este producto a�n no tiene precio; no se podr� vender hasta que el Administrador lo fije� con enlace para el Administrador; el producto con stock aparece en el formulario deshabilitado con �Sin precio: el Administrador debe fijarlo�; al fijar precio se habilita y se puede vender; /alertas y el inicio del Administrador muestran �Productos con stock y sin precio� con enlace a /productos/{id}/precio; el Cajero ve solo el aviso, sin enlace de edici�n, insumos ni lotes.

### TC-MEJ-38 � Detalle de conteos y causa VENCIMIENTO

- Usuarios: lmacenista@bakerstock.test y dministrador@bakerstock.test.
- Rutas: /inventario/conteos, /inventario/conteos/nuevo y /inventario/conteos/{id}.
- Resultado esperado: el listado permite filtrar por insumo, fechas y tipo de diferencia, con paginaci�n y n�meros con miles y unidad; �Ver detalle� abre insumo, fecha, usuario, sistema, contado, diferencia con signo y chip, causa y movimientos de ajuste (lote, cantidad y saldo); la causa VENCIMIENTO no aparece en el formulario y un POST con esa causa se rechaza con el aviso de Lotes vencidos; los conteos hist�ricos con VENCIMIENTO siguen visibles.

### TC-MEJ-39 - Cobertura de stock

- Usuarios: administrador@bakerstock.test, comprador@bakerstock.test, almacenista@bakerstock.test y panadero@bakerstock.test.
- Rutas: /insumos, /insumos/{id} y /alertas.
- Resultado esperado: cada insumo muestra cuantos dias alcanza su stock utilizable segun el consumo de SALIDA con motivo PRODUCCION de los ultimos 30 dias; sin consumo dice "Sin consumo reciente"; con stock 0 dice "Alcanza para ~0 dias"; el texto redondea hacia abajo, por ejemplo "Alcanza para ~9 dias"; el chip es rojo con menos de 7 dias, ambar de 7 a menos de 14 y verde desde 14; los umbrales se leen de bakerstock.cobertura.dias-critico y bakerstock.cobertura.dias-alerta; el Cajero no ve esta informacion ni insumos.

### TC-MEJ-40 - Perdidas por vencimiento en el dashboard

- Usuarios: administrador@bakerstock.test y almacenista@bakerstock.test.
- Ruta: /.
- Resultado esperado: la tarjeta de perdidas muestra el importe del mes (suma de cantidad por costo unitario de los retiros por vencimiento) con formato Dinero, el numero de lotes retirados ("1 lote retirado" o "2 lotes retirados") y un enlace a /lotes/vencidos; sin retiros dice "Sin retiros este mes" y "0 lotes"; al cambiar de mes con el reloj fijo solo cuenta el mes actual; los demas roles no ven la tarjeta.

### TC-MEJ-41 - Entradas al calendario de vencimientos

- Usuarios: administrador@bakerstock.test, almacenista@bakerstock.test y comprador@bakerstock.test.
- Rutas: menu de Inventario, /lotes/vencidos y la seccion «Lotes por vencer» de /alertas.
- Resultado esperado (AC-M09.23): los tres roles ven «Calendario» en el menu de Inventario y pueden abrirlo; desde lotes vencidos y desde las alertas de vencimiento hay un boton/enlace al calendario; panadero y cajero no ven la opcion y reciben 403 si fuerzan la ruta.

