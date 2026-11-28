# MiApp

Plantilla full-stack: **Spring Boot 4 + PostgreSQL + React/Vite**, con login JWT,
Docker, CI en GitHub Actions y despliegue en Neon + Render + Vercel. Sale de lo
construido en TesisTrack, sin nada propio de ese proyecto.

Ya funciona: registro, login, sesión con revalidación, rutas protegidas, panel
privado, errores en JSON, límite de intentos de login, migraciones y tests.

## Usar la plantilla en un proyecto nuevo

1. Copia esta carpeta con el nombre de tu proyecto (o, si la subiste a GitHub como
   *Template repository*, usa **Use this template**).
2. Renombra `miapp` (ver tabla abajo).
3. Completa `CLAUDE.md` (qué es la app y sus roles) y `docs/decisiones.md`.
4. `git init`, primer commit, subilo a GitHub: el CI corre solo.
5. Despliega temprano siguiendo `docs/despliegue.md`.

### Qué renombrar

| Dónde | Qué |
| --- | --- |
| `backend/pom.xml` | `groupId`, `artifactId`, `name` |
| `backend/src/main/java/com/miapp/` y `src/test/java/com/miapp/` | carpeta y `package com.miapp` en cada `.java` |
| `MiappApplication.java` | nombre de la clase |
| `backend/src/main/resources/application.properties` | `spring.application.name` y los `miapp` por defecto de la BD |
| `docker-compose.yml` | `miapp` en BD, usuario, imágenes y volumen |
| `frontend/package.json`, `index.html`, `AppLayout.jsx`, `InicioPage.jsx` | nombre visible |
| `frontend/vercel.json` | `TU-BACKEND.onrender.com` |
| `CLAUDE.md`, `README.md` | todo |

Truco: pídele a Claude *"Renombra la plantilla de miapp a <nombre> en todos los archivos y carpetas"*.

## Correr en local

Requisitos: JDK 17, Node 22, Docker Desktop.

```bash
# Todo en contenedores → http://localhost:3000
docker compose up --build

# O por separado, para desarrollar con recarga en caliente:
docker compose up -d db          # descomenta antes "ports" del servicio db
cd backend && ./mvnw spring-boot:run -Dspring-boot.run.profiles=dev
cd frontend && npm install && npm run dev   # → http://localhost:5173
```

Swagger: http://localhost:8080/swagger-ui/index.html

## Tests

```bash
cd backend && ./mvnw verify      # unitarios + integración con PostgreSQL real (Testcontainers)
cd frontend && npm run lint && npm test && npm run build
```

## Estructura

```text
.
├── CLAUDE.md                   contexto y reglas para Claude
├── docker-compose.yml          frontend + backend + db
├── .env.example                variables para un servidor
├── .github/workflows/          ci.yml + publicación de imágenes en GHCR
├── docs/                       decisiones.md, despliegue.md
├── backend/                    Spring Boot (Dockerfile, pom.xml, src/)
└── frontend/                   React + Vite (Dockerfile, nginx/, vercel.json, src/)
```

## Endpoints incluidos

| Método | Ruta | Acceso |
| --- | --- | --- |
| POST | `/api/auth/register` | público |
| POST | `/api/auth/login` | público |
| GET | `/api/auth/existe?email=` | público, con límite |
| GET | `/api/auth/me` | con token |
| GET | `/actuator/health` | público |
