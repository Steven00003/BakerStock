# Guion de pruebas manuales — Sprint 2 (inventario, producción y ajustes)

**Estado:** guion ejecutable sobre el código del Sprint 2 ya implementado. No modifica código.

## 0. Arranque en local

1. Crear las bases de datos en MySQL (XAMPP o equivalente):

```sql
DROP DATABASE IF EXISTS bakerstock_db;
DROP DATABASE IF EXISTS bakerstock_test;
CREATE DATABASE bakerstock_db CHARACTER SET utf8mb4;
CREATE DATABASE bakerstock_test CHARACTER SET utf8mb4;
```

2. Definir las variables de entorno (PowerShell):

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/bakerstock_db"
$env:DB_USER = "root"
$env:DB_PASSWORD = ""
$env:BAKERSTOCK_SEED_PASSWORD = "<contraseña definida por el equipo>"
# Opcional, solo para la sustentación:
$env:BAKERSTOCK_DEMO_ACCESO = "true"
```

La contraseña de los usuarios sembrados es la que se define en `BAKERSTOCK_SEED_PASSWORD`. Si no se define, el `DataSeeder` genera una aleatoria y la imprime una sola vez en el log. No se escribe en el repositorio.

3. Arrancar la aplicación:

```powershell
.\mvnw.cmd spring-boot:run -Dspring-boot.run.profiles=dev
```

4. Abrir la aplicación en `http://localhost:8118`.

5. Usuarios sembrados por `DataSeeder`:

| Correo | Rol |
|---|---|
| `administrador@bakerstock.test` | ADMINISTRADOR |
| `comprador@bakerstock.test` | COMPRADOR |
| `almacenista@bakerstock.test` | ALMACENISTA |
| `panadero@bakerstock.test` | PANADERO |
| `cajero@bakerstock.test` | CAJERO |

6. Insumos y lotes sembrados de ejemplo:

| Insumo | Unidad | Stock total | Lotes |
|---|---|---:|---|
| `Harina de trigo` | g | 45 000 g | `HAR-001`: 20 000 g, vencido hace 10 días; `HAR-002`: 25 000 g, vence en 90 días |
| `Harina integral` | g | 0 g | Sin lotes |
| `Azúcar refinada` | g | 30 000 g | `AZU-001`: 30 000 g, vence en 200 días |
| `Levadura seca` | g | 1 500 g | `LEV-001`: 1 500 g, vence en 3 días |
| `Mantequilla` | g | 8 000 g | `MAN-001`: 8 000 g, vence en 45 días |
| `Leche entera` | ml | 0 ml | Sin lotes |
| `Huevo fresco` | unidad | 150 unidades | `HUE-001`: 150 unidades, vence en 12 días |
| `Bolsa de papel` | unidad | 0 unidades | Sin lotes |

Proveedores sembrados:

- `Distribuidora de Harinas del Valle S.A.S.` (NIT `900123456-1`)
- `Humedos y Lacteos Andinos S.A.S.` (NIT `900234567-2`)
- `Empaques de Papel Sol Ltda.` (NIT `900345678-3`)

Con `--bakerstock.carga-demo=true` se completan 50 insumos y 200 lotes para medir NFR-BAK-001.

## 1. Rutas definitivas del Sprint 2

| Función | Ruta | Roles permitidos |
|---|---|---|
| Listar órdenes | `GET /compras` | COMPRADOR, ADMINISTRADOR |
| Nueva orden | `GET/POST /compras/nueva` | COMPRADOR |
| Detalle de orden | `GET /compras/{id}` | COMPRADOR, ADMINISTRADOR, ALMACENISTA |
| Registrar recepción | `GET/POST /compras/{id}/recepcion` | ALMACENISTA |
| Listar recetas | `GET /recetas` | PANADERO, ADMINISTRADOR |
| Nueva receta | `GET/POST /recetas/nueva` | PANADERO |
| Detalle de receta | `GET /recetas/{id}` | PANADERO, ADMINISTRADOR |
| Listar producciones | `GET /produccion` | PANADERO, ADMINISTRADOR |
| Nueva producción | `GET/POST /produccion/nueva` | PANADERO |
| Kardex de insumo | `GET /insumos/{id}/kardex` | ADMINISTRADOR, ALMACENISTA |
| Listar conteos | `GET /inventario/conteos` | ALMACENISTA, ADMINISTRADOR |
| Nuevo conteo | `GET/POST /inventario/conteos/nuevo` | ALMACENISTA |
| Listar lotes vencidos | `GET /lotes/vencidos` | ALMACENISTA, ADMINISTRADOR |
| Retirar lote vencido | `POST /lotes/{id}/retiro` | ALMACENISTA |

