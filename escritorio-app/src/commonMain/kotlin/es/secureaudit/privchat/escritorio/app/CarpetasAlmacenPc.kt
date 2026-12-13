package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.monero.AlmacenMonedero
import es.secureaudit.privchat.chat.CarpetasAlmacen
import es.secureaudit.privchat.escritorio.ServiciosEscritorio

/**
 * Las carpetas de Ajustes → Almacenamiento en el PC y el iPhone (19-11-2026),
 * que guardan igual: todo en la carpeta del perfil. Mensajes son los
 * ficheros sueltos de la raíz (la base, su diario y las claves). En el iPhone
 * `salientes` son las copias de lo que se está enviando: cuentan como
 * archivos y no se vacían nunca. Los temporales, los del sistema que son solo
 * de la app ([temporalesDelSistema]: en el iPhone su `tmp`; en un PC, nada,
 * porque la carpeta temporal es de todos).
 */
internal fun carpetasAlmacen(servicios: ServiciosEscritorio): CarpetasAlmacen {
    val d = servicios.carpeta
    return CarpetasAlmacen(
        mensajes = d.hijos().orEmpty().filter { it.isFile() },
        archivos = Fichero(d, "attachments"),
        archivosExtra = listOf(Fichero(d, "salientes")),
        canales = listOf(Fichero(d, "canales")),
        directos = listOf(Fichero(d, "directos")),
        mapas = listOf(Fichero(d, "mapas")),
        monedero = listOf(Fichero(d, AlmacenMonedero.CARPETA)),
        redTor = listOf(Fichero(d, "tor_state"), Fichero(d, "tor_cache")),
        temporales = temporalesDelSistema(),
        nuncaVaciar = setOf("tor_cache", "escaner", "salientes"),
    )
}
