@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDataRef
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFErrorCopyDescription
import platform.CoreFoundation.CFErrorRef
import platform.CoreFoundation.CFErrorRefVar
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFAllocatorDefault
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSNumber
import platform.Security.SecAccessControlCreateWithFlags
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateDecryptedData
import platform.Security.SecKeyCreateEncryptedData
import platform.Security.SecKeyCreateRandomKey
import platform.Security.SecKeyRef
import platform.Security.errSecNotAvailable
import platform.Security.errSecSuccess
import platform.Security.kSecAccessControlPrivateKeyUsage
import platform.Security.kSecAttrAccessControl
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrApplicationTag
import platform.Security.kSecAttrIsPermanent
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecAttrService
import platform.Security.kSecAttrTokenID
import platform.Security.kSecAttrTokenIDSecureEnclave
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecClassKey
import platform.Security.kSecKeyAlgorithmECIESEncryptionCofactorVariableIVX963SHA256AESGCM
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecPrivateKeyAttrs
import platform.Security.kSecReturnData
import platform.Security.kSecReturnRef
import platform.Security.kSecValueData

private const val TAG = "SelladoLlavero"

/**
 * El [Sellado] del iPhone: **lo que el Keystore es en Android**, hecho con lo
 * que iOS tiene (docs/diseno-apple.md, B2).
 *
 * La clave maestra de cada alias es una clave P-256 **creada dentro del
 * Secure Enclave** y que nunca sale de el: este proceso solo puede pedirle
 * que descifre. Sellar es cifrar con su parte publica (ECIES, X9.63 + AES-GCM,
 * el esquema que ofrece el propio sistema); abrir, pedir al Enclave que
 * descifre. Con `WhenUnlockedThisDeviceOnly` la clave solo es utilizable con
 * el telefono desbloqueado y **no viaja en ninguna copia** (ni iCloud ni
 * iTunes): quien copie la carpeta de la app, o restaure la copia en otro
 * aparato, tiene ruido. Es exactamente lo que se dice del Keystore.
 *
 * Donde no hay Secure Enclave (el simulador; ningun iPhone que pueda correr
 * iOS 15 carece de el) se hace lo segundo mejor y se deja escrito en el blob:
 * una clave AEAD aleatoria guardada en el llavero del sistema con la misma
 * proteccion `WhenUnlockedThisDeviceOnly`. Sigue sin ir en ninguna copia,
 * pero la clave si pasa por la memoria del proceso. [enEnclave] lo dice para
 * que la pantalla no prometa lo que no hay.
 *
 * Formato del blob: `"PCLL"(4) | tipo(1) | carga`, con tipo 1 = Enclave
 * (ECIES) y 2 = llavero (AEAD de la casa con el alias en el AAD).
 */
object SelladoLlavero : Sellado {
    private const val SERVICIO = "es.secureaudit.privchat.sellado"
    private const val ETIQUETA = "es.secureaudit.privchat.enclave."
    private val MAGIA = "PCLL".encodeToByteArray()
    private const val TIPO_ENCLAVE: Byte = 1
    private const val TIPO_LLAVERO: Byte = 2

    /**
     * true si este proceso tiene llavero. Un ejecutable de pruebas lanzado a
     * pelo en el simulador (`simctl spawn`, sin app anfitriona) no lo tiene y
     * el sistema contesta `errSecNotAvailable` (-25291); la app instalada si.
     */
    fun llaveroDisponible(): Boolean = memScoped {
        val salida = alloc<CFTypeRefVar>()
        val estado = conDiccionario(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to retenido(SERVICIO),
            kSecAttrAccount to retenido("sonda-de-disponibilidad"),
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne,
        ) { SecItemCopyMatching(it, salida.ptr) }
        estado != errSecNotAvailable
    }

    /** true si la clave maestra de [alias] vive en el Secure Enclave; false si esta en el llavero (o no existe). */
    fun enEnclave(alias: String): Boolean {
        val clave = claveEnclave(alias) ?: return false
        CFRelease(clave)
        return true
    }

    override fun sellar(alias: String, claro: ByteArray): ByteArray {
        val enclave = claveEnclave(alias) ?: crearClaveEnclave(alias)
        if (enclave != null) {
            try {
                val publica = SecKeyCopyPublicKey(enclave)
                    ?: throw VaultUnavailableException("El Enclave no da la parte publica de '$alias'")
                try {
                    return MAGIA + TIPO_ENCLAVE + conDatos(claro) { datos ->
                        memScoped {
                            val error = alloc<CFErrorRefVar>()
                            val cifrado = SecKeyCreateEncryptedData(publica, ALGORITMO, datos, error.ptr)
                                ?: throw VaultUnavailableException("El Enclave no cifra '$alias': ${descripcion(error.value)}")
                            (CFBridgingRelease(cifrado) as NSData).aByteArray()
                        }
                    }
                } finally {
                    CFRelease(publica)
                }
            } finally {
                CFRelease(enclave)
            }
        }
        val clave = claveLlavero(alias) ?: crearClaveLlavero(alias)
        try {
            return MAGIA + TIPO_LLAVERO + CryptoPrimitives.aeadEncrypt(clave, aad(alias), claro)
        } finally {
            clave.fill(0)
        }
    }

