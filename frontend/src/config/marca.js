/**
 * Datos del negocio en un solo lugar. Cambia el nombre y el WhatsApp aquí y se
 * actualizan la cabecera, el pie y los enlaces de contacto.
 */
export const MARCA = {
  nombre: 'Cancha Viva',
  // Solo dígitos con código de país, para armar el enlace https://wa.me/<número>.
  whatsapp: '51900000001',
  whatsappVisible: '900 000 001',
}

export function enlaceWhatsapp(mensaje = '') {
  const texto = mensaje ? `?text=${encodeURIComponent(mensaje)}` : ''
  return `https://wa.me/${MARCA.whatsapp}${texto}`
}
