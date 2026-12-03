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


## Decisión 8 - Reservar como invitado y por varias horas

¿Hace falta una cuenta para reservar, y una reserva dura siempre una hora?

**Estado:** cerrada (2026-11-28) — **no: se reserva sin cuenta (invitado) y de 1 a 3 horas seguidas**. Cambia lo que decían las Decisiones 3 (turnos de 1 hora, pendientes por persona) y 5 (reservar pedía cuenta); el resto de la Decisión 3 sigue igual.

Pedido del dueño del producto, para parecerse a la dinámica de reserva de Deporplaza: elegir cancha, día y hora, y confirmar con nombre, correo y teléfono. Quien tiene sesión sigue usando su cuenta (ve y cancela sus reservas); el invitado no, y para cambiar algo llama a la sede.

- Cada hora sigue siendo **una fila** en `reservas`, y las de una misma reserva comparten `grupo`. Así el índice único parcial de la Decisión 4 sigue protegiendo cada hora sin cambios; la API junta las filas y responde una sola reserva con `duracion` y el precio total. Alternativa descartada: una fila con rango de horas y una restricción de exclusión (`btree_gist`), que exige una extensión en Neon y reescribir el índice.
- Sin cuenta no hay a quién contarle las reservas pendientes: el tope de 5 se aplica por correo, y además hay un límite de 10 reservas por minuto por IP (`LimitadorConsultas`). Riesgo conocido: alguien puede escribir el correo de otra persona y agotarle el tope; sin confirmar el correo no se puede evitar.
- Una reserva de invitado solo la cancela un ADMIN. No se envían correos ni WhatsApp (sigue sin existir ese servicio).

**Consecuencia:** migración `V4` (`user_id` pasa a ser opcional; se agregan `grupo` y los datos de contacto). `ReservaDto` suma `duracion`, `clienteTelefono` y `notas`. Las fotos de las sedes viven en `frontend/public/sedes/<slug>.jpg` (ver el LEEME de esa carpeta).

## Decisión 9 - Sin cuentas de clientes; código de reserva y panel de administración

¿Los clientes necesitan cuenta, y cómo gestionan su reserva y el dueño el negocio?

**Estado:** cerrada (2026-11-28) — **no hay cuentas de clientes: se reserva con nombre, correo y teléfono, y la reserva se gestiona con un código. El administrador entra a `/admin`.** Reemplaza lo que decían las Decisiones 3, 5 y 8 sobre cuentas, USER y "Mis reservas"; los demás topes (30 días, 5 pendientes —ahora por correo—, 2 horas para cancelar, 3 horas seguidas) siguen.

Pedido del dueño del producto, para parecerse a Deporplaza.

- **Código de reserva** (`RES-` + 8 caracteres de un alfabeto sin 0/O/1/I/L, 32^8 combinaciones): como no hay sesión, el código es la llave para ver y cancelar. Por eso es largo y las consultas se frenan por IP. Un código de 5 dígitos, como el de la referencia, se adivinaría en minutos.
- **Dos interfaces:** el sitio público y `/admin` (login con JWT, el único uso que queda del login). Sin ruta de registro: el administrador se crea al arrancar (`AdminInicial`) con `ADMIN_EMAIL` y `ADMIN_PASSWORD`, que viven solo en el servidor; si cambias la clave y reinicias, cambia.
- **Reserva manual y bloqueo de horas** son filas de `reservas` con otro `tipo` (`MANUAL`, `BLOQUEO`), no tablas aparte: así el índice único de la Decisión 4 impide que se pisen entre sí o con una reserva web. Un bloqueo no se ve ni se cancela por código.
- **Correo de confirmación** por la API de Brevo (sin dependencias; el SMTP suele estar bloqueado en hosts gratuitos). Es opcional y asíncrono: sin `BREVO_API_KEY` y `EMAIL_REMITENTE` no se envía y todo lo demás funciona. Un fallo de envío no cancela la reserva.
- **Devolución de pago:** no se cobra en línea (Decisión 2), pero si alguien ya pagó y cancela, la pantalla y el correo le piden llamar al administrador para acordar la devolución.

**Consecuencia:** migración `V5` (agrega `codigo` y `tipo`, quita `reservas.user_id` y **borra las cuentas de clientes** de `users`). La API pública no pide token; solo `/api/admin/**` exige ADMIN. Riesgos conocidos: alguien puede escribir el correo de otra persona (le agota sus 5 reservas o le envía correos de confirmación) porque no se verifica el correo; y los límites por IP son en memoria, por instancia.

## Decisión 10 - Pago por comprobante (WhatsApp) con plazo para pagar

¿Cómo se paga una reserva, y qué pasa si el cliente no paga?

