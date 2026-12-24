package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Almacen
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import java.io.RandomAccessFile
import java.nio.channels.FileLock

actual fun carpetaDeCopia(testigo: String): Fichero? = java.io.File(testigo).takeIf { it.isDirectory }

actual fun abrirAlmacenCifrado(ruta: String, passphrase: CharArray): Almacen = AlmacenJdbc.abrir(ruta, passphrase)

/** Un `FileLock` sobre `abierto.lock`: el sistema lo suelta solo si el proceso muere. */
actual class CerrojoDeCarpeta(private val fichero: RandomAccessFile, private val lock: FileLock) {
    actual fun soltar() {
        runCatching { lock.release() }
        runCatching { fichero.close() }
    }
}

actual fun tomarCerrojoDeCarpeta(fichero: Fichero): CerrojoDeCarpeta? {
    val raf = RandomAccessFile(fichero, "rw")
    val lock = try {
        raf.channel.tryLock()
    } catch (e: Exception) {
        null
    }
    if (lock == null) {
        runCatching { raf.close() }
        return null
    }
    return CerrojoDeCarpeta(raf, lock)
}

actual fun marcarFueraDeCopias(dir: Fichero): Boolean = Rutas.marcarFueraDeCopias(dir)

/**
 * Dónde deja «Compartir» del sistema lo que es para «Mis notas» (J33), o null
 * donde nadie puede dejar nada:
 *
 * - **Windows**: solo la copia de la Microsoft Store sale en «Compartir» (el
 *   destino se declara en el paquete .msix). El depósito va en el perfil.
 * - **macOS**: las copias empaquetadas que traen la extensión de compartir
 *   (`Contents/PlugIns/PrivChatCompartir.appex`). El depósito va en la
 *   carpeta del grupo, la única que la app y la extensión ven las dos.
 * - **Linux**: no hay hoja de compartir del sistema.
 *
 * Lo que otra app comparte va al perfil **de siempre**: con `--datos` no hay
 * depósito. `-Dprivchat.deposito=1` lo abre en el perfil que sea, para probar
 * sin el paquete.
 */
actual fun carpetaDeDeposito(dir: Fichero): Fichero? {
    if (System.getProperty("privchat.deposito") == "1") return java.io.File(dir, DepositoNotas.CARPETA)
    if (dir.absoluteFile != Rutas.porDefecto().absoluteFile) return null
    return when (canalDeLaApp()) {
        CanalDeLaApp.MICROSOFT_STORE -> java.io.File(dir, DepositoNotas.CARPETA)
        CanalDeLaApp.MAC_APP_STORE, CanalDeLaApp.MAC_DIRECTA -> carpetaDelGrupoMac()
        else -> null
    }
}

/** El identificador «de macOS» del grupo (equipo delante): el de `macos/entitlements*.plist` y la extensión. */
private const val GRUPO_MAC = "YOURTEAMID.es.secureaudit.privchat"

/**
 * `~/Library/Group Containers/<grupo>/deposito`, o null si este paquete no
 * trae la extensión. En el sandbox de la tienda `user.home` es el contenedor
 * de la app (`…/Library/Containers/<id>/Data`): la carpeta del grupo cuelga
 * de la casa de verdad.
 */
internal fun carpetaDelGrupoMac(
    lanzador: String? = System.getProperty("jpackage.app-path"),
    casa: String = System.getProperty("user.home").orEmpty(),
): java.io.File? {
    val contenidos = lanzador?.let { java.io.File(it).parentFile?.parentFile } ?: return null
    if (!java.io.File(contenidos, "PlugIns/PrivChatCompartir.appex").isDirectory) return null
    val real = casa.substringBefore("/Library/Containers/")
    return java.io.File(real, "Library/Group Containers/$GRUPO_MAC/${DepositoNotas.CARPETA}")
}

actual fun prepararCarpetaDeDeposito(carpeta: Fichero) {
    carpeta.mkdirs()
    Rutas.marcarFueraDeCopias(carpeta)
}

actual fun nubeQueLaSincroniza(dir: Fichero): String? = Rutas.nubeQueLaSincroniza(dir)

/** Un PC no tiene donde custodiar una clave maestra: se abre con la frase. */
actual fun selladoDelDispositivo(): es.secureaudit.p2pmsg.storage.Sellado? = null

actual fun claveMaestraDelAparatoEnHardware(): Boolean = false

/** En un PC no hay PIN: nada que guardar en claro. Se recuerda en memoria por si alguien lo usa. */
actual object AjustesEnClaro {
    private val valores = java.util.concurrent.ConcurrentHashMap<String, String>()
    actual fun leer(clave: String): String? = valores[clave]
    actual fun escribir(clave: String, valor: String) { valores[clave] = valor }
}

