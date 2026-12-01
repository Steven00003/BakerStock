# Despliegue de BakerStock en la nube

## Variables de entorno

Definirlas en el proveedor, nunca en el repositorio:

- `DB_URL`: JDBC URL de MySQL (ejemplo `jdbc:mysql://host:3306/bakerstock_db?useSSL=true&requireSSL=true&serverTimezone=America/Bogota`).
- `DB_USER`: usuario de la base.
- `DB_PASSWORD`: contraseña de la base.
- `PORT`: puerto asignado por el proveedor (Render/Railway). El perfil `cloud` usa `${PORT:8080}`.
- `BAKERSTOCK_SEED_PASSWORD`: contraseña de los usuarios sembrados por el `DataSeeder`.
- `BAKERSTOCK_DEMO_ACCESO`: `true` solo para sustentación; por defecto `false`.
- `BAKERSTOCK_CARGA_DEMO`: `true` solo para el historial de ventas de demostración; por defecto `false`.
- `BAKERSTOCK_CARGA_VOLUMEN`: `true` solo para sembrar 50 insumos y 200 lotes de prueba de volumen; por defecto `false`.
- `SPRING_PROFILES_ACTIVE=cloud`.

## SSL del proveedor

Si el proveedor exige TLS, añádelo al JDBC URL:

- MySQL/Render: `useSSL=true&requireSSL=true&serverTimezone=America/Bogota`.
- Otros proveedores: usar el parámetro equivalente (`sslMode=REQUIRED`, etc.).

## Railway

1. Crear un servicio MySQL y anotar host, puerto, base, usuario y contraseña.
2. Crear la base `bakerstock_db` con `CREATE DATABASE bakerstock_db CHARACTER SET utf8mb4;`.
3. Crear un servicio desde el repositorio (Dockerfile detectado automáticamente).
4. Cargar las variables de entorno listadas arriba.
5. Desplegar y revisar los logs hasta ver `Started BakerStockApplication`.
6. Abrir `https://<app>/salud` y confirmar `200 OK`.

## Render

1. Crear una base MySQL gestionada (o externa) y la base `bakerstock_db`.
2. Crear un Web Service con entorno Docker y el `Dockerfile` del repositorio.
3. Configurar las variables de entorno listadas arriba, incluyendo `SPRING_PROFILES_ACTIVE=cloud`.
4. Render asigna `PORT` automáticamente; no fijarlo manualmente.
5. Desplegar y verificar `https://<app>/salud`.

## Recrear la base

Si se necesita empezar limpio:

1. Conectar al MySQL del proveedor.
2. `DROP DATABASE bakerstock_db;`
3. `CREATE DATABASE bakerstock_db CHARACTER SET utf8mb4;`
4. Reiniciar el servicio de la app para que Hibernate recree el esquema (`ddl-auto=update`).

## Calentamiento antes de presentar

1. Abrir `/salud`.
2. Iniciar sesión con el rol que se va a demostrar.
3. Abrir `/`, `/insumos`, `/ventas` y el ticket de una venta registrada.
4. Si se usará demo, activar `BAKERSTOCK_DEMO_ACCESO=true` y `BAKERSTOCK_CARGA_DEMO=true` solo en la presentación.

## Plan B

Si la nube falla durante la sustentación:

1. Levantar MySQL local con XAMPP y la base `bakerstock_db`.
2. Ejecutar `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`.
3. Tener un video de respaldo con el flujo completo.
4. Usar las credenciales del `DataSeeder` (`<rol>@bakerstock.test`).
