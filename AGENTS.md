# AGENTS.md — Instrucciones para la IA en BakerStock

Lee primero `constitution.md`. Este archivo dice **cómo** trabajar; la especificación dice **qué** construir.

## Qué es el proyecto

BakerStock es un sistema web de inventario para una panadería: insumos, proveedores, compras con lotes y vencimiento (FEFO), recetas, producción, kardex, conteo físico, ventas, alertas, costos y auditoría. Cinco roles: ADMINISTRADOR, COMPRADOR, ALMACENISTA, PANADERO, CAJERO. Proyecto académico (UTS, Programación en Java), datos ficticios.

## Fuentes de verdad (en este orden)

1. `specs/001-BakerStock/spec.md` — requisitos `REQ-BAK-xxx`, reglas `RN-xx`, criterios `AC-xxx.x`.
2. `specs/001-BakerStock/plan.md` — arquitectura, modelo de datos, rutas, seguridad.
3. `specs/001-BakerStock/tasks.md` — la tarea que te piden ejecutar.
4. `docs/adr/` — decisiones de arquitectura.

Si algo contradice a la especificación, gana la especificación. Si algo no está en la especificación, **no lo inventes**: escribe `[NECESITA ACLARACIÓN]` en tu respuesta, detente y pregunta.

## Pila tecnológica (no añadir otras sin pedirlo)

- Java 21, Maven Wrapper, Spring Boot 3.5.16 (rama 3).
- Spring Web MVC, Thymeleaf, Bootstrap (CDN), `thymeleaf-extras-springsecurity6`.
- Spring Data JPA y **MySQL en todos los perfiles** (`dev`, `cloud` y `test`). **Prohibido H2** u otra base embebida.
- Spring Security con BCrypt; CSRF activado.
- Bean Validation (`spring-boot-starter-validation`).
- Pruebas: JUnit 5, Mockito, Spring Boot Test, `spring-security-test`.
- Despliegue: Docker y Render (la imagen arranca con perfil `cloud` y `-Duser.timezone=America/Bogota`).
- **Prohibido sin autorización del Product Owner:** Lombok, MapStruct, Flyway/Liquibase, bibliotecas de correo, JWT, Testcontainers, cualquier dependencia nueva.

## Comandos

```bash
./mvnw test                                      # toda la suite
./mvnw test -Dtest=AuthLoginTest                 # una clase
./mvnw test -Dtest=AuthLoginTest#contrasenaIncorrecta   # un método
./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
```

- Siempre indica un perfil al arrancar: sin perfil no hay `DataSource` configurado y la aplicación no inicia.
- Crear antes las bases `bakerstock_db` y `bakerstock_test` (`CREATE DATABASE ... CHARACTER SET utf8mb4`); Hibernate crea las tablas, no las bases.
- Variables de entorno: `DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_TEST_URL`, `BAKERSTOCK_SEED_PASSWORD`. Nunca en el repositorio.

## Pruebas (MySQL obligatorio)

- `./mvnw test` **falla si MySQL no está corriendo**. Por defecto: `root` sin contraseña y `jdbc:mysql://localhost:3306/bakerstock_test`; si tu MySQL usa otra cosa, define `DB_TEST_URL`, `DB_USER` y `DB_PASSWORD`.
- Todo test de Spring lleva `@ActiveProfiles("test")`. Los `@DataJpaTest` llevan además `@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)` para no sustituir MySQL.
- El perfil `test` usa `ddl-auto=create-drop`: el esquema se recrea y se borra al cerrar el contexto. No confíes en datos de otras clases; crea tus propias fixtures con valores únicos (los tests usan correos con `UUID`).
- No ejecutes dos suites en paralelo: comparten el esquema `bakerstock_test`.
- Los tests viven **planos** en `src/test/java/com/bakerstock/`, una clase por funcionalidad (`AuthLoginTest`, `InsumoRegistroTest`, …), con `@DisplayName` en español que cita el `AC-xxx.x` o `REQ-BAK-xxx` que cubren.
- En MockMvc, todo `POST` necesita `.with(csrf())`. Para probar rutas protegidas, inicia sesión con `formLogin()` o reutiliza la sesión resultante.
- El `DataSeeder` **no corre en `test`** (solo `dev` y `cloud`): los tests deben crear sus propios usuarios.

## Estructura de paquetes (base `com.bakerstock`)

```
com.bakerstock
├── dominio        // entidades JPA + enums + reglas del dominio (métodos de las entidades)
├── repositorio    // interfaces Spring Data JPA (únicas que tocan la base de datos)
├── web            // controladores MVC, un archivo por módulo, + DTOs de formulario
├── seguridad      // SecurityConfig, UserDetailsService, listeners de eventos de seguridad
└── config         // perfiles, DataSeeder (solo dev/cloud), propiedades
```

Plantillas en `src/main/resources/templates/<modulo>/`; CSS propio en `src/main/resources/static/css/`.

## Reglas de arquitectura (ADR-004)