/**
 * La red local en los tres sistemas y, **en Linux y macOS** con la biblioteca
 * del paquete y algún adaptador, Bluetooth LE (docs/diseno-bluetooth-pc.md,
 * opción A): el mismo `MedioBleLinux` que el Buzón del bot, con el adaptador
 * elegido en Ajustes ([Preferencias.bluetoothElegido]) leído al encender «En
 * persona» (macOS no deja elegir: usa el del sistema).
 *
 * En macOS el adaptador sale si hay radio y el Bluetooth no está denegado a
 * PrivChat; si aún no se ha preguntado, también (macOS pregunta al encender «En
 * persona»). Apagado también cuenta: esto se decide una vez al arrancar, y al
 * encenderlo después basta con volver a encender «En persona»; mientras esté
 * apagado, el medio no arranca (como en el iPhone) y queda la red local.
 */
actual fun mediosCercanos(): List<es.secureaudit.p2pmsg.transport.MedioCerca> {
    val hayBluetooth = runCatching { BluetoothPc.adaptadores().isNotEmpty() }.getOrDefault(false)
    val ble = if (hayBluetooth) listOf(es.secureaudit.p2pmsg.transport.MedioBleLinux { Preferencias.bluetoothElegido }) else emptyList()
    // En PrivChat Live el cortafuegos cierra la red local (P10): ni se anuncia ni se escucha.
    if (enPrivChatLive) return ble
    return listOf(es.secureaudit.p2pmsg.transport.MedioRedLocal()) + ble
}

actual val enPrivChatLive: Boolean =
    System.getenv("PRIVCHAT_LIVE") == "1" && System.getProperty("os.name").orEmpty().lowercase().startsWith("linux")

/** En el PC el nodo va por USB serie o por TCP (docs/diseno-meshtastic.md §11). */
actual val mallaPorBluetooth: Boolean = false

/** Los puertos serie de ahora; con un nodo enchufado, el XIAO es un «dispositivo serie USB». */
actual fun buscarNodosMalla(segundos: Int, alVisto: (String, String) -> Unit, alFin: () -> Unit) {
    Thread({
        es.secureaudit.privchat.malla.TuboSerie.puertos().forEach { alVisto(it, "USB $it") }
        alFin()
    }, "malla-puertos").apply { isDaemon = true; start() }
}

actual fun abrirTuboMalla(
    direccion: String,
    alMensaje: (ByteArray) -> Unit,
    alListo: (es.secureaudit.privchat.malla.TuboMalla) -> Unit,
    alCaida: (String) -> Unit,
): es.secureaudit.privchat.malla.TuboMalla? {
    val dir = direccion.trim()
    if (es.secureaudit.privchat.malla.TuboSerie.esPuerto(dir)) {
        val t = es.secureaudit.privchat.malla.TuboSerie.abrir(dir, alMensaje) ?: return null
        t.alCerrar = { alCaida("puerto $dir cerrado") }
        // Meshtastic o MeshCore: se pregunta antes de crear el cliente (docs/diseno-meshcore.md §3).
        t.detectar()
        alListo(t)
        return t
    }
    // En PrivChat Live el nodo por TCP está en la red local, que el cortafuegos cierra.
    if (enPrivChatLive) return null
    val host = dir.substringBeforeLast(':')
    val puerto = dir.substringAfterLast(':', "").toIntOrNull() ?: 4403
    val t = es.secureaudit.privchat.malla.TuboTcp.conectar(host, puerto, alMensaje) ?: return null
    t.alCerrar = { alCaida("conexión con $dir cerrada") }
    alListo(t)
    return t
}

actual fun paisDelSistema(): String? = java.util.Locale.getDefault().country.takeIf { it.isNotBlank() }

actual fun abrirMbtiles(ruta: String): Almacen = AlmacenJdbc.abrirPlanoSoloLectura(ruta)

actual fun decodificaTesela(bytes: ByteArray): Boolean = runCatching {
    // ImageIO sin caché en disco (ver Imagenes): una tesela tampoco puede quedar en claro en el temporal.
    Imagenes.desactivarFicherosTemporales()
    val img = javax.imageio.ImageIO.read(java.io.ByteArrayInputStream(bytes)) ?: return false
    img.width == 256 && img.height == 256
}.getOrDefault(false)

actual val despachadorMapas: kotlinx.coroutines.CoroutineDispatcher get() = kotlinx.coroutines.Dispatchers.IO

actual fun versionDeLaApp(): String = System.getProperty("jpackage.app-version")?.takeIf { it.isNotBlank() } ?: "escritorio"

