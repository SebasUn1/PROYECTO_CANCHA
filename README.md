# Cancha Viva

Web para promocionar y reservar la cancha de fútbol sintético **Campo Deportivo La 5**
(Av. La Paz 526, San Miguel, Lima). Cualquiera ve el local y sus horarios
libres y reserva **sin crear cuenta** (para fútbol o vóley; los eventos se coordinan por WhatsApp): elige cancha, día y hasta 3 horas seguidas, y recibe un
código de reserva (también por correo) para verla o cancelarla. **No hay pasarela de pago**: la reserva nace "por pagar" y
aparta el turno 120 minutos; el cliente manda su comprobante por WhatsApp y el administrador la confirma (si no paga, el horario se libera). El dueño gestiona todo desde un panel en `/admin`.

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
que responde igual que el backend real. Al apagarla se pierden las reservas.

- El panel está en http://localhost:5173/admin: `admin@demo.local` / `demo-admin-1234`.
- Si pruebas de noche y casi no quedan horas libres hoy, simula otra hora:
  `MOCK_HORA=17 npm run demo` (en Windows cmd: `set MOCK_HORA=17 && npm run demo`).

### 2. Todo junto con Docker (frontend + backend + base de datos)

Requisito: Docker Desktop.

```bash
docker compose up --build     # http://localhost:3000
```

Para entrar al panel (`/admin`) define el administrador en un archivo `.env` junto al
`docker-compose.yml` (copia `.env.example`, que no se sube a GitHub):

```
ADMIN_EMAIL=tu@correo.com
ADMIN_PASSWORD=una-clave-de-al-menos-10-caracteres
```

El administrador se crea al arrancar; no existe registro de cuentas. Para recibir los
correos de confirmación configura Brevo (ver `docs/despliegue.md`); sin eso, todo funciona
igual pero no se envían.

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
| `/reserva`, `/reserva/:codigo` | todos | Consultar, ver y cancelar una reserva con su código |
| `/admin/login` | todos | Ingreso del administrador |
| `/admin` | ADMIN | Agenda del día, reserva manual y bloqueo de horas |
| `/admin/historial` | ADMIN | Todas las reservas con filtros, canceladas incluidas |

| Método | Ruta API | Acceso |
| --- | --- | --- |
| GET | `/api/sedes`, `/api/sedes/{slug}` | público |
| GET | `/api/sedes/{slug}/disponibilidad?fecha=AAAA-MM-DD` | público |
| POST | `/api/reservas` | público (sin cuenta; límite por IP) |
| GET, DELETE | `/api/reservas/{codigo}` | público: quien tiene el código |
| POST | `/api/auth/login` | administrador |
| GET | `/api/admin/agenda?fecha=`, `/api/admin/historial?desde=&hasta=&sede=&estado=&q=` | solo ADMIN |
| POST | `/api/admin/reservas`, `/api/admin/bloqueos` | solo ADMIN |
| DELETE | `/api/admin/reservas/{id}` | solo ADMIN |

## Datos de ejemplo

El nombre y la dirección del local son reales (migración `V7`). El teléfono, los precios (S/ 80 día y S/ 130 noche desde la migración `V9`),
el tipo de cancha (Fútbol 7) y el horario (9:00 a medianoche) son **provisionales** (precios actuales: S/ 80 de día y S/ 130 de noche, migración `V9`), y las otras sedes y canchas de la demo
(`V3__datos_demo.sql`) quedaron desactivadas, no borradas. Cambia lo provisional
con una migración nueva (`V8__...`); no se edita una migración ya aplicada. El nombre de
la marca y el WhatsApp están en `frontend/src/config/marca.js`.

Para ver el panel con vida hay reservas **simuladas** en `docs/datos-simulados.sql` (no es una
migración: se ejecuta a mano y nunca llega sola a producción; las instrucciones están en el archivo).

## Más

- `docs/backend.md`: qué hace el backend y cuándo hace falta cada pieza.
- `docs/decisiones.md`: el porqué de cada decisión.
- `docs/despliegue.md`: Neon + Render + Vercel (para más adelante).
