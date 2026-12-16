package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID

actual fun directorioTemporalDePrueba(nombre: String): Fichero {
    val dir = Fichero(NSTemporaryDirectory().trimEnd('/') + "/" + nombre + "-" + NSUUID().UUIDString)
    check(dir.mkdirs()) { "no se pudo crear $dir" }
    return dir
}