- **No crear paquete ni clases `service`/`servicio`, ni `@Service`.** Los controladores inyectan los repositorios y los usan directamente.
- Las reglas de negocio van en métodos de las entidades (por ejemplo `Lote.estaVencido(hoy)`, `Insumo.stockTotal()`) y en validaciones Bean Validation.
- Las operaciones de varios pasos se anotan con `@Transactional` en el método del controlador o en un fragmento de repositorio propio, nunca en una clase de servicio.
- Inyección por constructor. Sin `@Autowired` en campos.
- La auditoría se escribe con `EventoAuditoriaRepository` desde los controladores y desde `@EventListener` de eventos de Spring Security. No se crea una clase de servicio para esto. Toda escritura de negocio registra un `EventoAuditoria` con una acción del enum `AccionAuditoria` (amplíalo si hace falta).
- `spring.jpa.open-in-view=false`: cargar colecciones perezosas desde una plantilla lanza `LazyInitializationException`. Usa consultas con `@EntityGraph`/`join fetch` (por ejemplo `InsumoRepository.findWithLotesById`).

## Seguridad y rutas

- Los permisos por rol están centralizados en `SecurityConfig` como `requestMatchers` por URL. Al añadir una ruta restringida, añade su matcher y su prueba de acceso; lo no declarado queda solo `authenticated()`.
- Un acceso denegado pasa por `AccesoDenegadoHandler`: responde 403 y audita `ACCESO_DENEGADO`. Login, login fallido y logout se auditan en `AuditoriaSeguridadListener`.
- Mensajes de login genéricos: nunca revelar si el correo existe. Contraseñas solo con BCrypt.

## Datos de desarrollo

- El `DataSeeder` crea un usuario por rol con correo `<rol>@bakerstock.test` (por ejemplo `administrador@bakerstock.test`, `cajero@bakerstock.test`). La contraseña sale de `BAKERSTOCK_SEED_PASSWORD`; si falta, genera una aleatoria y la imprime una sola vez en el log.
- `--bakerstock.carga-demo=true` siembra 50 insumos y 200 lotes para medir rendimiento.
- El esquema se gestiona con `ddl-auto=update` a partir de las entidades; no hay herramienta de migraciones.

## Reglas de trabajo

1. **Pruebas primero.** Para cada tarea: (a) escribe las pruebas derivadas de los `AC-xxx.x` indicados, (b) ejecútalas y confirma que fallan, (c) implementa lo mínimo, (d) ejecuta toda la suite y confirma que todo está en verde. Informa el resultado de cada paso.
2. **Alcance cerrado.** Implementa solo la tarea pedida. No refactorices ni "mejores" archivos de otras tareas. Si ves un problema fuera de alcance, repórtalo al final en lugar de corregirlo.
3. **No modificar `specs/`, `constitution.md` ni `docs/adr/`.** Si ves un error o una mejora, propónla al final de tu respuesta para el Product Owner.
4. **Diff pequeño y revisable.** Una tarea por rama (`s1-08-login`) y por pull request. Máximo lo necesario; sin código muerto ni comentarios decorativos.
5. **Commits:** `S1-08: HU-01 inicio de sesión (REQ-BAK-015, REQ-BAK-016)`. Cada pull request enlaza la tarea y los identificadores de requisito, y se revisa por la otra persona del equipo.
6. **Actualiza la documentación de cierre:** estado de los AC en `docs/trazabilidad.md` y una fila por sesión en `docs/ia/bitacora.md`.
7. **Seguridad:** contraseñas solo con BCrypt; CSRF activado; nada de secretos, URLs de bases de datos reales ni contraseñas en el repositorio (usa variables de entorno); los mensajes de error de inicio de sesión no revelan si el correo existe.
8. **Mensajes y textos de interfaz en español.** Nombres de dominio en español (`Insumo`, `Lote`, `Proveedor`); sufijos técnicos en inglés estándar (`Repository`, `Controller`).
9. **Códigos de error de negocio:** `STOCK_INSUFICIENTE`, `LOTE_VENCIDO`, `ACCESO_DENEGADO`, `DATO_DUPLICADO`, `DATO_INVALIDO`. Las respuestas de rechazo indican la causa y, si aplica, el faltante.
10. **Cantidades** siempre en la unidad base del insumo (g, ml o unidad) usando `BigDecimal` (nunca `double`).
11. **Fechas:** `LocalDate` y `LocalDateTime` con zona `America/Bogota`; el vencimiento se compara contra la fecha actual del servidor.
12. **Enums:** nunca columnas ENUM nativas de MySQL. Usa `@Enumerated(EnumType.STRING)` con `@JdbcTypeCode(SqlTypes.VARCHAR)` y `@Column(length = 40)`, para que añadir valores no exija `ALTER TABLE` (`EsquemaColumnasEnumTest` lo verifica).

## Definition of Done (resumen; completa en la especificación y el documento del docente)

Especificación aprobada sin marcadores · cada AC con prueba automatizada (incluidos casos de borde) · pruebas escritas antes del código y en verde · pull request revisado por la otra persona · sin funcionalidad ni dependencias no pedidas · movimientos de inventario auditados · contraseñas cifradas y sin secretos · matriz de trazabilidad y bitácora de IA actualizadas · desplegado en pruebas.

## Al terminar cada tarea, responde con

1. Archivos creados o modificados.
2. Qué AC cubren las pruebas y su resultado (rojo antes, verde después).
3. Decisiones que tomaste y por qué.
4. Cosas fuera de alcance que viste (sin haberlas tocado).
5. Marcadores `[NECESITA ACLARACIÓN]` si los hay.