Todo rol no listado recibe `403` y se registra `ACCESO_DENEGADO`. Un visitante sin sesión se redirige a `/login`.

## 2. Órdenes de compra (HU de órdenes, REQ-BAK-002)

### TC-S2-01 — Recepción correcta crea lote y suma stock (AC-002.1, AC-001.1)

- Usuario: `comprador@bakerstock.test` crea la orden; `almacenista@bakerstock.test` recibe.
- Ruta: `POST /compras/nueva`, luego `POST /compras/{id}/recepcion`.
- Datos de entrada:
  - Orden: proveedor `Distribuidora de Harinas del Valle S.A.S.`, fecha actual, detalle `Harina de trigo` 5 000 g a 3,20 COP/g.
  - Recepción: cantidad 5 000, costo 3,20, vencimiento `2027-01-15`.
- Resultado esperado:
  - La orden queda `PENDIENTE` y luego `RECIBIDA`.
  - Se crea un lote de 5 000 g con costo 3,20 y vencimiento `2027-01-15`.
  - El stock de `Harina de trigo` pasa de 45 000 g a 50 000 g.
  - Se registra un movimiento `ENTRADA` / `RECEPCION` con usuario, fecha-hora y motivo.

### TC-S2-02 — Recepción con cantidad cero se rechaza (AC-002.2)

- Usuario: `almacenista@bakerstock.test`.
- Ruta: `POST /compras/{id}/recepcion`.
- Datos de entrada: igual que TC-S2-01, pero cantidad recibida 0.
- Resultado esperado:
  - Rechazo con `DATO_INVALIDO`.
  - No se crea lote ni movimiento.
  - La orden sigue `PENDIENTE`.

### TC-S2-03 — Recepción por un rol no autorizado se rechaza (REQ-BAK-008, AC-008.1)

- Usuarios: `cajero@bakerstock.test`, `comprador@bakerstock.test`, `panadero@bakerstock.test`, `administrador@bakerstock.test`.
- Ruta: `GET/POST /compras/{id}/recepcion`.
- Resultado esperado: `403`, página “Acceso denegado” y evento `ACCESO_DENEGADO`.

### TC-S2-04 a TC-S2-07 — Validaciones de la orden (REQ-BAK-002)

- Usuario: `comprador@bakerstock.test`.
- Ruta: `POST /compras/nueva`.
- Casos:
  - Orden sin detalles: rechazo con `DATO_INVALIDO`.
  - Mismo insumo repetido: rechazo con `DATO_DUPLICADO`.
  - Cantidad 0 o negativa: rechazo con `DATO_INVALIDO`.
  - Costo unitario negativo o no enviado: rechazo con `DATO_INVALIDO`.
- Resultado esperado: no se guarda la orden y los datos permanecen sin cambios.

## 3. Producción con FEFO (HU-12, REQ-BAK-003, REQ-BAK-004, REQ-BAK-005)

### TC-S2-08 — Producción consume primero el lote vigente de vencimiento más próximo (AC-003.1)

- Usuario: `panadero@bakerstock.test`.
- Ruta: `POST /produccion/nueva`.
- Preparación: receta `Pan de prueba` con 1 000 g de `Harina de trigo` y rendimiento 10 unidades. La harina tiene `HAR-001` vencido y `HAR-002` vigente.
- Datos de entrada: cantidad obtenida 10.
- Resultado esperado:
  - Se descuentan 1 000 g de `HAR-002`.
  - `HAR-001` sigue en 20 000 g.
  - El stock utilizable de `Harina de trigo` pasa de 25 000 g a 24 000 g.
  - Se registra un movimiento `SALIDA` / `PRODUCCION`.

