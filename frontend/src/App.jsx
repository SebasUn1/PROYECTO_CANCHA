import { useEffect } from 'react'
import { BrowserRouter, Navigate, Outlet, Route, Routes, useLocation } from 'react-router-dom'
import { AuthProvider, useAuth } from './auth/AuthContext'
import AppLayout from './layouts/AppLayout'
import AgendaPage from './pages/AgendaPage'
import InicioPage from './pages/InicioPage'
import LoginPage from './pages/LoginPage'
import MisReservasPage from './pages/MisReservasPage'
import RegistroPage from './pages/RegistroPage'
import SedePage from './pages/SedePage'

/** Solo deja pasar con sesión válida; espera a que se revalide el token guardado. */
function RutaPrivada() {
  const { session, verificando } = useAuth()
  const location = useLocation()
  if (verificando) return <div className="arranque">Cargando…</div>
  // Se guarda a dónde iba para devolverla ahí después de ingresar.
  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname + location.search }} />
  return <Outlet />
}

/** Login y registro no tienen sentido con la sesión abierta: llevan a "Mis reservas". */
function RutaInvitado() {
  const { session, verificando } = useAuth()
  const location = useLocation()
  if (verificando) return <div className="arranque">Cargando…</div>
  if (session) return <Navigate to={location.state?.from ?? '/mis-reservas'} replace />
  return <Outlet />
}

/** Al cambiar de página se vuelve arriba (React Router no lo hace solo). */
function VolverArriba() {
  const { pathname } = useLocation()
  useEffect(() => {
    window.scrollTo(0, 0)
  }, [pathname])
  return null
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <VolverArriba />
        <Routes>
          <Route element={<AppLayout />}>
            {/* Públicas: ver sedes y horarios no pide cuenta, solo reservar. */}
            <Route path="/" element={<InicioPage />} />
            <Route path="/sedes/:slug" element={<SedePage />} />

            <Route element={<RutaInvitado />}>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/registro" element={<RegistroPage />} />
            </Route>

            <Route element={<RutaPrivada />}>
              <Route path="/mis-reservas" element={<MisReservasPage />} />
              <Route path="/admin/agenda" element={<AgendaPage />} />
              {/* Agrega aquí las páginas privadas nuevas */}
            </Route>
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
