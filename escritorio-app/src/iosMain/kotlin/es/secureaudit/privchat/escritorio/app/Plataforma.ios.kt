@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import platform.Foundation.base64EncodedStringWithOptions
import platform.UIKit.drawAtPoint
import platform.UIKit.sizeWithAttributes
import platform.Foundation.create
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.transport.PuentesTexto
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.aByteArray
import es.secureaudit.privchat.escritorio.aNSData
import kotlinx.cinterop.useContents
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGAffineTransformMakeScale
import platform.CoreImage.CIContext
import platform.CoreImage.CIFilter
import platform.CoreImage.createCGImage
import platform.CoreImage.filterWithName
import platform.Foundation.NSCalendar
import platform.Foundation.NSCalendarUnitDay
import platform.Foundation.NSCalendarUnitMonth
import platform.Foundation.NSCalendarUnitYear
import platform.Foundation.NSDate
import platform.Foundation.NSDateComponents
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionComplete
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSLocale
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.preferredLanguages
import platform.Foundation.dateWithTimeIntervalSince1970
import platform.Foundation.setValue
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerDelegateProtocol
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UIImage
import platform.UIKit.UIImagePNGRepresentation
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.darwin.NSObject
import platform.AVFAudio.AVAudioSession
import platform.AVFAudio.inputAvailable

/*
 * La costura de plataforma de la ventana en iOS (docs/diseno-apple.md, B2).
 * La camara y el lector de QR estan en `CamaraIos.kt`. Lo que todavia no
 * esta (notificaciones locales) lo dice la pantalla en vez de fingirlo;
 * llega en B3.
 */

private const val TAG = "PlataformaIos"

actual val enTelefono: Boolean = true

actual val demoDisponible: Boolean = true

/** El iPhone solo se reparte por la App Store: sin «Donar» (pauta 3.1.1). */
actual val donarDisponible: Boolean = false

actual fun idiomaDelSistema(): String = idiomaDeLaInterfaz()

/**
 * El idioma en que se pinta la interfaz (2.24.1): el primero de los idiomas
 * preferidos del usuario, que es el que mira Compose para elegir los textos,
 * si es uno de los cuatro que tiene la app; si no, inglés, como Compose.
 * `NSLocale.currentLocale` no sirve para esto: se resuelve contra las
 * localizaciones que declara el paquete y la región, y con un iPhone en chino
 * y región España daba español (las fechas salian «2 oct» con la interfaz en
 * chino, visto en el simulador el 29-10).
 */
internal fun idiomaDeLaInterfaz(): String {
    val preferido = NSLocale.preferredLanguages.firstOrNull() as? String ?: return "en"
    val idioma = preferido.substringBefore('-').substringBefore('_').lowercase()
    return if (idioma in IDIOMAS_DE_LA_APP) idioma else "en"
}

private val IDIOMAS_DE_LA_APP = setOf("en", "es", "ru", "zh")

/** El locale de las fechas: el idioma de la interfaz con la región del usuario («zh-Hans-ES» → chino, formato de España). */
private fun localeDeLasFechas(): NSLocale {
    val preferido = NSLocale.preferredLanguages.firstOrNull() as? String
    val idioma = idiomaDeLaInterfaz()
    val id = if (preferido != null && preferido.lowercase().startsWith(idioma)) preferido else idioma
    return NSLocale(localeIdentifier = id)
}

/** El controlador que esta delante ahora mismo: donde hay que presentar una hoja del sistema. */
internal fun enHiloPrincipal(bloque: () -> Unit) {
    if (platform.Foundation.NSThread.isMainThread) bloque()
    else platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) { bloque() }
}

internal fun controladorDelante(): UIViewController? {
    val app = UIApplication.sharedApplication
    val ventana = app.keyWindow ?: app.windows.firstOrNull() as? UIWindow
    var vc = ventana?.rootViewController ?: return null
    while (true) vc = vc.presentedViewController ?: return vc
}

/** Un fichero temporal del sistema queda ademas cifrado con la clave del telefono desbloqueado, como el perfil. */
private fun proteger(ruta: String) {
    val atributos = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionComplete)
    if (!NSFileManager.defaultManager.setAttributes(atributos, ofItemAtPath = ruta, error = null)) {
        Registro.w(TAG, "No se pudo proteger el temporal $ruta")
    }
}

