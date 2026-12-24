package es.secureaudit.privchat.escritorio

import platform.Foundation.currentLocale
import platform.Foundation.create
import kotlinx.cinterop.useContents
import kotlinx.coroutines.IO
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.transport.PuentesIos
import es.secureaudit.p2pmsg.transport.PuentesTexto
import platform.Foundation.NSBundle
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.stringWithContentsOfFile
import es.secureaudit.p2pmsg.storage.Almacen
import es.secureaudit.p2pmsg.storage.AlmacenSqlite

/**
 * El testigo es el marcador de seguridad (bookmark) de la carpeta elegida en
 * Archivos, en base64: es lo unico que sobrevive a cerrar la app con permiso
 * para volver a escribir ahi. Se resuelve y se abre el acceso cada vez.
 */
@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun carpetaDeCopia(testigo: String): Fichero? {
    val datos = platform.Foundation.NSData.create(base64EncodedString = testigo, options = 0u) ?: return null
    val url = platform.Foundation.NSURL.URLByResolvingBookmarkData(datos, options = 0u, relativeToURL = null, bookmarkDataIsStale = null, error = null) ?: return null
    if (!url.startAccessingSecurityScopedResource()) return null
    val ruta = url.path ?: return null
    return Fichero(ruta).takeIf { it.isDirectory() }
}

actual fun abrirAlmacenCifrado(ruta: String, passphrase: CharArray): Almacen = AlmacenSqlite.abrir(ruta, passphrase)

/** En iOS solo hay un proceso de la app: el cerrojo existe por la API comun y nunca esta tomado. */
actual class CerrojoDeCarpeta {
    actual fun soltar() {}
}

actual fun tomarCerrojoDeCarpeta(fichero: Fichero): CerrojoDeCarpeta? = CerrojoDeCarpeta()

actual fun marcarFueraDeCopias(dir: Fichero): Boolean = RutasIos.protegerYExcluirDeCopias(dir)

/** El contenedor del grupo de apps: lo único que ven la app y su extensión de compartir (§5.4). */
actual fun carpetaDeDeposito(dir: Fichero): Fichero? =
    platform.Foundation.NSFileManager.defaultManager
        .containerURLForSecurityApplicationGroupIdentifier("group.es.secureaudit.privchat")?.path
        ?.let { Fichero(Fichero(it), DepositoNotas.CARPETA) }

/**
 * Fuera de la copia de iCloud y con `completeUnlessOpen`: la extensión puede
 * crear un depósito con el aparato bloqueado y nadie lo reabre hasta que se
 * desbloquee (§5.4).
 */
actual fun prepararCarpetaDeDeposito(carpeta: Fichero) = RutasIos.prepararDeposito(carpeta)

/** El perfil vive en Application Support, que iCloud no sincroniza como carpeta (solo copiaria, y esta excluido). */
actual fun nubeQueLaSincroniza(dir: Fichero): String? = null

/**
 * En iOS no se puede lanzar un proceso, asi que lyrebird —el MISMO del Tor
 * Project que usa Android— corre dentro de la app como biblioteca y esto
 * devuelve `socks:127.0.0.1:<puerto>`: arti lo trata como transporte **no
 * gestionado** (docs/diseno-puentes-apple.md).
 *
 * Se arranca perezosamente, solo cuando alguien pregunta, que es cuando hay
 * puentes configurados; sin puentes no se toca.
 */
actual fun binarioTransportesPlataforma(): String {
    val estado = Fichero(RutasIos.porDefecto(), "pt_estado")
    if (!estado.exists()) estado.mkdirs()
    return PuentesIos.arrancar(estado.getAbsolutePath())
}

/**
 * Los puentes incorporados: el MISMO fichero que reparte el PC, copiado al
 * paquete de la app (`puentes_incorporados.txt` en el bundle).
 */
@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun incorporadosPlataforma(): String =
    runCatching {
        val ruta = NSBundle.mainBundle.pathForResource("puentes_incorporados", ofType = "txt")
            ?: return@runCatching ""
        val texto = NSString.stringWithContentsOfFile(ruta, encoding = NSUTF8StringEncoding, error = null)
        PuentesTexto.incorporadosDe(texto.orEmpty())
    }.getOrElse { "" }

/** El Secure Enclave, o el llavero donde no lo hay (ver [SelladoLlavero]). */
actual fun selladoDelDispositivo(): es.secureaudit.p2pmsg.storage.Sellado? = SelladoLlavero

actual fun claveMaestraDelAparatoEnHardware(): Boolean = SelladoLlavero.enEnclave(AlmacenEscritorio.ALIAS_MATERIAL)

