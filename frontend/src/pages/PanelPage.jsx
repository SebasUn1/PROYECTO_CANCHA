import { useAuth } from '../auth/AuthContext'

/** Primera página privada. Cópiala como punto de partida para las demás. */
export default function PanelPage() {
  const { user } = useAuth()

  return (
    <section>
      <h1>Hola, {user?.name}</h1>
      <p>Ya estás dentro. Desde aquí empieza tu aplicación.</p>
    </section>
  )
}