/**
 * El delegado del selector de documentos. `UIDocumentPickerViewController`
 * lo guarda **debil**, asi que hay que sostenerlo desde aqui hasta que
 * conteste; si no, se recoge antes y el selector no dice nada al cerrarse.
 */
private class DelegadoSelector(private val alTerminar: (List<NSURL>) -> Unit) : NSObject(), UIDocumentPickerDelegateProtocol {
    override fun documentPicker(controller: UIDocumentPickerViewController, didPickDocumentsAtURLs: List<*>) {
        alTerminar(didPickDocumentsAtURLs.filterIsInstance<NSURL>())
    }

    override fun documentPickerWasCancelled(controller: UIDocumentPickerViewController) {
        alTerminar(emptyList())
    }
}

/**
 * El selector de documentos de iOS. Al abrir se pide **una copia** (`asCopy`):
 * el sistema la deja en el temporal de la app, se lee de ahi y [terminar] la
 * borra. Al guardar se escribe primero en un temporal propio (protegido) y
 * [terminar] lo ofrece con el selector de exportar, que lo copia adonde el
 * usuario diga (Archivos, iCloud, otra app) y despues se borra el temporal.
 * Asi nada en claro se queda por el camino mas de lo que dura el gesto.
 */
actual object Ficheros {
    private var delegadoVivo: DelegadoSelector? = null

    /** Los que dio [guardar] y aun no han pasado por [terminar]. */
    private val pendientesDeEntrega = mutableSetOf<String>()

    private fun carpetaDeSalida(): Fichero {
        val dir = Fichero(NSTemporaryDirectory().trimEnd('/') + "/privchat-salida")
        if (!dir.exists()) {
            dir.mkdirs()
            proteger(dir.getPath())
        }
        return dir
    }

    private val carpetaDeEntrada get() = NSTemporaryDirectory().trimEnd('/') + "/privchat-entrada"

    /**
     * iOS borra la copia del selector **a los 60 segundos** de elegirla (medido
     * el 17-12-2026, implementacion.md §4.192): quien tardaba más de un minuto
     * en teclear las 13 palabras y el PIN se quedaba sin restaurar. Se pasa a
     * una carpeta nuestra, donde vive hasta [terminar].
     */
    private fun quedarsela(copia: Fichero): Fichero {
        val sub = Fichero("$carpetaDeEntrada/${platform.Foundation.NSUUID().UUIDString}")
        sub.mkdirs()
        proteger(sub.getPath())
        val propia = Fichero(sub, copia.getName())
        return if (copia.renameTo(propia)) propia else copia
    }

    /** Lo que quedara de un proceso anterior: al arrancar nadie lo está leyendo. */
    fun limpiarEntrada() {
        Fichero(carpetaDeEntrada).borrarRecursivo()
    }

    private fun nombreSeguro(sugerido: String): String {
        val limpio = sugerido.substringAfterLast('/').substringAfterLast('\\').trim()
        return if (limpio.isEmpty() || limpio == "." || limpio == "..") "adjunto" else limpio
    }

    private fun presentar(selector: UIDocumentPickerViewController, alTerminar: (List<NSURL>) -> Unit): Boolean {
        val delante = controladorDelante() ?: return false
        val delegado = DelegadoSelector { urls ->
            delegadoVivo = null
            alTerminar(urls)
        }
        delegadoVivo = delegado
        selector.delegate = delegado
        delante.presentViewController(selector, animated = true, completion = null)
        return true
    }

    // UIKit solo desde el hilo principal: basta **crear** el selector en otro
    // hilo para que iOS cierre la app («Call must be made on main thread», visto
    // el 09-11-2026 en «Importar paquete», que llama desde Dispatchers.IO).
    actual fun abrir(titulo: String, alElegir: (Fichero?) -> Unit) = enHiloPrincipal {
        val selector = UIDocumentPickerViewController(forOpeningContentTypes = listOf(UTTypeItem), asCopy = true)
        val presentado = presentar(selector) { urls ->
            val ruta = urls.firstOrNull()?.path
            val copia = ruta?.let { Fichero(it) }?.takeIf { it.isFile() }?.let(::quedarsela)
            if (copia != null) proteger(copia.getPath())
            alElegir(copia)
        }
        if (!presentado) alElegir(null)
    }

    actual fun guardar(titulo: String, sugerido: String, alElegir: (Fichero?) -> Unit) {
        val destino = Fichero(carpetaDeSalida().getPath() + "/" + nombreSeguro(sugerido))
        if (destino.exists()) destino.delete()
        pendientesDeEntrega += destino.getPath()
        alElegir(destino)
    }

    /**
     * Una carpeta de Archivos. Lo que se guarda es su **marcador de seguridad**
     * en base64: es lo unico que deja volver a escribir ahi en otro arranque.
     */
    actual fun elegirCarpeta(titulo: String, alElegir: (testigo: String?, nombre: String?) -> Unit) = enHiloPrincipal {
        val selector = UIDocumentPickerViewController(forOpeningContentTypes = listOf(platform.UniformTypeIdentifiers.UTTypeFolder), asCopy = false)
        val presentado = presentar(selector) { urls ->
            val url = urls.firstOrNull()
            if (url == null) { alElegir(null, null); return@presentar }
            val acceso = url.startAccessingSecurityScopedResource()
            val marcador = url.bookmarkDataWithOptions(0u, includingResourceValuesForKeys = null, relativeToURL = null, error = null)
            if (acceso) url.stopAccessingSecurityScopedResource()
            val testigo = marcador?.base64EncodedStringWithOptions(0u)
            alElegir(testigo, url.lastPathComponent)
        }
        if (!presentado) alElegir(null, null)
    }

    actual fun terminar(fichero: Fichero) {
        if (!pendientesDeEntrega.remove(fichero.getPath())) {
            // Venia de `abrir`: la copia del selector ya no hace falta.
            fichero.delete()
            fichero.getParentFile()?.takeIf { it.getPath().startsWith("$carpetaDeEntrada/") }?.delete()
            return
        }
        if (!fichero.exists()) return
        proteger(fichero.getPath())
        val url = NSURL.fileURLWithPath(fichero.getPath())
        enHiloPrincipal {
            val selector = UIDocumentPickerViewController(forExportingURLs = listOf(url), asCopy = true)
            val presentado = presentar(selector) { fichero.delete() }
            if (!presentado) fichero.delete()
        }
    }
}

