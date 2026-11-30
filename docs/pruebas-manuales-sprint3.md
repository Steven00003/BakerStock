# Guion de pruebas manuales — Sprint 3 (ventas, alertas y costos)

**Estado:** guion ejecutable sobre el código del Sprint 3 ya implementado. No modifica código.

## 0. Arranque en local

1. Crear las bases de datos en MySQL:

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

5. Usuarios sembrados:

| Correo | Rol |
|---|---|
| `administrador@bakerstock.test` | ADMINISTRADOR |
| `comprador@bakerstock.test` | COMPRADOR |
| `almacenista@bakerstock.test` | ALMACENISTA |
| `panadero@bakerstock.test` | PANADERO |
| `cajero@bakerstock.test` | CAJERO |

6. Datos de demostración del seeder para ventas:

- Receta `Pan francés`, rendimiento 20 unidades, con `Harina de trigo`, `Levadura seca`, `Azúcar refinada` y `Mantequilla`.
- Producto terminado `Pan francés` con `precio_venta = 2000` y `stock = 20`.

Insumos y lotes sembrados de ejemplo:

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

## 1. Rutas definitivas del Sprint 3

| Función | Ruta | Roles permitidos |
|---|---|---|
| Stock de productos | `GET /productos` | ADMINISTRADOR, PANADERO, CAJERO |
| Fijar precio de venta | `GET/POST /productos/{id}/precio` | ADMINISTRADOR |
| Listar ventas | `GET /ventas` | CAJERO, ADMINISTRADOR |
| Nueva venta | `GET/POST /ventas/nueva` | CAJERO |
| Detalle de venta | `GET /ventas/{id}` | CAJERO, ADMINISTRADOR |
| Ventas pendientes | `GET /ventas/pendientes` | ADMINISTRADOR |
| Autorizar o rechazar venta | `POST /ventas/{id}/autorizacion` | ADMINISTRADOR |
| Alertas | `GET /alertas` | Todos los roles autenticados |
| Costo de producción | `GET /produccion`, `GET /produccion/{id}` | ADMINISTRADOR, PANADERO |

## 2. Productos y ventas (HU-15, REQ-BAK-010)

### TC-S3-01 — Venta directa descuenta stock

- Usuario: `cajero@bakerstock.test`.
- Preparación: producto `Pan francés` con stock 20 y precio 2000.
- Ruta: `POST /ventas/nueva`.
- Datos de entrada: producto `Pan francés`, cantidad 5, descuento 0.
- Resultado esperado: venta `REGISTRADA`, stock pasa a 15.

### TC-S3-02 — Venta exacta al stock disponible

- Usuario: `cajero@bakerstock.test`.
- Preparación: producto con stock 5.
- Datos de entrada: cantidad 5.
- Resultado esperado: venta aceptada y stock 0.

### TC-S3-03 — Venta sin stock suficiente

- Usuario: `cajero@bakerstock.test`.
- Preparación: producto con stock 3.
- Datos de entrada: cantidad 4.
- Resultado esperado: rechazo `STOCK_INSUFICIENTE`, stock sigue en 3.

### TC-S3-04 — Cantidad 0 o negativa

- Usuario: `cajero@bakerstock.test`.
- Datos de entrada: cantidad 0 o -1.
- Resultado esperado: rechazo `DATO_INVALIDO`.

### TC-S3-05 — Producto con precio 0

- Usuario: `cajero@bakerstock.test`.
- Preparación: producto con `precio_venta = 0`.
- Resultado esperado: la venta se rechaza.

### TC-S3-06 — Fijar precio mayor que 0

- Usuario: `administrador@bakerstock.test`.
- Ruta: `POST /productos/{id}/precio`.
- Datos de entrada: precio mayor que 0.
- Resultado esperado: se guarda y el producto se puede vender.

### TC-S3-07 — Precio 0

- Usuario: `administrador@bakerstock.test`.
- Datos de entrada: precio 0.
- Resultado esperado: se rechaza o el producto no se puede vender.

## 3. Descuentos (CR-001, REQ-BAK-014, RN-08)

### TC-S3-08 — Descuento exacto del 10 %

- Usuario: `cajero@bakerstock.test`.
- Datos de entrada: descuento 10.
- Resultado esperado: se registra directamente y descuenta stock.

### TC-S3-09 — Descuento del 10,01 %

- Usuario: `cajero@bakerstock.test`.
- Datos de entrada: descuento 10.01.
- Resultado esperado: queda `PENDIENTE_AUTORIZACION` y no descuenta stock.

### TC-S3-10 — Descuento del 0 %

- Usuario: `cajero@bakerstock.test`.
- Datos de entrada: descuento 0.
- Resultado esperado: se registra directamente.

### TC-S3-11 — Descuento del 100 % o más

- Usuario: `cajero@bakerstock.test`.
- Datos de entrada: descuento 100.
- Resultado esperado: rechazo `DATO_INVALIDO`.