**Estado:** cerrada (2026-11-29) — **la reserva de un cliente nace PENDIENTE y aparta el horario 120 minutos; el cliente manda su comprobante por WhatsApp al número de la sede y un administrador la pasa a CONFIRMADA. Sin pago a tiempo queda EXPIRADA y el horario se libera.** Reemplaza el "se paga en el local" de la Decisión 2 y la nota de pago de la Decisión 9. No hay pasarela de pago: el dinero se mueve fuera del sistema (Yape, transferencia).

Pedido del dueño del producto, para parecerse a la dinámica de Deporplaza.

- **Estados:** `PENDIENTE` → `CONFIRMADA` (admin) | `CANCELADA` (a mano) | `EXPIRADA` (venció el plazo). Solo PENDIENTE y CONFIRMADA ocupan el horario: el índice único parcial se rehízo con ambos (`ux_reservas_turno_activo`), porque una pendiente tiene que apartar la hora o dos personas podrían "reservar" lo mismo mientras una paga.
- **Plazo:** `app.reserva.minutos-pago` (`MINUTOS_PAGO`, 120). El frontend repite el número en `utils/pago.js` solo para decirlo antes de reservar; manda el servidor. Una tarea cada minuto (`VencimientoReservas`) marca las vencidas, pero no hace falta que corra para que todo sea correcto: la grilla ignora las pendientes vencidas, y apartar un horario las expira antes de revisar.
- **Quién espera pago:** solo `CLIENTE`. Las reservas `MANUAL` (el administrador ya habló con la persona) y los bloqueos nacen confirmados.
- **Cancelar:** una pendiente se cancela hasta que empieza (no hay nada que devolver). Una confirmada sigue la regla de 2 horas y, después, se llama al administrador para acordar la devolución.
- **Comprobante tardío:** el administrador puede confirmar una EXPIRADA si el horario sigue libre; si otra persona ya lo tomó, el índice único lo impide y se le avisa.
- **WhatsApp:** se usa el `telefono` de la sede como número de WhatsApp (el botón abre `wa.me/<número>` con el mensaje y el código ya escritos). Si una sede tiene un teléfono fijo, habría que agregar una columna `whatsapp`; hoy no hace falta.
- **Correos:** al reservar sale "Reserva registrada, envía tu comprobante" (con la hora límite en Lima); al confirmar el pago sale "Reserva confirmada".

**Consecuencia:** migración `V6` (estados nuevos, `vence_en`, índice rehecho). Las reservas ya existentes quedan CONFIRMADAS. `ReservaDto` suma `venceEn`. Endpoint nuevo `POST /api/admin/reservas/{id}/confirmar`. Riesgo conocido: el administrador confirma a ojo mirando el comprobante; sin integración con el banco, un comprobante falso solo lo detecta una persona.

**Agenda en vivo (2026-11-29):** para el día de hoy, cada cancha de la agenda muestra al costado quién juega ahora, quién jugó justo antes y quién sigue. Es solo frontend (`utils/enVivo.js`): sale de las mismas reservas de la agenda y de la hora de Lima, y la página se refresca sola cada 30 s. Lo cancelado y lo vencido no aparece. Cancelar una reserva ya pagada libera el horario pero no devuelve dinero: la pantalla se lo recuerda al administrador, que acuerda la devolución con el cliente.

## Decisión 11 - Una sola cancha: "Campo Deportivo La 5"

¿Con qué locales sale el producto?

**Estado:** cerrada (2026-12-01) — **el negocio arranca con una sola cancha, Campo Deportivo La 5 (Av. La Paz 526, San Miguel). Las sedes y canchas de la demo se desactivan, no se borran.** Reemplaza la premisa de "4 sedes en 4 distritos".

- **Cómo:** la migración `V7` pone `activa = FALSE` a las otras 3 sedes, a sus canchas y a la 2.ª cancha de San Miguel, y renombra la cancha restante. La API y la grilla solo muestran lo activo. No se borró nada porque las reservas ya hechas apuntan a esas canchas, y reactivar una sede es cambiar un booleano.
- **Slug:** se mantiene `san-miguel` (URL `/sedes/san-miguel` y foto `public/sedes/san-miguel.jpg`). El modelo sigue siendo sede → canchas, así que crecer a más locales no pide rediseñar nada.
- **Portada:** como hay un solo local, `InicioPage` pasa de "lista de sedes" a una ficha del local (dirección, horario, tarifas, botones de reservar / cómo llegar / WhatsApp) con mapa de Google incrustado. La guía visual salió de la skill `ui-ux-pro-max` (instalada en `.claude/skills/`): en servicios locales con reserva, la ubicación, el horario y el botón de reservar van siempre a la vista; iconos SVG en vez de emojis; objetivos táctiles de 44 px.
- **Pendiente de confirmar con el dueño:** teléfono/WhatsApp real, tipo de cancha (el nombre "La 5" podría ser Fútbol 5), precios, horario de atención y servicios. Hoy son valores provisionales.