/**
 * Los avisos del iPhone: con la app delante, el sonido corto de dentro (el
 * mismo `.wav` que Android, por `AVAudioPlayer`, que respeta el interruptor
 * de silencio); con la app en el fondo, una notificacion local
 * (`UNUserNotificationCenter`) con lo que las preferencias permitan decir.
 * En el fondo iOS suspende la app a los pocos segundos, asi que esto cubre
 * justo ese margen: no hay servicio que reciba con la app cerrada.
 */
actual object Avisos {
    private var reproductor: platform.AVFAudio.AVAudioPlayer? = null

    actual fun conectar(servicios: ServiciosEscritorio, textos: TextosAviso, sonido: ByteArray?) {
        val centro = platform.UserNotifications.UNUserNotificationCenter.currentNotificationCenter()
        centro.requestAuthorizationWithOptions(
            platform.UserNotifications.UNAuthorizationOptionAlert or platform.UserNotifications.UNAuthorizationOptionSound,
        ) { _, error -> if (error != null) Registro.w(TAG, "Sin permiso de notificaciones: ${error.localizedDescription}") }
        fun aviso(chatId: String?, cuerpo: String?, porDefecto: String, conSonido: Boolean) {
            val (titulo, texto) = textoDeAviso(servicios, textos, chatId, cuerpo, porDefecto)
            platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) {
                val delante = UIApplication.sharedApplication.applicationState == platform.UIKit.UIApplicationState.UIApplicationStateActive
                if (delante) {
                    if (conSonido && sonido != null && servicios.preferencias.sonidoDentro) sonar(sonido)
                } else {
                    val contenido = platform.UserNotifications.UNMutableNotificationContent()
                    contenido.setTitle(titulo)
                    contenido.setBody(texto)
                    contenido.setSound(platform.UserNotifications.UNNotificationSound.defaultSound)
                    val peticion = platform.UserNotifications.UNNotificationRequest.requestWithIdentifier(
                        platform.Foundation.NSUUID().UUIDString,
                        contenido,
                        null,
                    )
                    centro.addNotificationRequest(peticion) { e -> if (e != null) Registro.w(TAG, "No se pudo avisar: ${e.localizedDescription}") }
                }
            }
        }
        servicios.engine.onMensajeEntrante = { peer, _ -> aviso(peer, null, textos.mensajeNuevo, conSonido = true) }
        servicios.engine.onIncomingText = { peer, cuerpo -> aviso(peer, cuerpo, textos.mensajeNuevo, conSonido = true) }
        servicios.engine.onMencion = { chat, cuerpo -> aviso(chat, cuerpo, textos.mencion, conSonido = true) }
        servicios.engine.onRecordatorio = { chat, cuerpo -> aviso(chat, cuerpo, textos.recordatorio, conSonido = false) }
        // La agenda de Mis notas (docs/diseno-calendario-notas.md §3.6): los
        // avisos de un tick llegan juntos. Hasta tres, uno por uno; si son mas
        // —el equipo estuvo apagado—, uno solo, sin texto, que no es una rafaga.
        servicios.engine.onAvisos = { avisos ->
            if (avisos.size > es.secureaudit.privchat.agenda.AgendaMotor.RAFAGA_MAX) {
                aviso(null, null, textos.recordatorio, conSonido = true)
            } else {
                avisos.forEach { a -> aviso(a.chatId, cuerpoDeAviso(a), textos.recordatorio, conSonido = true) }
            }
        }
        servicios.engine.onContactoNuevo = { peer, _ -> aviso(peer, null, textos.contactoNuevo, conSonido = false) }
        // Con la app cerrada no hay quien avise: se le dejan al sistema las
        // proximas horas, **con un texto que no dice nada** (§3.4). Cada cambio
        // de la agenda las rehace; y al abrir, por si cambio la zona.
        servicios.engine.onAgendaCambia = { planificar(servicios, textos) }
        // La pregunta del diario (docs/diseno-diario-notas.md §7.3): una semana
        // por delante, que aqui nadie vuelve a preguntar hasta que se abre la app.
        servicios.engine.diario.diasPorDelante = es.secureaudit.privchat.diario.DiarioMotor.DIAS_EN_IPHONE
        planificar(servicios, textos)
    }

    /**
     * Las [PROGRAMADOS] horas siguientes en que hay que avisar, como
     * notificaciones locales de un solo uso. Sin disparadores que se repitan
     * solos: seguirian sonando aunque la agenda ya no existiera.
     *
     * Lo unico que sale de la base son instantes; el titulo es el de la app y
     * el cuerpo, «tienes un recordatorio». El texto de verdad solo lo enseña
     * la app cuando esta viva, que es cuando puede leerlo.
     */
    private fun planificar(servicios: ServiciosEscritorio, textos: TextosAviso) {
        val ahora = es.secureaudit.p2pmsg.comun.ahoraMs() / 1000.0
        val horas = runCatching { servicios.engine.agenda.proximosInstantes(PROGRAMADOS, ahora) }.getOrDefault(emptyList())
        platform.darwin.dispatch_async(platform.darwin.dispatch_get_main_queue()) {
            val centro = platform.UserNotifications.UNUserNotificationCenter.currentNotificationCenter()
            centro.removePendingNotificationRequestsWithIdentifiers((0 until PROGRAMADOS).map { "$PREFIJO$it" })
            horas.forEachIndexed { i, cuando ->
                val contenido = platform.UserNotifications.UNMutableNotificationContent()
                contenido.setTitle(textos.titulo)
                contenido.setBody(textos.recordatorioGenerico.ifBlank { textos.recordatorio })
                contenido.setSound(platform.UserNotifications.UNNotificationSound.defaultSound)
                val dentroDe = maxOf(1.0, cuando - ahora)
                val disparador = platform.UserNotifications.UNTimeIntervalNotificationTrigger
                    .triggerWithTimeInterval(dentroDe, repeats = false)
                val peticion = platform.UserNotifications.UNNotificationRequest
                    .requestWithIdentifier("$PREFIJO$i", contenido, disparador)
                centro.addNotificationRequest(peticion) { e ->
                    if (e != null) Registro.w(TAG, "No se pudo programar un aviso: ${e.localizedDescription}")
                }
            }
        }
    }

    actual fun olvidar() {
        val centro = platform.UserNotifications.UNUserNotificationCenter.currentNotificationCenter()
        centro.removeAllPendingNotificationRequests()
        centro.removeAllDeliveredNotifications()
    }

    /** Apple se queda con las 64 mas proximas (lo documenta en la API antigua); 32 deja margen. */
    private const val PROGRAMADOS = 32
    private const val PREFIJO = "agenda-"

    private fun sonar(wav: ByteArray) {
        runCatching {
            val nuevo = platform.AVFAudio.AVAudioPlayer(data = wav.aNSData(), error = null)
            nuevo.prepareToPlay()
            nuevo.play()
            reproductor = nuevo
        }.onFailure { Registro.w(TAG, "No se pudo sonar el aviso", it) }
    }
}

