import { Link, NavLink, Outlet } from 'react-router-dom'
import { enlaceWhatsapp, MARCA } from '../config/marca'

/** Cabecera y pie del sitio público. Sin cuentas: se reserva con nombre, correo y teléfono. */
export default function AppLayout() {
  return (
    <div className="sitio">
      <header className="cabecera">
        <div className="contenedor cabecera-dentro">
          <Link to="/" className="logo">{MARCA.nombre}</Link>
          <nav aria-label="Principal">
            <a href="/#local">Dónde jugar</a>
            <a href="/#eventos" className="solo-ancho">Eventos</a>
            <a href="/#como" className="solo-ancho">Cómo reservar</a>
            <NavLink to="/reserva">Consultar mi reserva</NavLink>
          </nav>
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
          <p className="pie-nota">
            Precios por hora. Pagas por Yape o transferencia y envías el comprobante por WhatsApp. · <Link to="/admin">Administración</Link>
          </p>
        </div>
      </footer>
    </div>
  )
}
