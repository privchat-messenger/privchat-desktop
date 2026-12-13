@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.escritorio.aNSData
import kotlin.random.Random
import platform.Foundation.NSDataWritingFileProtectionComplete
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.timeIntervalSince1970
import platform.Foundation.writeToFile
import platform.UIKit.popoverPresentationController
import platform.UIKit.UIActivityTypeSaveToCameraRoll
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

private const val TAG = "AbrirFuera"

/*
 * «Abrir fuera» y «Compartir» en el iPhone (ver AbrirFuera.kt). iOS no tiene
 * un «abrir con» directo: la hoja del sistema (`UIActivityViewController`)
 * enseña las apps que aceptan el fichero, «Guardar en Archivos», AirDrop…, y
 * sirve para las dos cosas.
 *
 * El fichero va a `NSTemporaryDirectory()/privchat-fuera/f<hora>-<azar>/`,
 * escrito con `NSFileProtectionComplete` (cifrado con la clave del teléfono
 * desbloqueado), y la subcarpeta se borra al cerrarse la hoja: lo que la otra
 * app quiera conservar ya se lo ha copiado. Lo que quede de una hoja que no
 * se cerró (la app murió) lo barre [limpiarTemporalesFuera].
 *
 * Se quita «Guardar imagen» (`UIActivityTypeSaveToCameraRoll`): el Info.plist
 * no lleva `NSPhotoLibraryAddUsageDescription` y, sin él, iOS cierra la app
 * al pulsarlo.
 */

private fun ahoraMs(): Long = (NSDate().timeIntervalSince1970 * 1000).toLong()

private fun carpetaFuera(): String = NSTemporaryDirectory().trimEnd('/') + "/privchat-fuera"

private fun proteccion(): Map<Any?, Any?> = mapOf(NSFileProtectionKey to NSFileProtectionComplete)

private fun borrar(ruta: String) {
    NSFileManager.defaultManager.removeItemAtPath(ruta, error = null)
}

/** Borra las subcarpetas de más de [vidaMs] (todas si es negativo). */
private fun purgar(vidaMs: Long) {
    val raiz = carpetaFuera()
    val ahora = ahoraMs()
    NSFileManager.defaultManager.contentsOfDirectoryAtPath(raiz, error = null)?.forEach { n ->
        val nombre = n as? String ?: return@forEach
        val hora = nombre.removePrefix("f").substringBefore('-').toLongOrNull() ?: return@forEach
        if (ahora - hora > vidaMs) borrar("$raiz/$nombre")
    }
}

/** Escribe [bytes] protegido en una subcarpeta nueva; devuelve (subcarpeta, fichero) o null. */
private fun escribirTemporal(bytes: ByteArray, nombre: String): Pair<String, String>? = runCatching {
    // Lo que tenga más de diez minutos es de una hoja que ya no está.
    purgar(10L * 60 * 1000)
    val gestor = NSFileManager.defaultManager
    val sub = carpetaFuera() + "/f${ahoraMs()}-${Random.nextLong().toULong().toString(16)}"
    if (!gestor.createDirectoryAtPath(sub, withIntermediateDirectories = true, attributes = proteccion(), error = null)) {
        return@runCatching null
    }
    val ruta = "$sub/${nombreFueraSeguro(nombre)}"
    if (!bytes.aNSData().writeToFile(ruta, options = NSDataWritingFileProtectionComplete, error = null)) {
        borrar(sub)
        return@runCatching null
    }
    sub to ruta
}.onFailure { Registro.w(TAG, "No se pudo escribir el temporal", it) }.getOrNull()

/** La hoja del sistema con el fichero; la subcarpeta se borra al cerrarla (o si no se pudo presentar). */
private fun hojaConFichero(bytes: ByteArray, nombre: String): Boolean {
    val (sub, ruta) = escribirTemporal(bytes, nombre) ?: return false
    enHiloPrincipal {
        val delante = controladorDelante()
        if (delante == null) {
            borrar(sub)
            return@enHiloPrincipal
        }
        val hoja = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(ruta)), applicationActivities = null)
        hoja.excludedActivityTypes = listOfNotNull(UIActivityTypeSaveToCameraRoll)
        hoja.completionWithItemsHandler = { _, _, _, _ -> borrar(sub) }
        // En un iPad la hoja es un popover y sin origen se cae la app.
        hoja.popoverPresentationController?.sourceView = delante.view
        delante.presentViewController(hoja, animated = true, completion = null)
    }
    return true
}

actual fun abrirFuera(bytes: ByteArray, nombre: String): Boolean = hojaConFichero(bytes, nombre)

actual fun compartirFichero(bytes: ByteArray, nombre: String): Boolean = hojaConFichero(bytes, nombre)

/** Apple Maps con la chincheta en el lugar y su etiqueta (`q` junto a `ll` es el rótulo, no una búsqueda suelta). */
actual fun abrirLugarFuera(lat: Double, lon: Double, nombre: String?): Boolean {
    val la = coordenadaFuera(lat, 90.0)
    val lo = coordenadaFuera(lon, 180.0)
    val etiqueta = nombre?.trim()?.takeIf { it.isNotEmpty() } ?: "$la,$lo"
    val url = NSURL.URLWithString("maps://?ll=$la,$lo&q=${codificarParaUrl(etiqueta)}") ?: return false
    enHiloPrincipal {
        UIApplication.sharedApplication.openURL(url, options = emptyMap<Any?, Any>()) { abierto ->
            if (!abierto) Registro.w(TAG, "Mapas no abrió el lugar")
        }
    }
    return true
}

/** Al arrancar no hay ninguna hoja abierta: todo lo que haya es de antes. */
actual fun limpiarTemporalesFuera() {
    runCatching { purgar(-1L) }.onFailure { Registro.w(TAG, "Limpieza de temporales", it) }
}