/** Los avisos del sistema de irse al fondo y volver, en la cola principal. */
actual fun observarCicloDeVida(alSalir: () -> Unit, alVolver: () -> Unit) {
    val centro = platform.Foundation.NSNotificationCenter.defaultCenter
    centro.addObserverForName(platform.UIKit.UIApplicationDidEnterBackgroundNotification, null, platform.Foundation.NSOperationQueue.mainQueue) { alSalir() }
    centro.addObserverForName(platform.UIKit.UIApplicationWillEnterForegroundNotification, null, platform.Foundation.NSOperationQueue.mainQueue) { alVolver() }
}

/** La hoja de compartir del sistema. */
actual fun compartirTexto(texto: String) = enHiloPrincipal {
    val delante = controladorDelante() ?: return@enHiloPrincipal
    val hoja = platform.UIKit.UIActivityViewController(activityItems = listOf(texto), applicationActivities = null)
    delante.presentViewController(hoja, animated = true, completion = null)
}

actual fun abrirEnlace(url: String): Boolean {
    val direccion = NSURL.URLWithString(url) ?: return false
    UIApplication.sharedApplication.openURL(direccion, options = emptyMap<Any?, Any>(), completionHandler = null)
    return true
}

/** Skia decodifica JPEG y PNG igual que en el PC; se miran las dimensiones antes de rasterizar. */
actual fun decodificarImagen(bytes: ByteArray): ImageBitmap? = runCatching {
    val imagen = Image.makeFromEncoded(bytes)
    if (imagen.width.toLong() * imagen.height.toLong() > TOPE_PIXELES) return@runCatching null
    imagen.toComposeImageBitmap()
}.getOrNull()

