import { Link, NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { enlaceWhatsapp, MARCA } from '../config/marca'

/** Cabecera y pie de todo el sitio. Las páginas públicas y las privadas comparten marco. */
export default function AppLayout() {
  const { user, logout } = useAuth()
  const primerNombre = user?.name?.split(' ')[0]

  return (
    <div className="sitio">
      <header className="cabecera">
        <div className="contenedor cabecera-dentro">
          <Link to="/" className="logo">{MARCA.nombre}</Link>
          <nav aria-label="Principal">
            <a href="/#sedes">Sedes</a>
            <a href="/#como" className="solo-ancho">Cómo reservar</a>
            {user && <NavLink to="/mis-reservas">Mis reservas</NavLink>}
            {user?.role === 'ADMIN' && <NavLink to="/admin/agenda">Agenda</NavLink>}
            {/* Un NavLink por cada página nueva */}
          </nav>
          <div className="cabecera-usuario">
            {user ? (
              <>
                <span className="solo-ancho">Hola, {primerNombre}</span>
                <button type="button" className="boton secundario" onClick={logout}>Salir</button>
              </>
            ) : (
              <>
                <Link to="/registro" className="solo-ancho">Crear cuenta</Link>
                <Link to="/login" className="boton">Ingresar</Link>
              </>
            )}
          </div>
        </div>
      </header>

      <main>
        <Outlet />
      </main>

      <footer className="pie">
        <div className="contenedor pie-dentro">
          <p className="pie-marca">{MARCA.nombre}</p>
          <p>
            Reservas y consultas por WhatsApp:{' '}
            <a href={enlaceWhatsapp('Hola, quiero reservar una cancha')} target="_blank" rel="noreferrer">
              {MARCA.whatsappVisible}
            </a>
          </p>
          <p className="pie-nota">Precios referenciales por hora. El pago se hace en el local.</p>
        </div>
      </footer>
    </div>
  )
}
