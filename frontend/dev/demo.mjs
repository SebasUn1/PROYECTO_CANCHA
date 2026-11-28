/**
 * `npm run demo`: levanta la API de demostración (:8080) y el frontend (:5173) con
 * un solo comando, sin Java ni Docker. Es un solo proceso de Node a propósito: un
 * script de npm con `&` o `&&` no funciona igual en Windows que en Linux/Mac.
 */
import { createServer } from 'vite'
import { iniciarMock } from './mock-api.mjs'

iniciarMock(8080)
const vite = await createServer()
await vite.listen()
vite.printUrls()