/** El QR lo genera CoreImage (`CIQRCodeGenerator`), sin dependencias nuevas. */
actual fun pintarQr(texto: String, lado: Int): ImageBitmap? = runCatching {
    val filtro = CIFilter.filterWithName("CIQRCodeGenerator") ?: return@runCatching null
    // La invitacion es BINARIA metida en un String por Latin-1 (un byte por
    // caracter, `deLatin1` en el nucleo). Codificarla como UTF-8 partia cada
    // byte >= 0x80 en dos y Android decia «invitacion mal formada» (19-09).
    // Un byte por caracter y correccion L, exactamente como ZXing en el PC.
    val bytes = ByteArray(texto.length) { texto[it].code.toByte() }
    filtro.setValue(bytes.aNSData(), forKey = "inputMessage")
    filtro.setValue("L", forKey = "inputCorrectionLevel")
    val salida = filtro.outputImage ?: return@runCatching null
    val ancho = salida.extent.useContents { size.width }
    if (ancho <= 0.0) return@runCatching null
    val escala = lado / ancho
    val grande = salida.imageByApplyingTransform(CGAffineTransformMakeScale(escala, escala))
    val cg = CIContext().createCGImage(grande, fromRect = grande.extent) ?: return@runCatching null
    val png = UIImagePNGRepresentation(UIImage.imageWithCGImage(cg)) ?: return@runCatching null
    Image.makeFromEncoded(png.aByteArray()).toComposeImageBitmap()
}.getOrNull()

actual fun filtroDeLogTor(): String = ""

actual object AjustesDibujo {
    actual val disponible: Boolean = false
    actual val motivo: MotivoDibujo = MotivoDibujo.ACELERADO
    actual fun pedido(): Boolean = false
    actual fun pedir(software: Boolean) {}
}

private fun NSDate.aDia(): DiaLocal {
    val c = NSCalendar.currentCalendar.components(NSCalendarUnitYear or NSCalendarUnitMonth or NSCalendarUnitDay, fromDate = this)
    return DiaLocal(c.year.toInt(), c.month.toInt(), c.day.toInt())
}

private fun DiaLocal.aFecha(hora: Long = 0, minuto: Long = 0): NSDate {
    val c = NSDateComponents()
    c.year = anio.toLong()
    c.month = mes.toLong()
    c.day = dia.toLong()
    c.hour = hora
    c.minute = minuto
    return NSCalendar.currentCalendar.dateFromComponents(c) ?: NSDate()
}

