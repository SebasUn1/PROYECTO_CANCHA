import { useCallback, useEffect, useState } from 'react'

/**
 * Carga datos al montar (y cuando cambian `deps`), con estado de carga y de error.
 * Ignora la respuesta de una petición vieja si ya se pidió otra (por ejemplo, al
 * cambiar de día rápido en la grilla), para que no pise a la más reciente.
 */
export function useCarga(cargar, deps) {
  const [estado, setEstado] = useState({ datos: null, error: '', cargando: true })
  const [version, setVersion] = useState(0)

  useEffect(() => {
    let vigente = true
    setEstado((actual) => ({ ...actual, error: '', cargando: true }))
    cargar()
      .then((datos) => vigente && setEstado({ datos, error: '', cargando: false }))
      .catch((err) => vigente && setEstado({ datos: null, error: err.message, cargando: false }))
    return () => {
      vigente = false
    }
    // `cargar` se redefine en cada render: lo que decide si se vuelve a pedir son `deps` y `version`.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version])

  const recargar = useCallback(() => setVersion((v) => v + 1), [])
  return { ...estado, recargar }
}
