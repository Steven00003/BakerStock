# ADR-007 — Panel de acceso rápido para la sustentación

**Estado:** Aceptado para uso solo en demostración · **Fecha:** 2026-11-19

## Contexto

Para facilitar la sustentación y la revisión, se necesita un panel de acceso rápido en el login que rellene las credenciales de los cinco roles sin iniciar sesión automáticamente.

## Decisión

- El panel se muestra únicamente si `bakerstock.demo-acceso=true`, tomado de `BAKERSTOCK_DEMO_ACCESO`, con valor por defecto `false` en todos los perfiles, incluido `cloud`.
- La contraseña se lee de `BAKERSTOCK_SEED_PASSWORD` y solo se entrega a la plantilla cuando el panel está habilitado y la contraseña está definida. Si la variable no está definida, el panel no se muestra.
- El panel es visual y solo rellena los campos `username` y `password`; no envía el formulario.
- El panel y la contraseña no llegan al navegador cuando la bandera está apagada.

## Riesgos y mitigación

- Riesgo de exponer credenciales si se habilita en un entorno no controlado.
- Mitigación: valor por defecto `false`, desactivación por variable de entorno y uso exclusivo para demostración/sustentación.

## Consecuencias

- No se cambia la lógica de autenticación ni los nombres de los campos.
- Las pruebas verifican el comportamiento con la bandera apagada y encendida.