/** Con la plantilla localizada: cada parte en el orden de ese idioma («2026年10月29日», «29 oct 2026»). */
private fun formatear(fecha: NSDate, plantilla: String): String {
    val f = NSDateFormatter()
    f.locale = localeDeLasFechas()
    f.setLocalizedDateFormatFromTemplate(plantilla)
    return f.stringFromDate(fecha)
}

actual fun diaDe(segundos: Double): DiaLocal = NSDate.dateWithTimeIntervalSince1970(segundos).aDia()

actual fun diaDeHoy(): DiaLocal = NSDate().aDia()

actual fun diaDeAyer(): DiaLocal = NSDate.dateWithTimeIntervalSince1970(NSDate().timeIntervalSince1970 - 86_400.0).aDia()

actual fun formatearDia(dia: DiaLocal): String = formatear(dia.aFecha(), "dMMMyyyy")

/** El reloj de Ajustes → Apariencia como trozo de plantilla: «HHmm» o «hmma». */
private fun relojDePlantilla(): String = if (es.secureaudit.p2pmsg.comun.FormatoDeHora.doce) "hmma" else "HHmm"

actual fun formatearDiaYHora(segundos: Double): String =
    formatear(NSDate.dateWithTimeIntervalSince1970(segundos), "dMMMyyyy" + relojDePlantilla())

actual fun horaDe(segundos: Double?): String? {
    if (segundos == null || segundos <= 0) return null
    return formatear(NSDate.dateWithTimeIntervalSince1970(segundos), "dMMM" + relojDePlantilla())
}

actual fun hoyALas(hora: Int): Double = NSDate().aDia().aFecha(hora = hora.toLong()).timeIntervalSince1970

actual fun mananaALas(hora: Int): Double {
    val manana = NSDate.dateWithTimeIntervalSince1970(NSDate().timeIntervalSince1970 + 86_400.0).aDia()
    return manana.aFecha(hora = hora.toLong()).timeIntervalSince1970
}

/** Sin transportes conectables no hay nada que pedir a moat (reparte obfs4). */
actual fun pedirPuentesMoat(tor: TorTransport): ResultadoMoat? = null

actual fun ampliarPuentes(actuales: String, nuevas: List<String>): String =
    PuentesTexto.normaliza((actuales.lines() + nuevas).filter { it.isNotBlank() }.distinct().joinToString("\n"))

/**
 * Skia en iOS no encuentra la fuente de emojis del sistema y pinta «?» en su
 * lugar (visto el 19-09 en las reacciones). Una vista nativa encima no se
 * pinta dentro de los menus de Compose, asi que el emoji se dibuja con UIKit
 * (Apple Color Emoji) a una imagen, se cachea y Compose la pinta como a
 * cualquier otra. Funciona igual en menus, burbujas y listas.
 */
private val cacheEmoji = mutableMapOf<String, Pair<ImageBitmap, Pair<Double, Double>>?>()

private fun emojiComoImagen(texto: String, puntos: Double): Pair<ImageBitmap, Pair<Double, Double>>? {
    val clave = "$texto@$puntos"
    if (cacheEmoji.containsKey(clave)) return cacheEmoji[clave]
    val resultado = runCatching {
        val ns = platform.Foundation.NSString.create(string = texto)
        // O34 (14-11): en el simulador de iOS 26.3 del Mac esto pinta
        // «?»: UIKit pide `Core/AppleColorEmoji.ttc`, que en ese simulador no
        // existe (solo `CoreAddition/AppleColorEmoji-160px.ttc`), y cae en
        // LastResort. Pedir la fuente por su nombre no lo arregla (probado).
        // Falta verlo en un iPhone de verdad (O11).
        val atributos = mapOf<Any?, Any?>(platform.UIKit.NSFontAttributeName to platform.UIKit.UIFont.systemFontOfSize(puntos))
        val (ancho, alto) = ns.sizeWithAttributes(atributos).useContents { width to height }
        if (ancho <= 0.0 || alto <= 0.0) {
            Registro.w("Emoji", "«$texto» mide ${ancho}x$alto")
            return@runCatching null
        }
        val lienzo = platform.UIKit.UIGraphicsImageRenderer(size = platform.CoreGraphics.CGSizeMake(kotlin.math.ceil(ancho), kotlin.math.ceil(alto)))
        val imagen = lienzo.imageWithActions { _ ->
            ns.drawAtPoint(platform.CoreGraphics.CGPointMake(0.0, 0.0), withAttributes = atributos)
        }
        val png = UIImagePNGRepresentation(imagen) ?: run {
            Registro.w("Emoji", "«$texto» sin PNG")
            return@runCatching null
        }
        Image.makeFromEncoded(png.aByteArray()).toComposeImageBitmap() to (ancho to alto)
    }.onFailure { Registro.w("Emoji", "«$texto» no se dibujó", it) }.getOrNull()
    cacheEmoji[clave] = resultado
    return resultado
}

