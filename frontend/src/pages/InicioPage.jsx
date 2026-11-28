import { Link } from 'react-router-dom'

export default function InicioPage() {
  return (
    <div className="centrado">
      <div className="tarjeta">
        <h1>MiApp</h1>
        <p>Reemplaza esta portada por la de tu proyecto.</p>
        <div className="acciones">
          <Link className="boton" to="/login">
            Ingresar
          </Link>
          <Link className="boton secundario" to="/registro">
            Crear cuenta
          </Link>
        </div>
      </div>
    </div>
  )
}