### TC-S2-09 — Stock exacto se acepta (AC-004.2)

- Usuario: `panadero@bakerstock.test`.
- Preparación: receta con 1 500 g de `Levadura seca` y rendimiento 1, usando el lote `LEV-001` de 1 500 g.
- Datos de entrada: cantidad obtenida 1.
- Resultado esperado:
  - Producción aceptada.
  - Stock de `Levadura seca` queda en 0 g.

### TC-S2-10 — Stock insuficiente se rechaza y no descuenta (AC-004.1, AC-004.3)

- Usuario: `panadero@bakerstock.test`.
- Preparación: receta con 30 000 g de `Harina de trigo` y rendimiento 10, con stock utilizable de 25 000 g.
- Datos de entrada: cantidad obtenida 10.
- Resultado esperado:
  - Rechazo con `STOCK_INSUFICIENTE`.
  - Mensaje con insumo, requerido, disponible y faltante.
  - El stock de `Harina de trigo` sigue en 45 000 g totales / 25 000 g utilizables.

### TC-S2-11 — Operación atómica (AC-004.3)

- Usuario: `panadero@bakerstock.test`.
- Preparación: receta con 25 000 g de `Harina de trigo` y 2 000 g de `Levadura seca`, con solo 1 500 g de levadura.
- Datos de entrada: cantidad obtenida 10.
- Resultado esperado:
  - Rechazo por falta de levadura.
  - El stock de `Harina de trigo` no se descuenta.

### TC-S2-12 — Lote vencido excluido (AC-005.1, AC-005.2)

- Usuario: `panadero@bakerstock.test`.
- Preparación: receta con 1 000 g de `Harina de trigo`. La harina tiene `HAR-001` vencido y `HAR-002` vigente.
- Datos de entrada: cantidad obtenida 10.
- Resultado esperado:
  - La producción se acepta usando `HAR-002`.
  - `HAR-001` sigue en 20 000 g.
  - El sistema indica que el lote vencido fue excluido.

### TC-S2-13 — Producción por rol no autorizado (REQ-BAK-008)

- Usuarios: `cajero@bakerstock.test`, `comprador@bakerstock.test`, `almacenista@bakerstock.test`, `administrador@bakerstock.test`.
- Ruta: `GET/POST /produccion/nueva`.
- Resultado esperado: `403` y evento `ACCESO_DENEGADO`.

## 4. Kardex y movimientos inmutables (HU-13, REQ-BAK-009)

### TC-S2-14 — Consulta de kardex (REQ-BAK-009)

- Usuario: `almacenista@bakerstock.test` o `administrador@bakerstock.test`.
- Ruta: `GET /insumos/{id}/kardex`.
- Insumo de ejemplo: `Harina de trigo`.
- Resultado esperado:
  - Se muestran los movimientos `SALDO_INICIAL` de `HAR-001` y `HAR-002`, ordenados cronológicamente.
  - Stock actual: 45 000 g.
  - Total de entradas: 45 000 g.

### TC-S2-15 — Kardex denegado a otros roles (REQ-BAK-008)

- Usuarios: `comprador@bakerstock.test`, `panadero@bakerstock.test`, `cajero@bakerstock.test`.
- Ruta: `GET /insumos/{id}/kardex`.
- Resultado esperado: `403`.

### TC-S2-16 — Movimiento inmutable (AC-009.1)

- Usuario: `almacenista@bakerstock.test`.
- Acción: intentar editar o eliminar un movimiento existente mediante una petición manual.
- Resultado esperado: rechazo y movimiento original intacto.

### TC-S2-17 — Corrección con movimiento contrario (AC-009.2)

- Usuario: `almacenista@bakerstock.test`.
- Acción: registrar un movimiento contrario de +100 g con causa.
- Resultado esperado: se crea un nuevo movimiento y el original permanece.

## 5. Conteo físico y ajustes (REQ-BAK-012)

### TC-S2-18 — Conteo con diferencia genera ajuste (AC-012.1)

