@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import platform.Foundation.NSUserDomainMask

private const val TAG = "Rutas"

/**
 * Donde vive el perfil en un iPhone y como se protege (docs/diseno-apple.md,
 * B2): `Application Support/PrivChat`, **excluido de la copia de iCloud** y
 * con `NSFileProtectionComplete`, o sea cifrado por el sistema con la clave
 * que solo existe con el telefono desbloqueado. Se aplica a la carpeta y lo
 * heredan los ficheros que se creen dentro.
 */
object RutasIos {
    fun porDefecto(): Fichero {
        val soporte = NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true)
            .firstOrNull() as? String
            ?: (NSFileManager.defaultManager.currentDirectoryPath + "/Library/Application Support")
        return Fichero(soporte.trimEnd('/') + "/PrivChat")
    }

    /** La carpeta del depósito sellado: excluida de la copia y con `completeUnlessOpen` ([prepararCarpetaDeDeposito]). */
    fun prepararDeposito(dir: Fichero) {
        if (!dir.exists()) dir.mkdirs()
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            val url = NSURL.fileURLWithPath(dir.getPath(), isDirectory = true)
            if (!url.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = error.ptr)) {
                Registro.w(TAG, "No se pudo excluir el depósito de la copia de iCloud: ${error.value?.localizedDescription}")
            }
            val atributos = mapOf<Any?, Any?>(NSFileProtectionKey to platform.Foundation.NSFileProtectionCompleteUnlessOpen)
            if (!NSFileManager.defaultManager.setAttributes(atributos, ofItemAtPath = dir.getPath(), error = error.ptr)) {
                Registro.w(TAG, "No se pudo proteger el depósito: ${error.value?.localizedDescription}")
            }
        }
    }

    fun protegerYExcluirDeCopias(dir: Fichero): Boolean {
        if (!dir.exists()) dir.mkdirs()
        var bien = true
        memScoped {
            val error = alloc<ObjCObjectVar<NSError?>>()
            val url = NSURL.fileURLWithPath(dir.getPath(), isDirectory = true)
            if (!url.setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = error.ptr)) {
                Registro.w(TAG, "No se pudo excluir el perfil de la copia de iCloud: ${error.value?.localizedDescription}")
                bien = false
            }
            val atributos = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
            if (!NSFileManager.defaultManager.setAttributes(atributos, ofItemAtPath = dir.getPath(), error = error.ptr)) {
                Registro.w(TAG, "No se pudo proteger el perfil: ${error.value?.localizedDescription}")
                bien = false
            }
        }
        return bien
    }
}
