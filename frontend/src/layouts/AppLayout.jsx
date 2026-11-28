import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../auth/AuthContext'

export default function AppLayout() {
  const { user, logout } = useAuth()

  return (
    <div className="layout">
      <aside className="layout-menu">
        <div className="marca">MiApp</div>
        <nav>
          <NavLink to="/panel">Panel</NavLink>
          {/* Un NavLink por cada página privada nueva */}
        </nav>
      </aside>
      <div className="layout-cuerpo">
        <header className="layout-cabecera">
          <span>
            {user?.name} <small>{user?.role}</small>
          </span>
          <button type="button" className="boton secundario" onClick={logout}>
            Salir
          </button>
        </header>
        <main className="layout-contenido">
          <Outlet />
        </main>
      </div>
    </div>
  )
}
