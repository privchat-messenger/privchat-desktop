package es.secureaudit.privchat.escritorio.app

/**
 * Solo la hora, «HH:mm», sea del día que sea: la «Última sincronización» de
 * Mi Buzón como en Android (`MiBuzonPantalla.kt`, `formatearHoraCorta`; O70 de
 * docs/diseno-apariencia.md). [es.secureaudit.p2pmsg.comun.formatearHoraDeMensaje]
 * añade el día si no es de hoy.
 */
expect fun horaCorta(segundos: Double): String
