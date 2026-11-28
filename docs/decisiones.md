# Decisiones del proyecto

El código guarda el *qué*; este archivo guarda el *por qué*, con las alternativas
que se descartaron. Una decisión que solo vive en el código está a medio tomar.

Formato de cada decisión nueva (numeradas, nunca se reutiliza un número):

```markdown
## Decisión N - Título corto

¿La pregunta concreta que había que responder?

**Estado:** cerrada (AAAA-MM-DD) — **la respuesta en pocas palabras**

Qué se resolvió y por qué. Qué alternativa se descartó y por qué.

**Consecuencia:** el efecto concreto en el modelo, la API o la UI.
```

---

## Decisión 1 - Stack base

¿Con qué tecnologías se construye?

**Estado:** cerrada — **Spring Boot 4 + PostgreSQL + React/Vite, desplegado en Neon + Render + Vercel**

Se parte de la plantilla probada en TesisTrack: API REST stateless con JWT, esquema
versionado con Flyway, SPA que habla solo con rutas relativas `/api`.

**Consecuencia:** ver `CLAUDE.md` para las reglas que se derivan de esto.
