# Despliegue en producción (Neon + Render + Vercel)

Hazlo temprano, con solo el login funcionando: los problemas de SSL, CORS y
rewrites aparecen aquí, no la semana de entrega. Orden: base → backend → frontend.

## 1. Base de datos — Neon

1. Crear proyecto en https://neon.tech (región cercana a la de Render).
2. De la cadena de conexión, anotar host, base, usuario y clave.

## 2. Backend — Render

1. *New → Web Service* → conectar el repo de GitHub.
2. *Root Directory*: `backend` · *Runtime*: **Docker** (usa `backend/Dockerfile`).
3. *Health Check Path*: `/actuator/health`.
4. Variables de entorno:

| Variable | Valor |
| --- | --- |
| `DB_HOST` | host de Neon (`ep-...neon.tech`) |
| `DB_PORT` | `5432` |
| `DB_NAME` | base de Neon |
| `DB_USER` / `DB_PASSWORD` | credenciales de Neon |
| `DB_PARAMS` | `?sslmode=require` |
| `JWT_SECRET` | `openssl rand -base64 48` (nunca la de desarrollo) |
| `CORS_ALLOWED_ORIGINS` | `https://TU-APP.vercel.app` |
| `ADMIN_EMAIL` | correo con el que entras a `/admin` |
| `ADMIN_PASSWORD` | clave de al menos 10 caracteres (solo en Render, nunca en el repo) |
| `APP_URL` | `https://TU-APP.vercel.app` (el botón "Ver detalles de mi reserva" del correo apunta aquí) |
| `BREVO_API_KEY` / `EMAIL_REMITENTE` | opcionales; ver "Correo de confirmación" |
| `MINUTOS_PAGO` | opcional (120): minutos que tiene el cliente para mandar su comprobante antes de que el horario se libere |

`PORT` lo pone Render solo. Flyway crea las tablas en el primer arranque.

Probar: `https://TU-BACKEND.onrender.com/actuator/health` y `/swagger-ui/index.html`.

## 3. Frontend — Vercel

1. En `frontend/vercel.json`, cambiar `https://TU-BACKEND.onrender.com` por la URL real. Commit y push.
2. *Add New → Project* → importar el repo. *Root Directory*: `frontend`. Framework: Vite.
3. No hace falta `VITE_API_URL`: el rewrite reenvía `/api` a Render, así no hay CORS.

## Correo de confirmación (opcional)

Sin estas dos variables la app funciona igual, solo que no envía correos (el código se ve en pantalla).

1. Crea una cuenta gratis en https://www.brevo.com (hasta 300 correos al día).
2. *Senders & IP → Senders*: agrega y **verifica** el correo remitente. Ese es `EMAIL_REMITENTE`.
3. *SMTP & API → API Keys*: crea una clave. Esa es `BREVO_API_KEY` (cópiala solo a Render).
4. Reserva con un correo tuyo y revisa también la carpeta de spam.

## 4. Verificar

- [ ] `/actuator/health` responde `UP`
- [ ] Swagger carga
- [ ] Se puede reservar sin cuenta desde la URL de Vercel y aparece el código de reserva
- [ ] Con el código (`/reserva/RES-...`) se ve y se cancela la reserva
- [ ] `/admin` entra con `ADMIN_EMAIL` y `ADMIN_PASSWORD`, y se ven la agenda y el historial
- [ ] Recargar `/admin` o `/reserva/RES-...` en Vercel no da 404

## Notas

- El plan gratuito de Render duerme el servicio; la primera petición tarda. Antes de una demo, abre `/actuator/health`.
- El administrador se crea solo al arrancar con `ADMIN_EMAIL` y `ADMIN_PASSWORD`; para cambiar la clave, cambia la variable y reinicia. No hay registro de cuentas.
- Pago por comprobante: el número de WhatsApp al que escribe el cliente es el `telefono` de cada sede (hoy son los de `V3__datos_demo.sql`, de mentira). Antes de abrir al público, cámbialos por los reales con una migración nueva (V7...), con 9 dígitos o con +51. Si cambias `MINUTOS_PAGO`, cámbialo también en `frontend/src/utils/pago.js`.
- La migración V5 borra las cuentas de clientes que existieran en la base.
- Alternativa propia: un servidor con Docker, `.env` con los secretos y `docker compose up -d`.