    override fun abrir(alias: String, sellado: ByteArray): ByteArray {
        if (sellado.size < MAGIA.size + 2 || !sellado.copyOfRange(0, MAGIA.size).contentEquals(MAGIA)) {
            throw VaultUnavailableException("El blob '$alias' no es un sellado del llavero")
        }
        val carga = sellado.copyOfRange(MAGIA.size + 1, sellado.size)
        return when (sellado[MAGIA.size]) {
            TIPO_ENCLAVE -> {
                val enclave = claveEnclave(alias)
                    ?: throw VaultUnavailableException("No existe la clave maestra '$alias' en el Enclave")
                try {
                    conDatos(carga) { datos ->
                        memScoped {
                            val error = alloc<CFErrorRefVar>()
                            val claro = SecKeyCreateDecryptedData(enclave, ALGORITMO, datos, error.ptr)
                                ?: throw VaultUnavailableException("El blob '$alias' no se abre con la clave del Enclave: ${descripcion(error.value)}")
                            (CFBridgingRelease(claro) as NSData).aByteArray()
                        }
                    }
                } finally {
                    CFRelease(enclave)
                }
            }

            TIPO_LLAVERO -> {
                val clave = claveLlavero(alias)
                    ?: throw VaultUnavailableException("No existe la clave maestra '$alias' en el llavero")
                try {
                    CryptoPrimitives.aeadDecrypt(clave, aad(alias), carga)
                } catch (e: Exception) {
                    throw VaultUnavailableException("El blob '$alias' no se abre con la clave del llavero", e)
                } finally {
                    clave.fill(0)
                }
            }

            else -> throw VaultUnavailableException("Tipo de sellado desconocido para '$alias'")
        }
    }

    override fun existe(alias: String): Boolean {
        if (enEnclave(alias)) return true
        val clave = claveLlavero(alias) ?: return false
        clave.fill(0)
        return true
    }

    /** Borra la clave maestra: todo lo sellado con ella queda ilegible para siempre, como en Android. */
    override fun destruir(alias: String) {
        conDiccionario(
            kSecClass to kSecClassKey,
            kSecAttrApplicationTag to retenido(etiqueta(alias)),
        ) { SecItemDelete(it) }
        conDiccionario(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to retenido(SERVICIO),
            kSecAttrAccount to retenido(alias),
        ) { SecItemDelete(it) }
    }

    // ---------------- Secure Enclave ----------------

    private val ALGORITMO get() = kSecKeyAlgorithmECIESEncryptionCofactorVariableIVX963SHA256AESGCM

    private fun etiqueta(alias: String): NSData = (ETIQUETA + alias).encodeToByteArray().aNSData()

    private fun claveEnclave(alias: String): SecKeyRef? = memScoped {
        val salida = alloc<CFTypeRefVar>()
        val estado = conDiccionario(
            kSecClass to kSecClassKey,
            kSecAttrApplicationTag to retenido(etiqueta(alias)),
            kSecAttrKeyType to kSecAttrKeyTypeECSECPrimeRandom,
            kSecReturnRef to kCFBooleanTrue,
        ) { SecItemCopyMatching(it, salida.ptr) }
        if (estado != errSecSuccess) return null
        salida.value as SecKeyRef?
    }

