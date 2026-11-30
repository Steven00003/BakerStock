# ADR-013 — Despliegue en la nube

## Estado

Aceptado.

## Contexto

BakerStock se despliega como contenedor Docker con Java 21 en Render o Railway, con MySQL gestionado y memoria limitada (512 MB).

## Decisiones

- Construcción multi-etapa con Maven (`./mvnw -DskipTests package`) y ejecución con JRE 21 liviano.
- JVM con `-XX:MaxRAMPercentage=65`, `-XX:+UseSerialGC`, `-Xss512k` y `-Duser.timezone=America/Bogota`.
- Zona horaria fijada con `TZ=America/Bogota`.
- Usuario sin privilegios (`bakerstock`) en el contenedor.
- Perfil `cloud` activado por `SPRING_PROFILES_ACTIVE=cloud`.
- Pool de conexiones máximo 5, timeouts razonables y `ddl-auto=update`.
- Cookies de sesión con `Secure` y `SameSite=Lax`.
- `server.forward-headers-strategy=framework` para HTTPS detrás del proxy.
- `GET /salud` público, sin tocar la base de datos.
- `.dockerignore` excluye `target`, `.git`, `docs`, `specs`, `prompts`, IDEs, `.env` y `*.bat`.

## Consecuencias

- La app arranca en el puerto asignado por el proveedor.
- El esquema se crea automáticamente en la base vacía.
- El endpoint `/salud` permite health checks sin exponer datos.
- Los secretos se inyectan por variables de entorno.
