# Cancha Viva

> Claude lee este archivo al comenzar cada sesión, así que lo que esté aquí no hace falta repetirlo.

## Qué es
Web para promocionar y reservar canchas de fútbol sintético por hora, con 4 sedes en 4
distritos de Lima. Ver sedes y horarios es público; reservar pide cuenta.
Roles: USER (cualquiera que se registra), ADMIN (se asigna por SQL; ve la agenda del día).
Qué NO es (por ahora): no cobra en línea (se paga en el local), no envía avisos por
WhatsApp/correo, no tiene panel para editar sedes ni precios (se cambian con migraciones).
Los datos de sedes de `V3__datos_demo.sql` son de ejemplo.

## Stack (no cambiar sin preguntar)
- Backend: Java 17, Spring Boot 4, Spring Security + JWT, JPA, PostgreSQL 16, Flyway
- Frontend: React 18 + Vite, JavaScript, React Router, CSS plano
- Infra: Docker, GitHub Actions, Neon (BD) + Render (backend) + Vercel (frontend)

## Estructura
- `backend/src/main/java/com/cancha/`
  - `controller/` endpoints REST (solo traducen HTTP ↔ servicio)
  - `service/` reglas de negocio y PERMISOS
  - `repository/` Spring Data JPA · `model/` entidades · `dto/` requests y respuestas
  - `config/` seguridad, CORS, errores, excepciones
- `backend/src/main/resources/db/migration/` migraciones Flyway
- `frontend/src/` → `api/` (una función por endpoint), `auth/`, `pages/`, `components/`, `layouts/`, `hooks/`, `utils/`, `styles/`
- `frontend/dev/` API de demostración en memoria (`npm run demo`), solo para diseñar sin Java ni Docker
- `docs/` decisiones, backend (qué hace y qué exigirá cada función futura) y despliegue

## Comandos
- Backend: `cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev` (API en :8080, necesita la BD)
- Tests backend: `cd backend && ./mvnw verify` (necesita Docker: Testcontainers)
- Frontend: `cd frontend && npm run dev` (:5173, proxy de /api al 8080) · `npm run lint` · `npm test` · `npm run build`
- Todo junto: `docker compose up --build` → http://localhost:3000
- Solo diseño, sin Java ni Docker: `cd frontend && npm run demo` (`MOCK_HORA=17` simula la hora)

## Reglas
- Toda respuesta de error de la API es `{"error": "mensaje"}` en español; se lanza
  `NotFoundException`, `ForbiddenException` o `IllegalArgumentException` y la traduce `ApiExceptionHandler`.
- Cambio de esquema = migración Flyway NUEVA (`V2__...sql`). Nunca editar una ya aplicada.
- Los permisos se validan en el service, no solo ocultando botones en el frontend.
- Las entidades nunca salen por la API: siempre un DTO (sin passwordHash ni datos de otros).
- Cada endpoint nuevo lleva su test de integración (extender `IntegracionTest`).
- El frontend llama siempre a rutas relativas `/api/...` mediante `src/api/client.js`.
- Secretos solo por variables de entorno. Nunca en el código ni en el repo.
- Si cambias un endpoint o un DTO, actualiza también `frontend/dev/mock-api.mjs` (si no, la demo miente).
- La hora del negocio es America/Lima: en el backend se usa el `Clock` inyectado, nunca `LocalDate.now()` suelto.
- Si cambias precios o datos de las sedes, es una migración nueva (V4, V5...), no editar V3.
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
