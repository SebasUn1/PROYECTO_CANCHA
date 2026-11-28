/** Etiqueta + input, con el mismo aspecto en todos los formularios. */
export default function Campo({ etiqueta, id, ...props }) {
  return (
    <label className="campo" htmlFor={id}>
      <span>{etiqueta}</span>
      <input id={id} {...props} />
    </label>
  )
}