### TC-S3-12 — Autorización con stock suficiente

- Usuario: `administrador@bakerstock.test`.
- Preparación: venta pendiente con stock suficiente.
- Ruta: `POST /ventas/{id}/autorizacion`.
- Datos de entrada: decisión `AUTORIZAR`.
- Resultado esperado: se descuenta stock y queda `REGISTRADA`.

### TC-S3-13 — Autorización sin stock suficiente

- Usuario: `administrador@bakerstock.test`.
- Preparación: venta pendiente, stock insuficiente.
- Resultado esperado: rechazo `STOCK_INSUFICIENTE`.

### TC-S3-14 — Rechazo de venta pendiente

- Usuario: `administrador@bakerstock.test`.
- Preparación: venta pendiente.
- Datos de entrada: decisión `RECHAZAR` con motivo.
- Resultado esperado: queda `RECHAZADA` y no descuenta stock.

### TC-S3-15 — Rechazo sin motivo

- Usuario: `administrador@bakerstock.test`.
- Datos de entrada: decisión `RECHAZAR` sin motivo.
- Resultado esperado: rechazo `DATO_INVALIDO`.

### TC-S3-16 — Decidir dos veces la misma venta

- Usuario: `administrador@bakerstock.test`.
- Resultado esperado: la segunda decisión se rechaza.

## 4. Alertas (HU-16, REQ-BAK-006, REQ-BAK-007)

### TC-S3-17 — Stock igual al mínimo

- Usuario: cualquier rol autenticado.
- Preparación: insumo con stock total igual a su stock mínimo.
- Ruta: `GET /alertas`.
- Resultado esperado: aparece en alertas.

### TC-S3-18 — Stock 1 g por encima del mínimo

- Usuario: cualquier rol autenticado.
- Preparación: insumo con stock total 1 g por encima del mínimo.
- Resultado esperado: no aparece por stock bajo.

### TC-S3-19 — Lote a 3 días

- Usuario: cualquier rol autenticado.
- Preparación: lote que vence dentro de 3 días.
- Resultado esperado: aparece en alertas por vencimiento.

### TC-S3-20 — Lote a 4 días

- Usuario: cualquier rol autenticado.
- Preparación: lote que vence dentro de 4 días.
- Resultado esperado: no aparece.

### TC-S3-21 — Lote ya vencido

- Usuario: cualquier rol autenticado.
- Preparación: lote vencido.
- Resultado esperado: no entra en alertas por vencimiento.

### TC-S3-22 — Alertas del Cajero

- Usuario: `cajero@bakerstock.test`.
- Preparación: producto terminado con stock 0 y otro con stock 5; insumo con stock bajo.
- Resultado esperado: solo ve productos terminados con stock 0 o menor o igual a 5; no ve insumos ni lotes.

## 5. Costo de producción (HU-17, REQ-BAK-011)

### TC-S3-23 — Costo por unidad

- Usuario: `administrador@bakerstock.test` o `panadero@bakerstock.test`.
- Preparación: producción que consumió 1 000 g de harina a 3,20 COP/g y 20 g de levadura a 40 COP/g, con 10 unidades obtenidas.
- Ruta: `GET /produccion/{id}`.
- Resultado esperado: costo total 4 000 COP y costo por unidad 400 COP.

### TC-S3-24 — Producciones anteriores sin costo

- Usuario: `administrador@bakerstock.test` o `panadero@bakerstock.test`.
- Preparación: producción anterior a la implementación del costo.
- Resultado esperado: se muestra un guion en lugar del costo.

## 6. Accesos por rol

### TC-S3-25 — Ventas por rol

- `cajero@bakerstock.test`: puede registrar y consultar ventas.
- `administrador@bakerstock.test`: consulta ventas y autoriza descuentos.
- `panadero@bakerstock.test`, `almacenista@bakerstock.test`, `comprador@bakerstock.test`: reciben 403 en `/ventas/nueva`.

### TC-S3-26 — Productos y costos por rol

- `administrador@bakerstock.test`, `panadero@bakerstock.test`, `cajero@bakerstock.test`: consultan stock de productos.
- Solo `administrador@bakerstock.test` fija el precio.
- Solo `administrador@bakerstock.test` y `panadero@bakerstock.test` ven el costo de producción y el margen.

## 7. Verificaciones transversales

1. Auditoría: ventas, autorizaciones, rechazos y cambios de precio dejan eventos con usuario, fecha-hora y acción.
2. Stock no negativo: en todos los casos de rechazo el stock queda igual al valor anterior.
3. Roles: solo el Cajero registra ventas; solo el Administrador autoriza descuentos y fija precios.
4. FEFO: la producción sigue descontando por vencimiento y excluye lotes vencidos.
5. Rendimiento: con `--bakerstock.carga-demo=true`, la consulta de un insumo debe responder en menos de 2 s (AC-N001.1).