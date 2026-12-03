import { Link, NavLink, Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'
import { MARCA } from '../config/marca'

/** Marco del panel: solo deja pasar a un administrador con sesión válida. */
export default function AdminLayout() {
  const { session, user, verificando, logout } = useAuth()
  const location = useLocation()

  if (verificando) return <div className="arranque">Cargando…</div>
  if (!session || user?.role !== 'ADMIN') {
    return <Navigate to="/admin/login" replace state={{ from: location.pathname }} />
  }

  return (
    <div className="sitio">
      <header className="cabecera cabecera-admin">
        <div className="contenedor cabecera-dentro">
          <span className="logo">{MARCA.nombre} <small>Administración</small></span>
          <nav aria-label="Panel">
            <NavLink to="/admin" end>Agenda</NavLink>
            <NavLink to="/admin/historial">Historial</NavLink>
            <NavLink to="/admin/contabilidad">Contabilidad</NavLink>
            <Link to="/" className="solo-ancho">Ver sitio</Link>
          </nav>
          <div className="cabecera-usuario">
            <button type="button" className="boton secundario" onClick={logout}>Salir</button>
          </div>
        </div>
      </header>
      <main>
        <Outlet />
      </main>
    </div>
  )
}
