import { useEffect } from 'react'
import { BrowserRouter, Navigate, Route, Routes, useLocation } from 'react-router-dom'
import { AuthProvider } from './auth/AuthContext'
import AdminLayout from './layouts/AdminLayout'
import AppLayout from './layouts/AppLayout'
import ConsultarPage from './pages/ConsultarPage'
import InicioPage from './pages/InicioPage'
import ReservaPage from './pages/ReservaPage'
import SedePage from './pages/SedePage'
import AdminAgendaPage from './pages/admin/AdminAgendaPage'
import AdminContabilidadPage from './pages/admin/AdminContabilidadPage'
import AdminHistorialPage from './pages/admin/AdminHistorialPage'
import AdminLoginPage from './pages/admin/AdminLoginPage'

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
          {/* Público: sin cuentas. Se reserva con nombre, correo y teléfono, y se gestiona con el código. */}
          <Route element={<AppLayout />}>
            <Route path="/" element={<InicioPage />} />
            <Route path="/sedes/:slug" element={<SedePage />} />
            <Route path="/reserva" element={<ConsultarPage />} />
            <Route path="/reserva/:codigo" element={<ReservaPage />} />
          </Route>

          {/* Administración: lo único con cuenta. */}
          <Route path="/admin/login" element={<AdminLoginPage />} />
          <Route path="/admin" element={<AdminLayout />}>
            <Route index element={<AdminAgendaPage />} />
            <Route path="historial" element={<AdminHistorialPage />} />
            <Route path="contabilidad" element={<AdminContabilidadPage />} />
          </Route>

          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  )
}