- Usuario: `almacenista@bakerstock.test`.
- Ruta: `POST /inventario/conteos/nuevo`.
- Insumo de ejemplo: `Harina de trigo` (stock utilizable 25 000 g).
- Datos de entrada: cantidad contada 24 950, causa `MERMA`.
- Resultado esperado:
  - Se crea un ajuste de −50 g con causa `MERMA`.
  - Stock utilizable pasa a 24 950 g.
  - Se registra un movimiento `AJUSTE` / `CONTEO`.

### TC-S2-19 — Conteo igual no genera ajuste (AC-012.2)

- Usuario: `almacenista@bakerstock.test`.
- Datos de entrada: cantidad contada 25 000.
- Resultado esperado: no se crea ajuste y el stock sigue en 25 000 g.

### TC-S2-20 — Conteo con diferencia sin causa se rechaza (AC-012.3, RN-05)

- Usuario: `almacenista@bakerstock.test`.
- Datos de entrada: cantidad contada 24 950, causa vacía.
- Resultado esperado: rechazo con `DATO_INVALIDO`.

### TC-S2-21 — Sobrante se suma al lote vigente de vencimiento más lejano

- Usuario: `almacenista@bakerstock.test`.
- Insumo de ejemplo: `Harina de trigo`.
- Datos de entrada: cantidad contada 25 100, causa `ERROR_DE_CONTEO`.
- Resultado esperado:
  - El sobrante de 100 g se suma a `HAR-002`.
  - Stock utilizable pasa a 25 100 g.
  - Se registra un movimiento `AJUSTE`.

### TC-S2-22 — Sobrante sin lote vigente se rechaza

- Usuario: `almacenista@bakerstock.test`.
- Preparación: insumo con solo lotes vencidos.
- Resultado esperado: rechazo con mensaje claro.

## 6. Retiro de lotes vencidos (HU-14, REQ-BAK-013)

### TC-S2-23 — Retiro correcto de un lote vencido (AC-013.1)

- Usuario: `almacenista@bakerstock.test`.
- Ruta: `GET /lotes/vencidos` y `POST /lotes/{id}/retiro`.
- Insumo de ejemplo: `Harina de trigo`, lote `HAR-001` vencido con 20 000 g.
- Resultado esperado:
  - `HAR-001` aparece en `/lotes/vencidos`.
  - Tras el retiro, `HAR-001` queda en 0 g.
  - Se crea un movimiento `AJUSTE` / `RETIRO` con causa `VENCIMIENTO`.
  - El stock total de `Harina de trigo` pasa de 45 000 g a 25 000 g.
  - La auditoría registra `RETIRO_VENCIMIENTO`.

### TC-S2-24 — Casos de borde y roles

- Usuario: `almacenista@bakerstock.test`.
- Casos:
  - Un lote que vence hoy no está vencido y no se puede retirar.
  - Un lote vigente se rechaza.
  - Un lote ya en 0 g se rechaza.
  - Tras el retiro, el saldo del último movimiento del kardex coincide con el stock actual.
- Usuarios no autorizados: `comprador@bakerstock.test`, `panadero@bakerstock.test`, `cajero@bakerstock.test` reciben `403`.
- `administrador@bakerstock.test` consulta `/lotes/vencidos` pero no puede retirar.

## 8. Verificaciones transversales:

1. Auditoría: recepciones, producciones, ajustes y retiros dejan movimientos con usuario, fecha-hora y motivo.
2. Inmutabilidad: ningún movimiento se edita ni se elimina.
3. Stock no negativo: en todos los casos de rechazo el stock queda igual al valor anterior.
4. FEFO: siempre se consume primero el lote vigente con vencimiento más próximo; los vencidos se excluyen.
5. Roles: solo el Almacenista registra recepciones, conteos y retiros; solo el Panadero registra producción y recetas; el kardex lo consultan Administrador y Almacenista.
6. Rendimiento: con `--bakerstock.carga-demo=true`, la consulta de un insumo debe responder en menos de 2 s (AC-N001.1).

## 9. Nota sobre accesos denegados

Para cada ruta protegida, repetir al menos:

- Un usuario sin sesión: redirección a `/login` (AC-008.2).
- Un usuario con rol no permitido: `403`, página “Acceso denegado” y evento `ACCESO_DENEGADO` (AC-008.1).
- El rol permitido: operación aceptada o rechazada por regla de negocio, pero nunca por permisos.