    private fun crearClaveEnclave(alias: String): SecKeyRef? = memScoped {
        val error = alloc<CFErrorRefVar>()
        val control = SecAccessControlCreateWithFlags(
            kCFAllocatorDefault,
            kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            kSecAccessControlPrivateKeyUsage,
            error.ptr,
        )
        if (control == null) {
            Registro.w(TAG, "Sin control de acceso para el Enclave: ${descripcion(error.value)}")
            return null
        }
        val entradasPrivados = arrayOf<Pair<COpaquePointer?, Any?>>(
            kSecAttrIsPermanent to kCFBooleanTrue,
            kSecAttrApplicationTag to retenido(etiqueta(alias)),
            kSecAttrAccessControl to control,
        )
        val privados = diccionario(entradasPrivados)
        val entradas = arrayOf<Pair<COpaquePointer?, Any?>>(
            kSecAttrKeyType to kSecAttrKeyTypeECSECPrimeRandom,
            kSecAttrKeySizeInBits to retenido(NSNumber(int = 256)),
            kSecAttrTokenID to kSecAttrTokenIDSecureEnclave,
            kSecPrivateKeyAttrs to privados,
        )
        val atributos = diccionario(entradas)
        val clave = SecKeyCreateRandomKey(atributos, error.ptr)
        CFRelease(atributos)
        soltar(entradas)
        CFRelease(privados)
        soltar(entradasPrivados)
        CFRelease(control)
        if (clave == null) {
            // El simulador, o un aparato sin Enclave: se dice y se pasa al llavero.
            Registro.w(TAG, "No hay Secure Enclave para '$alias' (${descripcion(error.value)}); la clave maestra va al llavero")
        }
        clave
    }

    // ---------------- Llavero (sin Enclave) ----------------

    private fun claveLlavero(alias: String): ByteArray? = memScoped {
        val salida = alloc<CFTypeRefVar>()
        val estado = conDiccionario(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to retenido(SERVICIO),
            kSecAttrAccount to retenido(alias),
            kSecReturnData to kCFBooleanTrue,
            kSecMatchLimit to kSecMatchLimitOne,
        ) { SecItemCopyMatching(it, salida.ptr) }
        if (estado != errSecSuccess) return null
        (CFBridgingRelease(salida.value) as? NSData)?.aByteArray()
    }

    private fun crearClaveLlavero(alias: String): ByteArray {
        val clave = CryptoPrimitives.randomBytes(32)
        val estado = conDiccionario(
            kSecClass to kSecClassGenericPassword,
            kSecAttrService to retenido(SERVICIO),
            kSecAttrAccount to retenido(alias),
            kSecAttrAccessible to kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            kSecValueData to retenido(clave.aNSData()),
        ) { SecItemAdd(it, null) }
        if (estado != errSecSuccess) {
            clave.fill(0)
            throw VaultUnavailableException("El llavero no guarda la clave maestra '$alias' (estado $estado)")
        }
        return clave
    }

    private fun aad(alias: String): ByteArray = "privchat-llavero-v1|$alias".encodeToByteArray()

    // ---------------- CoreFoundation, con cuidado de soltar lo que se retiene ----------------

    /** Un objeto de Foundation retenido por nosotros (+1) para meterlo en un diccionario; se suelta con [soltar]. */
    private class Prestado(val puntero: COpaquePointer)

    private fun retenido(objeto: Any): Prestado = Prestado(CFBridgingRetain(objeto)!!)

    /**
     * Un CFDictionary con estas entradas. Los valores son punteros CF del
     * sistema (`kSec*`, `kCFBooleanTrue`, un SecAccessControl o un
     * diccionario nuestro) o un [Prestado]. El diccionario retiene todo lo
     * que se le anade, asi que lo prestado se puede soltar en cuanto se ha
     * terminado con el diccionario.
     */
    private fun diccionario(entradas: Array<Pair<COpaquePointer?, Any?>>): CFDictionaryRef {
        val d = CFDictionaryCreateMutable(
            kCFAllocatorDefault,
            entradas.size.toLong(),
            kCFTypeDictionaryKeyCallBacks.ptr,
            kCFTypeDictionaryValueCallBacks.ptr,
        )!!
        for ((clave, valor) in entradas) {
            CFDictionaryAddValue(d, clave, if (valor is Prestado) valor.puntero else valor as COpaquePointer?)
        }
        return d
    }

    private fun soltar(entradas: Array<Pair<COpaquePointer?, Any?>>) {
        for ((_, valor) in entradas) if (valor is Prestado) CFRelease(valor.puntero)
    }

    private inline fun <T> conDiccionario(vararg entradas: Pair<COpaquePointer?, Any?>, bloque: (CFDictionaryRef) -> T): T {
        val lista = arrayOf(*entradas)
        val d = diccionario(lista)
        try {
            return bloque(d)
        } finally {
            CFRelease(d)
            soltar(lista)
        }
    }

    private inline fun <T> conDatos(bytes: ByteArray, bloque: (CFDataRef) -> T): T {
        val cf = CFBridgingRetain(bytes.aNSData()) as CFDataRef
        try {
            return bloque(cf)
        } finally {
            CFRelease(cf)
        }
    }

    private fun descripcion(error: CFErrorRef?): String {
        if (error == null) return "sin detalle"
        val texto = CFErrorCopyDescription(error)
        val salida = (CFBridgingRelease(texto) as? String) ?: "sin detalle"
        CFRelease(error)
        return salida
    }
}