@androidx.compose.runtime.Composable
actual fun TextoEmoji(texto: String, tamano: androidx.compose.ui.unit.TextUnit, modifier: androidx.compose.ui.Modifier) {
    val puntos = tamano.value.toDouble()
    val dibujo = androidx.compose.runtime.remember(texto, puntos) { emojiComoImagen(texto, puntos) }
    if (dibujo == null) {
        androidx.compose.material3.Text(texto, fontSize = tamano, modifier = modifier)
        return
    }
    val (bitmap, medida) = dibujo
    androidx.compose.foundation.Image(
        bitmap = bitmap,
        contentDescription = texto,
        modifier = modifier.width(medida.first.toFloat().dp).height(medida.second.toFloat().dp),
    )
}

actual fun decodificarImagenAcotada(bytes: ByteArray, ladoMax: Int): ImageBitmap? = runCatching {
    val imagen = UIImage.imageWithData(bytes.aNSData()) ?: return@runCatching null
    // `size` sale de la cabecera, sin descodificar: se mira antes de nada.
    val (ancho, alto) = imagen.size.useContents { width * imagen.scale to height * imagen.scale }
    if (ancho <= 0.0 || alto <= 0.0 || ancho * alto > 100_000_000.0) return@runCatching null
    val factor = minOf(1.0, ladoMax / maxOf(ancho, alto))
    // preparingThumbnailOfSize (iOS 15) descodifica ya reducida.
    val reducida = imagen.imageByPreparingThumbnailOfSize(platform.CoreGraphics.CGSizeMake(ancho * factor, alto * factor)) ?: return@runCatching null
    val jpeg = platform.UIKit.UIImageJPEGRepresentation(reducida, 0.92) ?: return@runCatching null
    Image.makeFromEncoded(jpeg.aByteArray()).toComposeImageBitmap()
}.getOrNull()

/**
 * Llamadas en el iPhone (docs/diseno-videollamadas.md §15.4): `AVAudioEngine`
 * con la cancelación de eco del sistema y el Opus de Apple a tasa constante
 * ([MediosLlamadaIos]).
 */
actual fun cancelaElEco(): Boolean = true

actual fun mediosDeLlamada(): (() -> es.secureaudit.privchat.llamada.MediosLlamada)? = { MediosLlamadaIos() }

/** Micro en el iPhone: lo mismo que mira [MediosLlamadaIos] antes de abrirlo. */
actual fun hayMicrofono(): Boolean =
    AVAudioSession.sharedInstance().inputAvailable

/** En el iPhone los aparatos de la llamada los decide el sistema. */
actual object DispositivosLlamada {
    actual val disponible: Boolean = false
    actual fun microfonos(): List<String> = emptyList()
    actual fun altavoces(): List<String> = emptyList()
    actual fun camaras(): List<String> = emptyList()
    actual var microfono: String? = null
    actual var altavoz: String? = null
    actual var camara: String? = null
}

/** Vídeo en el iPhone (§15.7): la cámara frontal y VideoToolbox ([MediosVideoIos]). */
actual fun mediosDeVideo(): (() -> VideoPc)? = { MediosVideoIos() }

/** Accesibilidad → Movimiento → «Reducir movimiento». */
actual fun sistemaPideMenosMovimiento(): Boolean = platform.UIKit.UIAccessibilityIsReduceMotionEnabled()

// ---------- O99: GIF animados, pegatinas y portapapeles (docs/diseno-apariencia.md §17) ----------

/** Tope de memoria de los fotogramas de una animación (ancho × alto × 4 × fotogramas). */
private const val TOPE_BYTES_ANIMACION = 48L * 1024 * 1024

