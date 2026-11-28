# ¿Para qué sirve el backend?

Resumen: la web se vería igual sin backend, pero **no podría reservar de verdad**. En
cuanto dos personas, o un mismo cliente desde el celular y la laptop, quieren ver los
mismos horarios, algo tiene que ser la fuente única de la verdad. Eso es el backend.

## Lo que hace hoy

| Pieza | Qué resuelve | Por qué no puede vivir solo en el frontend |
| --- | --- | --- |
| Horarios (`GET .../disponibilidad`) | Calcula qué turnos están libres, ocupados o pasados | El frontend no sabe qué reservaron los demás |
| Reservar (`POST /api/reservas`) | Aparta un turno de una hora | Dos personas pueden tocar "Reservar" a la vez: solo la base de datos (índice único parcial) deja pasar a una |
| Reglas de negocio | Horario de atención, 30 días máximo, 5 pendientes por persona, cancelar hasta 2 horas antes | Quien manipule el navegador se salta cualquier regla que esté solo en la pantalla |
| Cuentas (JWT) | Registro e ingreso; cada quien ve solo sus reservas | Un archivo estático no puede guardar contraseñas ni separar a las personas |
| Agenda del admin | Quién juega en cada cancha y cuánto cobrar | Datos de otras personas: solo salen con permiso de ADMIN, validado en el servidor |
| Hora de Lima | Un solo reloj para decidir qué turno "ya empezó" | Cada navegador tiene su propia hora y zona |

## Cómo fluye una reserva

```text
Navegador                       Backend (Spring Boot)                 PostgreSQL
   |  GET /api/sedes/surco/disponibilidad?fecha=...  |                    |
   |------------------------------------------------>|  reservas del día  |
   |                                                 |------------------->|
   |<------ cada hora: LIBRE / OCUPADA / PASADA -----|                    |
   |  POST /api/reservas {canchaId, fecha, hora}     |                    |
   |------------------------------------------------>|  valida reglas     |
   |                                                 |  INSERT (índice    |
   |                                                 |  único = sin doble |
   |                                                 |  reserva)          |
   |<------------- 201 reserva  /  400 "ya fue reservado" ---------------|
```

## Qué agregar después y qué exigirá del backend

Cada función nueva sigue el mismo camino (migración, entidad, DTOs, servicio con permisos,
controlador, test, y luego la pantalla). Esto es lo que pediría cada una:

| Función futura | Qué suma al backend |
| --- | --- |
| Pagos o adelanto (Yape, tarjeta) | Un proveedor de pagos; el servidor crea el cobro y **recibe el aviso de pago confirmado** (webhook). El frontend nunca confirma un pago. Estado de reserva nuevo: `PENDIENTE_PAGO` con vencimiento |
| Avisos por WhatsApp o correo | Un servicio de mensajes y tareas programadas (recordatorio 2 horas antes) |
| Panel para editar sedes, canchas y precios | Endpoints `ADMIN` de alta y edición; hoy se cambian con una migración SQL |
| Bloquear horarios (mantenimiento, torneo) | Tabla de bloqueos que la grilla trate como ocupado |
| Reserva de varias horas seguidas o recurrente ("todos los jueves") | Reservar un conjunto de turnos de forma atómica |
| Fotos de las canchas | Almacenamiento de archivos (el stack ya tiene subida multipart) |
| Torneos, membresías, cumpleaños | Entidades y reglas propias de cada una |
| Reportes (ocupación, ingresos) | Consultas agregadas sobre `reservas` |
| Varios administradores por sede | Relación usuario-sede y permisos por sede |

## Qué NO hace falta mientras sea demo

- Pagos, correos, WhatsApp automático y subida de fotos.
- Desplegar: Neon + Render + Vercel se ve cuando la demo esté aprobada (`docs/despliegue.md`).
