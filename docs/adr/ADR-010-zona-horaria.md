# ADR-010 — Zona horaria America/Bogota

**Contexto.** BakerStock es un sistema para una panadería en Colombia. Las fechas de recepción, producción, ventas y alertas deben evaluarse en hora local; un instante de las 23:30 hora Colombia corresponde al día siguiente en UTC, lo que podía hacer que una venta o un "vence hoy" se registrara con el día equivocado.

**Decisión.** La zona horaria oficial es `America/Bogota`. El bean `Clock` de `WebConfig` se crea con `Clock.system(ZoneId.of("America/Bogota"))` y se inyecta en los controladores y en el `DataSeeder`. Las entidades que asignan fecha por defecto usan la misma zona. Se agrega `spring.jpa.properties.hibernate.jdbc.time_zone=America/Bogota` y `spring.jackson.time-zone=America/Bogota`. Las pruebas pueden fijar el `Clock` a un instante concreto.

**Consecuencias.**
- (+) Las fechas de negocio coinciden con el día local del servidor.
- (+) Las pruebas de límite de día se pueden escribir con un `Clock` fijo.
- (−) Todo código nuevo debe leer la fecha desde el `Clock` inyectado; no se permiten `LocalDate.now()` ni `LocalDateTime.now()` sin zona explícita.