actual fun fotogramasAnimados(bytes: ByteArray): List<Pair<ImageBitmap, Int>>? = runCatching {
    val codec = org.jetbrains.skia.Codec.makeFromData(org.jetbrains.skia.Data.makeFromBytes(bytes))
    val n = codec.frameCount
    if (n < 2) return@runCatching null
    val ancho = codec.width
    val alto = codec.height
    if (ancho <= 0 || alto <= 0 || ancho.toLong() * alto > TOPE_PIXELES) return@runCatching null
    val porFotograma = ancho.toLong() * alto * 4
    val paso = maxOf(1, ((porFotograma * n) / TOPE_BYTES_ANIMACION + 1).toInt())
    val info = codec.framesInfo
    val salida = ArrayList<Pair<ImageBitmap, Int>>()
    var i = 0
    while (i < n) {
        val b = org.jetbrains.skia.Bitmap()
        b.allocN32Pixels(ancho, alto)
        codec.readPixels(b, i)
        b.setImmutable()
        // Lo que dura: la suma de los que se saltan, y nunca menos de 20 ms (los navegadores hacen igual).
        var ms = 0
        for (k in i until minOf(n, i + paso)) ms += info[k].duration.let { if (it <= 10) 100 else it }
        salida += b.asComposeImageBitmap() to ms
        i += paso
    }
    salida
}.getOrNull()

actual fun pegatinaPng(bytes: ByteArray, ladoMax: Int): ByteArray? = runCatching {
    val img = org.jetbrains.skia.Image.makeFromEncoded(bytes)
    if (img.width <= 0 || img.height <= 0 || img.width.toLong() * img.height > TOPE_PIXELES) return@runCatching null
    val b = org.jetbrains.skia.Bitmap.makeFromImage(img)
    if (!conTransparencia(b)) return@runCatching null
    val factor = minOf(1f, ladoMax.toFloat() / maxOf(img.width, img.height))
    val w = maxOf(1, (img.width * factor).toInt())
    val h = maxOf(1, (img.height * factor).toInt())
    val superficie = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
    superficie.canvas.drawImageRect(img, org.jetbrains.skia.Rect.makeWH(w.toFloat(), h.toFloat()))
    superficie.makeImageSnapshot().encodeToData(org.jetbrains.skia.EncodedImageFormat.PNG)?.bytes
}.getOrNull()

private fun conTransparencia(b: org.jetbrains.skia.Bitmap): Boolean {
    if (b.alphaType == org.jetbrains.skia.ColorAlphaType.OPAQUE) return false
    val paso = maxOf(1, minOf(b.width, b.height) / 32)
    var y = 0
    while (y < b.height) {
        var x = 0
        while (x < b.width) {
            if ((b.getColor(x, y) ushr 24) < 250) return true
            x += paso
        }
        y += paso
    }
    return false
}

actual fun imagenPegable(): ByteArray? = runCatching {
    val p = platform.UIKit.UIPasteboard.generalPasteboard
    // Un GIF o WebP animado, tal cual (se limpia al enviar); si no, la imagen en PNG.
    val datos = p.dataForPasteboardType("com.compuserve.gif")
        ?: p.dataForPasteboardType("org.webmproject.webp")
        ?: p.image?.let { UIImagePNGRepresentation(it) }
    datos?.aByteArray()
}.getOrNull()

/** Mirar si hay imagen no pide permiso (leerla sí): por eso va aparte. */
actual fun hayImagenPegable(): Boolean = platform.UIKit.UIPasteboard.generalPasteboard.hasImages

/** En el iPhone el GIF copiado viene entero (com.compuserve.gif): no hace falta descargar nada. */
actual fun gifWebDelPortapapeles(): String? = null

/** En el iPhone el panel de expresiones no sale (está el teclado). */
actual val panelGifDelSistema: Boolean = false

// El color del icono (`iconoAppDisponible`, `aplicarIconoApp`) está en IconoApp.ios.kt.

actual fun temporalesDelSistema(): List<Fichero> = listOf(Fichero(platform.Foundation.NSTemporaryDirectory()))

actual fun androidx.compose.ui.Modifier.zonaDeSoltar(
    activa: Boolean,
    alEncima: (Boolean) -> Unit,
    alSoltar: (Soltado) -> Unit,
): androidx.compose.ui.Modifier = this

actual fun ficherosPegables(): List<es.secureaudit.p2pmsg.comun.Fichero> = emptyList()
