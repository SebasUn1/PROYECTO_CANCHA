# Guía para colaborar en Cancha Viva (para Claude Code)

> Estás ayudando a una persona que se une a este proyecto. Puede ser principiante en DevOps:
> explica el porqué de cada paso, da comandos listos para copiar y pasos cortos numerados.
> Responde en español. Antes de actuar, lee `CLAUDE.md` (reglas y estructura) y `docs/decisiones.md`
> (decisiones cerradas: no las reabras sin preguntar).

## 1. Qué es el proyecto
Web para promocionar y reservar canchas de fútbol sintético por hora (4 sedes en Lima).
Stack: Spring Boot 4 + PostgreSQL + Flyway (backend), React 18 + Vite (frontend), Docker.
Producción: Neon (BD) + Render (backend) + Vercel (frontend).

## 2. Preparar el entorno
Comprueba qué tiene instalado y guía la instalación de lo que falte:

| Herramienta | Para qué | Comprobar |
|---|---|---|
| Git | bajar y subir código | `git --version` |
| VS Code | editor | — |
| Node 22 | frontend | `node -v` |
| Docker Desktop | levantar todo y tests del backend (Testcontainers) | `docker --version` |
| JDK 17 | solo si toca el backend sin Docker (`./mvnw`) | `java -version` |

Si solo hará frontend/diseño, bastan Git, VS Code y Node (usa la demo, ver abajo).

Si `docker` no se reconoce en Windows: reabrir VS Code o agregar
`C:\Program Files\Docker\Docker\resources\bin` al PATH.

## 3. Clonar y configurar
1. Debe haber aceptado la invitación como colaborador (llega a su correo desde GitHub).
2. Clonar:
   ```bash
   git clone https://github.com/SebasUn1/PROYECTO_CANCHA.git
   cd PROYECTO_CANCHA
   ```
3. Crear un archivo `.env` en la raíz (está en `.gitignore`, **nunca se sube**):
   ```
   ADMIN_EMAIL=admin@cancha.local
   ADMIN_PASSWORD=pon-una-clave-local
   ```
   - No pidas ni uses la `BREVO_API_KEY` de otra persona. Sin ella el correo no se envía y todo lo demás funciona.
   - Nunca escribas secretos en el código, en el repo ni en archivos que se suban.

## 4. Ejecutar
- Todo junto: `docker compose up --build` → http://localhost:3000 (panel en `/admin` con el ADMIN del `.env`).
- Solo diseño, sin Java ni Docker: `cd frontend && npm install && npm run demo`
  (admin de la demo: `admin@demo.local` / `demo-admin-1234`).
- Frontend en desarrollo: `cd frontend && npm run dev` (:5173, proxy de `/api` al 8080).
- Backend: `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` (necesita la BD).
- Si un puerto está ocupado (3000, 5173, 8080, 5433), averigua quién lo usa antes de culpar al código:
  `Get-NetTCPConnection -LocalPort N -State Listen`. Detén ese proceso o cambia el puerto del host.

## 5. Flujo de trabajo con Git (obligatorio)
No se sube directo a `main`. Cada tarea va en su rama y entra por Pull Request.

1. Actualizar: `git checkout main && git pull`
2. Rama nueva: `git checkout -b feature/nombre-corto`
3. Trabajar con commits pequeños, **un cambio por commit**, con mensaje claro en español.
4. Antes de commitear, todo en verde:
   - Frontend: `cd frontend && npm run lint && npm test -- --pool=vmThreads && npm run build`
   - Backend: `cd backend && ./mvnw verify` (necesita Docker abierto)
5. Subir: `git push -u origin feature/nombre-corto`
6. Abrir el Pull Request hacia `main` en GitHub. Lo revisa y fusiona el dueño del repo.
7. Para la tarea siguiente, volver a `main` y hacer `git pull` primero.

Errores típicos:
- `git commit` sin nada en staging → `git add .`
- `remote origin already exists` → `git remote set-url origin <url>`
- Push con "Password authentication not supported" → usar token (scope `repo`), Credential Manager o `gh auth login`.
- Conflicto al hacer pull → no borres cambios ajenos; explica el conflicto y resuélvelo con la persona.

Para no pisarse: coordinar la zona de trabajo (por ejemplo uno en `frontend/` y otro en `backend/`) y avisar antes de tocar el mismo archivo.

## 6. Reglas del proyecto que no se rompen
(Resumen; el detalle está en `CLAUDE.md`.)
- Cambio de esquema = migración Flyway **nueva** (`V7__...sql`). Nunca editar una ya aplicada.
- Orden para una funcionalidad: migración → entidad+repositorio → DTOs → servicio (reglas y permisos) → controlador → test de integración → `frontend/src/api/` → página → ruta y enlace.
- Los permisos se validan en el service, no solo ocultando botones.
- Las entidades nunca salen por la API: siempre un DTO.
- Errores de la API: `{"error": "mensaje"}` en español.
- El frontend llama a rutas relativas `/api/...` mediante `src/api/client.js`.
- Si cambias un endpoint o DTO, actualiza también `frontend/dev/mock-api.mjs`.
- La hora del negocio es America/Lima: en el backend se usa el `Clock` inyectado, nunca `LocalDate.now()`.
- Cada endpoint nuevo lleva su test de integración (extender `IntegracionTest`).
- No cambiar el stack ni reabrir decisiones cerradas sin preguntar; las nuevas se registran en `docs/decisiones.md`.
- Comentarios explican el porqué, no el qué.

## 7. Cómo diagnosticar
Separa siempre "¿falla el backend o el frontend?". Prueba el backend directo con `curl` antes de tocar el frontend.
Orden: ¿carga la página? → ¿responde la API directo? → ¿el backend llega a la BD (logs, línea `Caused by:`)? → ¿la BD está arriba?
Verifica con `curl` o logs antes de afirmar que algo funciona.

## 8. Despliegue
No despliega nadie por su cuenta: el push a `main` (tras el merge del PR) dispara el despliegue en Render/Vercel.
Variables y pasos en `docs/despliegue.md`. No toques variables de producción sin avisar al dueño del repo.
