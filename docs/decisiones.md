# Decisiones del proyecto

El código guarda el *qué*; este archivo guarda el *por qué*, con las alternativas
que se descartaron. Una decisión que solo vive en el código está a medio tomar.

Formato de cada decisión nueva (numeradas, nunca se reutiliza un número):

```markdown
## Decisión N - Título corto

¿La pregunta concreta que había que responder?

**Estado:** cerrada (AAAA-MM-DD) — **la respuesta en pocas palabras**

Qué se resolvió y por qué. Qué alternativa se descartó y por qué.

**Consecuencia:** el efecto concreto en el modelo, la API o la UI.
```

---

## Decisión 1 - Stack base

¿Con qué tecnologías se construye?

**Estado:** cerrada — **Spring Boot 4 + PostgreSQL + React/Vite, desplegado en Neon + Render + Vercel**

Se parte de la plantilla probada en TesisTrack: API REST stateless con JWT, esquema
versionado con Flyway, SPA que habla solo con rutas relativas `/api`.

**Consecuencia:** ver `CLAUDE.md` para las reglas que se derivan de esto.

## Decisión 2 - Alcance de la demo: sin pagos

¿La demo cobra algo en línea?

**Estado:** cerrada (2026-11-27) — **no: la reserva aparta el turno y se paga en el local**

La demo muestra precios por hora como referencia. Un pago real exige un proveedor, un
aviso de confirmación (webhook) y un estado de reserva intermedio; todo eso es trabajo
que no cambia el diseño que se quiere validar ahora. Alternativa descartada: simular un
pago falso, que daría una idea equivocada de cómo funcionaría de verdad.

**Consecuencia:** `reservas.precio` guarda el precio del turno como referencia; no hay
tabla de pagos. Ver `docs/backend.md` para lo que exigirá agregarlos.

## Decisión 3 - Reglas de reserva

¿Qué límites tiene una reserva sin pago de por medio?

**Estado:** cerrada (2026-11-27) — **turnos de 1 hora, hasta 30 días adelante, máximo 5 pendientes por persona, cancelación hasta 2 horas antes (el ADMIN cancela siempre)**

Sin cobro previo, nada impide que una persona acapare horarios; el tope de 5 pendientes y
la cancelación con anticipación lo frenan sin pedir tarjeta. Una persona que ya está cerca
del turno llama a la sede. Los valores son constantes en `ReservaService`.

**Consecuencia:** `ReservaDto` incluye `cancelable` y `pasada`, decididos por el servidor
para que la pantalla no dependa del reloj del navegador.

## Decisión 4 - Evitar el doble agendamiento en la base de datos

¿Dónde se garantiza que un turno no se reserve dos veces?

**Estado:** cerrada (2026-11-27) — **en PostgreSQL, con un índice único parcial**

`ux_reservas_turno_confirmado` es único sobre (cancha, fecha, hora) solo para reservas
`CONFIRMADA`: cancelar libera el turno sin borrar el historial. El servicio igual revisa
antes para dar un mensaje claro, pero el índice es lo que protege cuando dos personas
reservan a la vez. Alternativa descartada: solo validar en el código, que falla justo en
ese caso de carrera.

**Consecuencia:** una violación del índice se traduce a "Ese horario ya fue reservado".

## Decisión 5 - Datos de ejemplo y rol ADMIN

¿Cómo entran las sedes de ejemplo y quién es administrador?

**Estado:** cerrada (2026-11-27) — **sedes y canchas de ejemplo en `V3__datos_demo.sql`, separada del esquema (V2); el ADMIN se asigna por SQL**

Separar el esquema de los datos deja omitir los de ejemplo en un entorno real. Los datos
reales se cargan con una migración nueva, no editando V3. El registro siempre crea USER;
no hay forma de volverse ADMIN desde la API.

**Consecuencia:** las pruebas de integración crean sus propias sedes y no dependen de V3.

## Decisión 6 - API de demostración para trabajar el diseño

¿Se puede ver y probar la web sin Java ni Docker?

**Estado:** cerrada (2026-11-27) — **sí: `npm run demo` levanta el frontend con una API en memoria (`frontend/dev/mock-api.mjs`)**

Permite iterar el diseño con solo Node. Riesgo conocido: la demo puede quedar desfasada del
backend real. Regla: **si cambia un endpoint o un DTO, se actualiza también el mock**. La
fuente de verdad son las migraciones y los servicios de `backend/`. No se despliega.

**Consecuencia:** `MOCK_HORA=17 npm run demo` simula otra hora del día para probar de noche.

## Decisión 7 - Un solo reloj: la hora de Lima

¿En qué zona horaria se decide qué turno "ya empezó"?

**Estado:** cerrada (2026-11-27) — **America/Lima, tanto en el backend (`Clock` inyectable) como en el frontend (`utils/fechas.js`)**

Render corre en UTC: sin un reloj propio, a las 20:30 en Lima el servidor creería que ya
es el día siguiente. Las fechas viajan como texto `AAAA-MM-DD` para evitar saltos por zona.

**Consecuencia:** `app.zona-horaria` (por defecto America/Lima) configura el reloj.