**Consecuencia:** la demo (`frontend/dev/mock-api.mjs`) tiene la misma única sede. Riesgo: `docs/datos-simulados.sql` genera reservas para canchas de la demo; las de canchas desactivadas no se ven.

## Decisión 12 - La cancha se alquila para fútbol o vóley; los eventos se coordinan aparte

¿Qué se puede reservar en la web, y qué no?

**Estado:** cerrada (2026-12-01) — **cada reserva lleva un `deporte` (FUTBOL o VOLEY) sobre la misma cancha y el mismo horario. Los eventos (cumpleaños, torneos, actividades de empresa) no se reservan en la web: se coordinan por WhatsApp con el administrador.**

- **Un solo calendario:** vóley y fútbol comparten el espacio, así que ocupan el mismo turno y el índice único de la Decisión 4 los protege igual. No hay "cancha de vóley" aparte. Si algún día vóley fuera otro espacio físico o tuviera otro precio, ahí sí habría que crear una cancha nueva o precios por deporte.
- **Datos:** migración `V8` agrega `reservas.deporte` (`FUTBOL` por defecto, así que lo anterior sigue siendo fútbol). El cliente lo elige en el formulario; el administrador también al anotar una reserva manual. Un bloqueo no tiene deporte. Se ve en el panel, en la página y en el correo de la reserva.
- **Mismo precio:** no cambia con el deporte; si el dueño quiere tarifas distintas es una decisión nueva.
- **Eventos:** la portada tiene una sección "Eventos y otros usos" con un botón a WhatsApp, y el formulario de reserva avisa lo mismo. Para dejar ese horario ocupado mientras se coordina, el administrador usa "Bloquear horas" con el motivo.

**Consecuencia:** `ReservaDto`, `ReservaRequest` y `AdminReservaRequest` suman `deporte` (opcional al pedir; si falta, FUTBOL; si no es válido, 400). Riesgo: el local debe armar la cancha según el deporte reservado; el sistema solo lo anota, no lo valida.

## Decisión 13 - Eventos con precio, precio editable, edición de reservas y contabilidad

¿Cómo maneja el administrador el dinero de cada reserva?

**Estado:** cerrada (2026-12-02) — **el administrador puede anotar eventos con un precio acordado, cambiar el precio de cualquier reserva que anota, corregir después la duración y el precio de una reserva confirmada (aunque ya se haya jugado) y ver cuánto ganó en el mes.** Amplía las Decisiones 9, 10 y 12.

- **Evento:** nuevo valor de `deporte` (`EVENTO`), solo desde el panel y siempre con precio (la tarifa de la cancha no dice cuánto vale). Un cliente de la web solo pide `FUTBOL` o `VOLEY` y nunca fija el precio.
- **Precio al anotar:** `AdminReservaRequest.precio` es el total y es opcional; si falta rige la tarifa. El formulario lo rellena con la tarifa y deja cambiarlo (descuento, acuerdo). Como la tabla guarda un precio por hora, el total se reparte entre las horas sin perder centavos.
- **Editar:** `PATCH /api/admin/reservas/{id}` con `duracion` y/o `precio`, solo sobre reservas `CONFIRMADA` que no sean bloqueos. Alargar exige que las horas siguientes estén libres y no pasen del cierre; acortar borra las últimas horas (no queda historial de las horas quitadas). Se puede editar lo ya jugado: un partido que se alargó o un descuento de última hora.
- **Contabilidad:** `GET /api/admin/contabilidad?mes=AAAA-MM`. Suma solo lo `CONFIRMADA`, por día de juego (no por día de reserva), separado en fútbol, vóley y eventos; lo pendiente de pago sale aparte como "falta cobrar". Los bloqueos, anuladas y vencidas no suman. Un cobro confirmado por Yape que luego se anule deja de sumar: el administrador es quien acuerda la devolución.
- **Por confirmar pago:** la agenda muestra arriba todas las reservas pendientes de los próximos 30 días (no solo las del día que se mira), con su contador.
- **Precios:** `V9` fija S/ 80 de día y S/ 130 de noche. Son estimaciones: la Municipalidad de San Miguel cobraba S/ 70 y S/ 120 por su césped artificial (2024). El dueño debe confirmarlos.
- **Mensajes en español:** los errores de validación salen siempre en español (`spring.web.locale`) y nombran el campo como lo ve la persona ("Correo", no "email"). El correo exige un dominio con punto. La búsqueda del historial ignora tildes y mayúsculas.

**Consecuencia:** migración `V9`; `ContabilidadService` y dos endpoints nuevos. Riesgo conocido: acortar una reserva borra filas, así que la contabilidad de un mes ya cerrado puede cambiar si alguien edita una reserva vieja.
