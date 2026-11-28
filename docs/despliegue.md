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

`PORT` lo pone Render solo. Flyway crea las tablas en el primer arranque.

Probar: `https://TU-BACKEND.onrender.com/actuator/health` y `/swagger-ui/index.html`.

## 3. Frontend — Vercel

1. En `frontend/vercel.json`, cambiar `https://TU-BACKEND.onrender.com` por la URL real. Commit y push.
2. *Add New → Project* → importar el repo. *Root Directory*: `frontend`. Framework: Vite.
3. No hace falta `VITE_API_URL`: el rewrite reenvía `/api` a Render, así no hay CORS.

## 4. Verificar

- [ ] `/actuator/health` responde `UP`
- [ ] Swagger carga
- [ ] Registro y login funcionan desde la URL de Vercel
- [ ] Recargar `/panel` en Vercel no da 404

## Notas

- El plan gratuito de Render duerme el servicio; la primera petición tarda. Antes de una demo, abre `/actuator/health`.
- Para crear un admin: conéctate a Neon (SQL Editor) y `update users set role = 'ADMIN' where email = '...';`
- Alternativa propia: un servidor con Docker, `.env` con los secretos y `docker compose up -d`.