actual fun canalDeLaApp(): CanalDeLaApp {
    val empaquetada = System.getProperty("jpackage.app-version")?.isNotBlank() == true
    val so = System.getProperty("os.name").orEmpty().lowercase()
    val entorno = System.getenv()
    return when {
        so.startsWith("windows") -> when {
            // El .msix vive en %ProgramFiles%\WindowsApps\…, donde no instala nadie más.
            System.getProperty("java.home").orEmpty().contains("""\WindowsApps\""", ignoreCase = true) -> CanalDeLaApp.MICROSOFT_STORE
            empaquetada -> CanalDeLaApp.MSI
            else -> CanalDeLaApp.SIN_EMPAQUETAR
        }
        so.startsWith("mac") -> when {
            // Solo la copia de la Mac App Store corre en el sandbox.
            !entorno["APP_SANDBOX_CONTAINER_ID"].isNullOrBlank() -> CanalDeLaApp.MAC_APP_STORE
            empaquetada -> CanalDeLaApp.MAC_DIRECTA
            else -> CanalDeLaApp.SIN_EMPAQUETAR
        }
        !entorno["SNAP"].isNullOrBlank() -> CanalDeLaApp.SNAP
        !entorno["APPIMAGE"].isNullOrBlank() -> CanalDeLaApp.APPIMAGE
        empaquetada -> CanalDeLaApp.DEB
        else -> CanalDeLaApp.SIN_EMPAQUETAR
    }
}

actual fun compilacionDeLaApp(): String? = null

actual fun motorMonero(): es.secureaudit.p2pmsg.monero.MotorMonero? {
    // D9: en la Mac App Store, oculto (solo la copia de la tienda corre en el sandbox).
    // Y en la Microsoft Store mientras la ficha siga en la cuenta individual
    // (22-11-2026, decisión propia): su .msix ni siquiera lleva la DLL
    // (msix/construir.py). El .msi de la web lo sigue teniendo.
    if (canalDeLaApp() == CanalDeLaApp.MAC_APP_STORE || canalDeLaApp() == CanalDeLaApp.MICROSOFT_STORE) return null
    val so = System.getProperty("os.name").orEmpty().lowercase()
    val nombre = when {
        so.startsWith("windows") -> "privchat_monero.dll"
        so.startsWith("mac") -> "libprivchat_monero.dylib"
        else -> "libprivchat_monero.so"
    }
    // Como el resto de nativas: solo la de nuestro paquete, nunca por PATH.
    val f = Nativo.candidatos(nombre).firstOrNull { it.isFile } ?: return null
    es.secureaudit.p2pmsg.monero.MoneroNativo.ruta = f.canonicalFile.absolutePath
    return es.secureaudit.p2pmsg.monero.MotorMoneroJni
}

actual fun motorTraduccion(): es.secureaudit.p2pmsg.traduccion.MotorTraduccion? {
    val so = System.getProperty("os.name").orEmpty().lowercase()
    val nombre = when {
        so.startsWith("windows") -> "privchat_traductor.dll"
        so.startsWith("mac") -> "libprivchat_traductor.dylib"
        else -> "libprivchat_traductor.so"
    }
    // Como el resto de nativas: solo la de nuestro paquete, nunca por PATH.
    val f = Nativo.candidatos(nombre).firstOrNull { it.isFile } ?: return null
    es.secureaudit.p2pmsg.traduccion.TraductorNativo.ruta = f.canonicalFile.absolutePath
    return es.secureaudit.p2pmsg.traduccion.TraductorNativo
}

actual fun motorVoz(): es.secureaudit.p2pmsg.traduccion.MotorVoz? {
    val so = System.getProperty("os.name").orEmpty().lowercase()
    val nombre = when {
        so.startsWith("windows") -> "privchat_voz.dll"
        so.startsWith("mac") -> "libprivchat_voz.dylib"
        else -> "libprivchat_voz.so"
    }
    // Como el resto de nativas: solo la de nuestro paquete, nunca por PATH.
    val f = Nativo.candidatos(nombre).firstOrNull { it.isFile } ?: return null
    es.secureaudit.p2pmsg.traduccion.VozNativa.ruta = f.canonicalFile.absolutePath
    return es.secureaudit.p2pmsg.traduccion.VozNativa
}

actual fun motorHabla(): es.secureaudit.p2pmsg.traduccion.MotorHabla? {
    val so = System.getProperty("os.name").orEmpty().lowercase()
    val nombre = when {
        so.startsWith("windows") -> "privchat_habla.dll"
        so.startsWith("mac") -> "libprivchat_habla.dylib"
        else -> "libprivchat_habla.so"
    }
    // Como el resto de nativas: solo la de nuestro paquete, nunca por PATH.
    val f = Nativo.candidatos(nombre).firstOrNull { it.isFile } ?: return null
    es.secureaudit.p2pmsg.traduccion.HablaNativa.ruta = f.canonicalFile.absolutePath
    return es.secureaudit.p2pmsg.traduccion.HablaNativa
}

actual fun hilosDeVoz(): Int = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)

actual fun sistemaDeLaApp(): String =
    "${System.getProperty("os.name").orEmpty()} ${System.getProperty("os.version").orEmpty()}".trim()
