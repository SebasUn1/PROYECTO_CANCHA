# MiApp

> Plantilla: reemplaza "MiApp" y completa "Qué es" antes de empezar. Claude lee este
> archivo al comenzar cada sesión, así que lo que esté aquí no hace falta repetirlo.

## Qué es
Una línea sobre la aplicación. Usuarios y roles: USER (cualquiera que se registra),
ADMIN (se asigna por SQL). Qué NO es (fuera de alcance): ...

## Stack (no cambiar sin preguntar)
- Backend: Java 17, Spring Boot 4, Spring Security + JWT, JPA, PostgreSQL 16, Flyway
- Frontend: React 18 + Vite, JavaScript, React Router, CSS plano
- Infra: Docker, GitHub Actions, Neon (BD) + Render (backend) + Vercel (frontend)

## Estructura
- `backend/src/main/java/com/miapp/`
  - `controller/` endpoints REST (solo traducen HTTP ↔ servicio)
  - `service/` reglas de negocio y PERMISOS
  - `repository/` Spring Data JPA · `model/` entidades · `dto/` requests y respuestas
  - `config/` seguridad, CORS, errores, excepciones
- `backend/src/main/resources/db/migration/` migraciones Flyway
- `frontend/src/` → `api/` (una función por endpoint), `auth/`, `pages/`, `components/`, `layouts/`, `hooks/`, `utils/`, `styles/`
- `docs/` decisiones y despliegue

## Comandos
- Backend: `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` (API en :8080, necesita la BD)
- Tests backend: `cd backend && ./mvnw verify` (necesita Docker: Testcontainers)
- Frontend: `cd frontend && npm run dev` (:5173, proxy de /api al 8080) · `npm run lint` · `npm test` · `npm run build`
- Todo junto: `docker compose up --build` → http://localhost:3000

## Reglas
- Toda respuesta de error de la API es `{"error": "mensaje"}` en español; se lanza
  `NotFoundException`, `ForbiddenException` o `IllegalArgumentException` y la traduce `ApiExceptionHandler`.
- Cambio de esquema = migración Flyway NUEVA (`V2__...sql`). Nunca editar una ya aplicada.
- Los permisos se validan en el service, no solo ocultando botones en el frontend.
- Las entidades nunca salen por la API: siempre un DTO (sin passwordHash ni datos de otros).
- Cada endpoint nuevo lleva su test de integración (extender `IntegracionTest`).
- El frontend llama siempre a rutas relativas `/api/...` mediante `src/api/client.js`.
- Secretos solo por variables de entorno. Nunca en el código ni en el repo.
- Comentarios explican el porqué, no el qué.
- Antes de commitear: lint, tests y build en verde. Un cambio por commit.

## Cómo agregar una funcionalidad (orden)
1. Migración `V<n>__<nombre>.sql`
2. Entidad en `model/` + repositorio
3. DTOs de request y respuesta
4. Servicio con las reglas y permisos
5. Controlador
6. Test de integración
7. Funciones en `frontend/src/api/`, página en `pages/`, ruta en `App.jsx` y enlace en `AppLayout.jsx`

## Decisiones
Ver `docs/decisiones.md`. No reabrir una decisión cerrada sin preguntar; registrar las nuevas ahí.