/** Los `NSUserDefaults` de la app: en claro a proposito (ver el `expect`). */
actual object AjustesEnClaro {
    private const val PREFIJO = "privchat."
    actual fun leer(clave: String): String? =
        platform.Foundation.NSUserDefaults.standardUserDefaults.stringForKey(PREFIJO + clave)
    actual fun escribir(clave: String, valor: String) {
        platform.Foundation.NSUserDefaults.standardUserDefaults.setObject(valor, forKey = PREFIJO + clave)
    }
}

/**
 * Los medios del iPhone (fase 2 de docs/diseno-sin-internet.md): la red
 * local, con la misma baliza y el mismo TCP que Android y el escritorio, y
 * Bluetooth LE, con el sello en un UUID de servicio porque iOS no deja datos
 * de fabricante (§6.3). En un iPhone de verdad la red local necesita el
 * derecho de multicast de Apple; sin él ese medio no arranca y queda
 * Bluetooth. Solo con la app abierta.
 */
actual fun mediosCercanos(): List<es.secureaudit.p2pmsg.transport.MedioCerca> =
    listOf(es.secureaudit.p2pmsg.transport.MedioRedLocalIos(), es.secureaudit.p2pmsg.transport.MedioBleIos())

/** PrivChat Live es solo para PC (P22). */
actual val enPrivChatLive: Boolean = false

/** En el iPhone el nodo va por Bluetooth (docs/diseno-meshtastic.md §11, fase 3). */
actual val mallaPorBluetooth: Boolean = true

actual fun buscarNodosMalla(segundos: Int, alVisto: (String, String) -> Unit, alFin: () -> Unit) =
    es.secureaudit.privchat.malla.TuboBleIos.Buscador.buscar(segundos, alVisto, alFin)

actual fun abrirTuboMalla(
    direccion: String,
    alMensaje: (ByteArray) -> Unit,
    alListo: (es.secureaudit.privchat.malla.TuboMalla) -> Unit,
    alCaida: (String) -> Unit,
): es.secureaudit.privchat.malla.TuboMalla? = es.secureaudit.privchat.malla.TuboBleIos.abrir(direccion, alMensaje, alListo, alCaida)

actual fun paisDelSistema(): String? =
    platform.Foundation.NSLocale.currentLocale.objectForKey(platform.Foundation.NSLocaleCountryCode) as? String

actual fun abrirMbtiles(ruta: String): Almacen = AlmacenSqlite.abrirPlano(ruta)

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
actual fun decodificaTesela(bytes: ByteArray): Boolean = runCatching {
    val img = platform.UIKit.UIImage.imageWithData(bytes.aNSData()) ?: return false
    val (w, h) = img.size.useContents { width to height }
    w * img.scale == 256.0 && h * img.scale == 256.0
}.getOrDefault(false)

actual val despachadorMapas: kotlinx.coroutines.CoroutineDispatcher get() = kotlinx.coroutines.Dispatchers.IO

actual fun versionDeLaApp(): String =
    (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String)?.takeIf { it.isNotBlank() } ?: "iphone"

actual fun canalDeLaApp(): CanalDeLaApp =
    // TestFlight deja el recibo con este nombre; la App Store, «receipt».
    if (NSBundle.mainBundle.appStoreReceiptURL?.lastPathComponent == "sandboxReceipt") CanalDeLaApp.TESTFLIGHT
    else CanalDeLaApp.APP_STORE

/** D9: en el iPhone el monedero está oculto, como «Donar». */
actual fun motorMonero(): es.secureaudit.p2pmsg.monero.MotorMonero? = null

actual fun motorTraduccion(): es.secureaudit.p2pmsg.traduccion.MotorTraduccion? = es.secureaudit.p2pmsg.traduccion.TraductorIos

actual fun motorVoz(): es.secureaudit.p2pmsg.traduccion.MotorVoz? = es.secureaudit.p2pmsg.traduccion.VozIos

actual fun motorHabla(): es.secureaudit.p2pmsg.traduccion.MotorHabla? = es.secureaudit.p2pmsg.traduccion.HablaIos

actual fun hilosDeVoz(): Int = platform.Foundation.NSProcessInfo.processInfo.activeProcessorCount.toInt().coerceIn(1, 4)

actual fun compilacionDeLaApp(): String? =
    (NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleVersion") as? String)?.takeIf { it.isNotBlank() }

actual fun sistemaDeLaApp(): String =
    "${platform.UIKit.UIDevice.currentDevice.systemName} ${platform.UIKit.UIDevice.currentDevice.systemVersion}"
