# ¿Para qué sirve el backend?

Resumen: la web se vería igual sin backend, pero **no podría reservar de verdad**. En
cuanto dos personas, o un mismo cliente desde el celular y la laptop, quieren ver los
mismos horarios, algo tiene que ser la fuente única de la verdad. Eso es el backend.

## Lo que hace hoy

| Pieza | Qué resuelve | Por qué no puede vivir solo en el frontend |
| --- | --- | --- |
| Horarios (`GET .../disponibilidad`) | Calcula qué turnos están libres, ocupados o pasados | El frontend no sabe qué reservaron los demás |
| Reservar (`POST /api/reservas`) | Aparta 1 a 3 horas seguidas (una fila por hora, mismo `grupo`); sin sesión es un invitado con nombre, correo y teléfono | Dos personas pueden tocar "Reservar" a la vez: solo la base de datos (índice único parcial) deja pasar a una |
| Reglas de negocio | Horario de atención, 30 días máximo, 5 reservas por jugar por correo, cancelar lo pagado hasta 2 horas antes | Quien manipule el navegador se salta cualquier regla que esté solo en la pantalla |
| Pago por comprobante | La reserva nace PENDIENTE y aparta el horario 120 min; el admin la confirma al ver el comprobante de WhatsApp, o vence y se libera | El plazo y el cambio de estado los decide el servidor: si dependieran del navegador, nadie podría fiarse de ellos |
| Código de reserva | Sin cuenta, `RES-` + 8 caracteres identifica la reserva: se ve y se cancela con él | Un código adivinable daría acceso a reservas ajenas: se genera en el servidor, es largo y las consultas se frenan por IP |
| Panel del admin (JWT) | Agenda, historial, cancelar, reserva manual y bloqueo de horas | Datos de otras personas: solo salen con permiso de ADMIN, exigido por `SecurityConfig`. El administrador se crea al arrancar, sin registro |
| Correo de confirmación | Envía el código y los datos (Brevo, opcional, asíncrono) | La clave de la API no puede viajar al navegador |
| Hora de Lima | Un solo reloj para decidir qué turno "ya empezó" | Cada navegador tiene su propia hora y zona |

## Cómo fluye una reserva

```text
Navegador                       Backend (Spring Boot)                 PostgreSQL
   |  GET /api/sedes/surco/disponibilidad?fecha=...  |                    |
   |------------------------------------------------>|  reservas del día  |
   |                                                 |------------------->|
   |<------ cada hora: LIBRE / OCUPADA / PASADA -----|                    |
   |  POST /api/reservas {cancha, fecha, hora, duracion, contacto}   |                    |
   |------------------------------------------------>|  valida reglas     |
   |                                                 |  INSERT (índice    |
   |                                                 |  único = sin doble |
   |                                                 |  reserva)          |
   |<-- 201 {codigo: RES-...} + correo  /  400 "ya fue reservado" -----|
```

## Qué agregar después y qué exigirá del backend

Cada función nueva sigue el mismo camino (migración, entidad, DTOs, servicio con permisos,
controlador, test, y luego la pantalla). Esto es lo que pediría cada una:

| Función futura | Qué suma al backend |
| --- | --- |
| Pago automático (Yape, tarjeta) en lugar del comprobante manual | Un proveedor de pagos; el servidor crea el cobro y **recibe el aviso de pago confirmado** (webhook). El frontend nunca confirma un pago. El estado `PENDIENTE` con vencimiento ya existe: el aviso del proveedor la pasaría a `CONFIRMADA` sin que el administrador intervenga |
| Avisos por WhatsApp o recordatorios | Un servicio de mensajes y tareas programadas (recordatorio 2 horas antes). El correo de confirmación ya existe |
| Panel para editar sedes, canchas y precios | Endpoints `ADMIN` de alta y edición; hoy se cambian con una migración SQL |
| Reserva recurrente ("todos los jueves") | Generar varias reservas de forma atómica, con un `grupo` por cada una |
| Fotos de las canchas | Almacenamiento de archivos (el stack ya tiene subida multipart) |
| Torneos, membresías, cumpleaños | Entidades y reglas propias de cada una |
| Reportes (ocupación, ingresos) | Consultas agregadas sobre `reservas` |
| Varios administradores por sede | Relación usuario-sede y permisos por sede |

## Qué NO hace falta mientras sea demo

- Pagos, correos, WhatsApp automático y subida de fotos.
- Desplegar: Neon + Render + Vercel se ve cuando la demo esté aprobada (`docs/despliegue.md`).
