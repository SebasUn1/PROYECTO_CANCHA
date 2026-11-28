# Cancha Viva

Web para promocionar y reservar canchas de fútbol sintético: 4 sedes en 4 distritos de
Lima (Los Olivos, San Miguel, Santiago de Surco y Ate). Cualquiera ve sedes y horarios
libres; para reservar hace falta una cuenta. **No hay pagos**: la reserva aparta el
turno y se paga en el local.

Stack: **Spring Boot 4 + PostgreSQL + React/Vite** (la plantilla de TesisTrack).

## Probarla en tu PC

Tienes tres formas, de la más simple a la más completa.

### 1. Solo el diseño, sin Java ni Docker (la más rápida)

Requisito: Node 22.

```bash
cd frontend
npm install
npm run demo        # http://localhost:5173
```

Levanta el frontend y una API de demostración en memoria (`frontend/dev/mock-api.mjs`)
que responde igual que el backend real. Al apagarla se pierden usuarios y reservas.

- Cualquier correo se registra; si empieza con `admin` (por ejemplo `admin@demo.pe`) es
  administrador y ve la sección **Agenda**.
- Si pruebas de noche y casi no quedan horas libres hoy, simula otra hora:
  `MOCK_HORA=17 npm run demo` (en Windows cmd: `set MOCK_HORA=17 && npm run demo`).

### 2. Todo junto con Docker (frontend + backend + base de datos)

Requisito: Docker Desktop.

```bash
docker compose up --build     # http://localhost:3000
```

Para ser administrador en este modo, regístrate en la web y luego, en la base:

```bash
docker compose exec db psql -U cancha -d cancha \
  -c "update users set role = 'ADMIN' where email = 'tu@correo.com';"
```

### 3. Para desarrollar con recarga en caliente

Requisitos: JDK 17, Node 22 y Docker (para la base).

```bash
docker compose up -d db          # antes, descomenta "ports" del servicio db en docker-compose.yml
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev     # API en :8080
cd frontend && npm install && npm run dev                               # web en :5173
```

Swagger: http://localhost:8080/swagger-ui/index.html

## Tests

```bash
cd backend && ./mvnw verify      # integración con PostgreSQL real (Testcontainers, necesita Docker)
cd frontend && npm run lint && npm test && npm run build
```

## Qué hay

| Ruta de la web | Quién | Qué es |
| --- | --- | --- |
| `/` | todos | Portada: horas libres de hoy por sede, sedes y cómo reservar |
| `/sedes/:slug` | todos | Ficha de la sede y grilla de horarios por cancha |
| `/login`, `/registro` | invitados | Cuenta (al terminar vuelve al turno que se estaba eligiendo) |
| `/mis-reservas` | con sesión | Próximas y historial, con cancelación |
| `/admin/agenda` | ADMIN | Reservas del día por sede y total por cobrar |

| Método | Ruta API | Acceso |
| --- | --- | --- |
| GET | `/api/sedes`, `/api/sedes/{slug}` | público |
| GET | `/api/sedes/{slug}/disponibilidad?fecha=AAAA-MM-DD` | público |
| POST | `/api/reservas` | con sesión |
| GET | `/api/reservas/mias` | con sesión |
| DELETE | `/api/reservas/{id}` | dueño de la reserva o ADMIN |
| GET | `/api/admin/agenda?fecha=` | solo ADMIN |
| POST | `/api/auth/register`, `/api/auth/login` | público |

## Datos de ejemplo

Las 4 sedes, sus 10 canchas, precios, direcciones y teléfonos son de **demostración**
(`backend/src/main/resources/db/migration/V3__datos_demo.sql`). Cámbialos por los reales
con una migración nueva (`V4__...`); no se edita una migración ya aplicada. El nombre de
la marca y el WhatsApp están en `frontend/src/config/marca.js`.

## Más

- `docs/backend.md`: qué hace el backend y cuándo hace falta cada pieza.
- `docs/decisiones.md`: el porqué de cada decisión.
- `docs/despliegue.md`: Neon + Render + Vercel (para más adelante).
