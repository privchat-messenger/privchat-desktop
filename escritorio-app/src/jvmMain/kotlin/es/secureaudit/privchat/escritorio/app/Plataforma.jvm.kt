package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.ui.composed
import androidx.compose.ui.draganddrop.awtTransferable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.asComposeImageBitmap
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.escritorio.Dibujo
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.Qr
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.p2pmsg.transport.Moat
import es.secureaudit.p2pmsg.transport.TorTransport
import java.awt.EventQueue
import java.awt.FileDialog
import java.awt.Frame
import java.awt.SystemTray
import java.awt.Toolkit
import java.awt.TrayIcon
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.imageio.ImageIO
import javax.swing.JFileChooser
import javax.swing.SwingUtilities

private const val TAG = "Plataforma"

/**
 * Los dialogos de fichero de un PC.
 *
 * En Windows, el dialogo **nativo** (`FileDialog`): es el del sistema, con
 * sus accesos rapidos y su busqueda. En Linux, `JFileChooser` de Swing y no
 * el nativo: `FileDialog` carga GTK dentro del proceso y con Skia delante lo
 * mata. Los dos van en el hilo de eventos de AWT, que es donde exigen vivir.
 */
actual val enTelefono: Boolean = false

actual val demoDisponible: Boolean =
    es.secureaudit.privchat.escritorio.Rutas.Sistema.actual() == es.secureaudit.privchat.escritorio.Rutas.Sistema.MAC

/** «Donar» en todas partes menos en la copia de la Mac App Store (pauta 3.1.1). */
actual val donarDisponible: Boolean = !enLaMacAppStore()

/**
 * Si esta copia es la de la Mac App Store. Dos señas, cualquiera vale: el
 * recibo que la tienda deja en `Contents/_MASReceipt/receipt` (el zip de la
 * web no lo tiene) y el contenedor del sandbox, que solo la copia de la tienda
 * lleva (`APP_SANDBOX_CONTAINER_ID` en el entorno; la de la web no se encierra,
 * ver macos/entitlements.plist). La ruta del lanzador la deja jpackage en
 * `jpackage.app-path` (`…/PrivChat.app/Contents/MacOS/PrivChat`).
 */
internal fun enLaMacAppStore(
    lanzador: String? = System.getProperty("jpackage.app-path"),
    entorno: Map<String, String> = System.getenv(),
    sistema: es.secureaudit.privchat.escritorio.Rutas.Sistema = es.secureaudit.privchat.escritorio.Rutas.Sistema.actual(),
): Boolean {
    if (sistema != es.secureaudit.privchat.escritorio.Rutas.Sistema.MAC) return false
    if (!entorno["APP_SANDBOX_CONTAINER_ID"].isNullOrBlank()) return true
    val contents = lanzador?.let { File(it).parentFile?.parentFile } ?: return false
    return File(contents, "_MASReceipt/receipt").isFile
}

actual fun idiomaDelSistema(): String = Locale.getDefault().language.orEmpty()

actual object Ficheros {
    private val esWindows: Boolean
        get() = System.getProperty("os.name").lowercase(Locale.ROOT).startsWith("windows")

    actual fun abrir(titulo: String, alElegir: (Fichero?) -> Unit) {
        val elegido = enElHiloDeEventos {
            if (esWindows) nativoAbrir(titulo) else swing(titulo, guardar = false, sugerido = null)
        }?.takeIf { it.isFile }
        alElegir(elegido)
    }

    actual fun guardar(titulo: String, sugerido: String, alElegir: (Fichero?) -> Unit) {
        val elegido = enElHiloDeEventos {
            if (esWindows) nativoGuardar(titulo, sugerido) else swing(titulo, guardar = true, sugerido = sugerido)
        }
        alElegir(elegido)
    }

    /** En un PC el fichero es del usuario desde el principio: nada que hacer. */
    actual fun terminar(fichero: Fichero) {}

    /**
     * Varios ficheros de una vez (§18.3, O103): el diálogo nativo con
     * selección múltiple en Windows, Swing en Linux y macOS. Vacío si se cancela.
     */
    fun abrirVarios(titulo: String): List<File> {
        var elegidos: List<File> = emptyList()
        enElHiloDeEventos {
            elegidos = if (esWindows) {
                val dialogo = FileDialog(null as Frame?, titulo, FileDialog.LOAD)
                dialogo.isMultipleMode = true
                dialogo.isVisible = true
                dialogo.files?.toList().orEmpty()
            } else {
                val selector = JFileChooser()
                selector.dialogTitle = titulo
                selector.isMultiSelectionEnabled = true
                if (selector.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) selector.selectedFiles.toList() else emptyList()
            }
            null
        }
        return elegidos.filter { it.isFile }
    }

    /** Swing en los dos sistemas: `FileDialog` no sabe elegir carpetas. */
    actual fun elegirCarpeta(titulo: String, alElegir: (testigo: String?, nombre: String?) -> Unit) {
        val elegida = enElHiloDeEventos {
            val selector = JFileChooser()
            selector.dialogTitle = titulo
            selector.fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
            selector.isMultiSelectionEnabled = false
            if (selector.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) selector.selectedFile else null
        }?.takeIf { it.isDirectory }
        alElegir(elegida?.absolutePath, elegida?.name)
    }

    private fun nativoAbrir(titulo: String): File? {
        val dialogo = FileDialog(null as Frame?, titulo, FileDialog.LOAD)
        dialogo.isVisible = true
        val carpeta = dialogo.directory ?: return null
        val nombre = dialogo.file ?: return null
        return File(carpeta, nombre)
    }

    private fun nativoGuardar(titulo: String, sugerido: String): File? {
        val dialogo = FileDialog(null as Frame?, titulo, FileDialog.SAVE)
        dialogo.file = sugerido
        dialogo.isVisible = true
        val carpeta = dialogo.directory ?: return null
        val nombre = dialogo.file ?: return null
        return File(carpeta, nombre)
    }

    private fun swing(titulo: String, guardar: Boolean, sugerido: String?): File? {
        val selector = JFileChooser()
        selector.dialogTitle = titulo
        selector.isMultiSelectionEnabled = false
        sugerido?.let { selector.selectedFile = File(it) }
        val respuesta = if (guardar) selector.showSaveDialog(null) else selector.showOpenDialog(null)
        return if (respuesta == JFileChooser.APPROVE_OPTION) selector.selectedFile else null
    }

    private fun enElHiloDeEventos(bloque: () -> File?): File? {
        if (SwingUtilities.isEventDispatchThread()) return runCatching(bloque).getOrElse { fallo(it) }
        var salida: File? = null
        var error: Throwable? = null
        runCatching {
            EventQueue.invokeAndWait {
                runCatching { salida = bloque() }.onFailure { error = it }
            }
        }.onFailure { error = it }
        error?.let { return fallo(it) }
        return salida
    }

    private fun fallo(e: Throwable): File? {
        Registro.w(TAG, "El selector de ficheros no se pudo abrir", e)
        return null
    }
}

/**
 * Avisos por la bandeja del sistema. Sin contenido: solo «hay un mensaje
 * nuevo», nunca de quien ni que dice, que es lo que un aviso del sistema
 * dejaria en el registro de notificaciones.
 */
actual object Avisos {
    private var icono: TrayIcon? = null

    actual fun conectar(servicios: ServiciosEscritorio, textos: TextosAviso, sonido: ByteArray?) {
        val bandeja = preparar(textos.titulo)
        fun aviso(chatId: String?, cuerpo: String?, porDefecto: String, conSonido: Boolean) {
            val (titulo, texto) = textoDeAviso(servicios, textos, chatId, cuerpo, porDefecto)
            if (bandeja != null) avisar(bandeja, titulo, texto)
            if (conSonido && sonido != null && servicios.preferencias.sonidoDentro) sonar(sonido)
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
    }

    /** En un PC los avisos solo salen con la ventana abierta: no se le deja nada programado al sistema. */
    actual fun olvidar() {}

    /** El aviso corto de dentro de la app: el mismo `.wav` que Android, por la salida por defecto. */
    private fun sonar(wav: ByteArray) {
        runCatching {
            val flujo = javax.sound.sampled.AudioSystem.getAudioInputStream(java.io.ByteArrayInputStream(wav))
            val clip = javax.sound.sampled.AudioSystem.getClip()
            clip.open(flujo)
            clip.addLineListener { if (it.type == javax.sound.sampled.LineEvent.Type.STOP) clip.close() }
            clip.start()
        }.onFailure { Registro.w(TAG, "No se pudo sonar el aviso", it) }
    }

    private fun preparar(titulo: String): TrayIcon? {
        icono?.let { return it }
        if (!SystemTray.isSupported()) {
            Registro.i(TAG, "Este escritorio no tiene bandeja: no habra avisos")
            return null
        }
        return runCatching {
            val imagen = Toolkit.getDefaultToolkit().createImage(ByteArray(0))
            val nuevo = TrayIcon(imagen, titulo)
            nuevo.isImageAutoSize = true
            SystemTray.getSystemTray().add(nuevo)
            icono = nuevo
            nuevo
        }.onFailure { Registro.w(TAG, "No se pudo poner el icono de bandeja", it) }.getOrNull()
    }

    private fun avisar(icono: TrayIcon, titulo: String, texto: String) {
        runCatching { icono.displayMessage(titulo, texto, TrayIcon.MessageType.NONE) }
            .onFailure { Registro.w(TAG, "No se pudo mostrar el aviso", it) }
    }
}

actual fun decodificarImagen(bytes: ByteArray): ImageBitmap? = runCatching {
    // Sin cache en fichero: ImageIO deja si no la imagen **en claro** en el
    // directorio temporal del sistema. Se pide aqui tambien por si esta es la
    // primera imagen que toca el proceso.
    Imagenes.desactivarFicherosTemporales()
    ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { flujo ->
        val lectores = ImageIO.getImageReaders(flujo)
        if (!lectores.hasNext()) return@runCatching null
        val lector = lectores.next()
        try {
            lector.setInput(flujo, true, true)
            // Se miran las dimensiones **antes** de expandir nada.
            val ancho = lector.getWidth(0).toLong()
            val alto = lector.getHeight(0).toLong()
            if (ancho * alto > TOPE_PIXELES) return@runCatching null
            val img: BufferedImage = lector.read(0)
            img.toComposeImageBitmap()
        } finally {
            lector.dispose()
        }
    }
}.getOrNull()

actual fun pintarQr(texto: String, lado: Int): ImageBitmap? = Qr.pintar(texto, lado)?.toComposeImageBitmap()

actual fun filtroDeLogTor(): String = System.getProperty("privchat.tor.log").orEmpty()

actual object AjustesDibujo {
    actual val disponible: Boolean get() = Dibujo.carpeta != null
    actual val motivo: MotivoDibujo
        get() = when (Dibujo.motivo) {
            Dibujo.Motivo.DE_FUERA -> MotivoDibujo.DE_FUERA
            Dibujo.Motivo.PEDIDO -> MotivoDibujo.PEDIDO
            Dibujo.Motivo.MAQUINA_VIRTUAL -> MotivoDibujo.MAQUINA_VIRTUAL
            else -> MotivoDibujo.ACELERADO
        }
    actual fun pedido(): Boolean = Dibujo.carpeta?.let { Dibujo.pedido(it) } ?: false
    actual fun pedir(software: Boolean) {
        Dibujo.carpeta?.let { Dibujo.pedir(it, software) }
    }
}

private fun LocalDate.aDia() = DiaLocal(year, monthValue, dayOfMonth)

private fun DiaLocal.aLocalDate() = LocalDate.of(anio, mes, dia)

actual fun diaDe(segundos: Double): DiaLocal =
    Instant.ofEpochMilli((segundos * 1000).toLong()).atZone(ZoneId.systemDefault()).toLocalDate().aDia()

actual fun diaDeHoy(): DiaLocal = LocalDate.now().aDia()

actual fun diaDeAyer(): DiaLocal = LocalDate.now().minusDays(1).aDia()

/**
 * El locale de las fechas: el del sistema si la interfaz está en su idioma, y
 * si no, inglés, que es en lo que sale la interfaz (2.24.1). Con un sistema en
 * francés la interfaz cae a `values/` (inglés) y las fechas no pueden salir en
 * francés en medio de textos en inglés. La región se conserva (zh_ES → «10月»).
 */
internal fun localeDeLasFechas(): Locale {
    val l = Locale.getDefault()
    return if (l.language in IDIOMAS_DE_LA_INTERFAZ) l else Locale.ENGLISH
}

/** Los idiomas que tienen recursos propios (`composeResources/values-*`, más el inglés de `values/`). */
internal val IDIOMAS_DE_LA_INTERFAZ = setOf("en", "es", "ru", "zh")

/** El chino pone el año y el mes delante y el día con 日 («2026年10月29日»); «d MMM» daba «29 10月». */
private fun patron(zh: String, otros: String): String = if (localeDeLasFechas().language == "zh") zh else otros

actual fun formatearDia(dia: DiaLocal): String =
    dia.aLocalDate().format(DateTimeFormatter.ofPattern(patron("yyyy年M月d日", "d MMM yyyy"), localeDeLasFechas()))

actual fun formatearDiaYHora(segundos: Double): String =
    Instant.ofEpochMilli((segundos * 1000).toLong())
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(es.secureaudit.p2pmsg.comun.FormatoDeHora.en(patron("yyyy年M月d日 HH:mm", "d MMM yyyy, HH:mm")), localeDeLasFechas()))

actual fun horaDe(segundos: Double?): String? {
    if (segundos == null || segundos <= 0) return null
    return Instant.ofEpochMilli((segundos * 1000).toLong())
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(es.secureaudit.p2pmsg.comun.FormatoDeHora.en(patron("M月d日 HH:mm", "d MMM HH:mm")), localeDeLasFechas()))
}

actual fun hoyALas(hora: Int): Double =
    LocalDate.now().atTime(LocalTime.of(hora, 0)).atZone(ZoneId.systemDefault()).toEpochSecond().toDouble()

actual fun mananaALas(hora: Int): Double =
    LocalDate.now().plusDays(1).atTime(LocalTime.of(hora, 0))
        .atZone(ZoneId.systemDefault()).toEpochSecond().toDouble()

actual fun pedirPuentesMoat(tor: TorTransport): ResultadoMoat? =
    Moat.pedir(tor)?.let { ResultadoMoat(it.lineas, if (it.via == Moat.Via.TOR) ViaMoat.TOR else ViaMoat.DIRECTO) }

actual fun ampliarPuentes(actuales: String, nuevas: List<String>): String = Moat.ampliar(actuales, nuevas)

/** En un PC la ventana no se «va al fondo» como una app de telefono: no hay bloqueo por tiempo. */
actual fun observarCicloDeVida(alSalir: () -> Unit, alVolver: () -> Unit) {}

/** Sin hoja de compartir del sistema: al portapapeles, que es lo que se pega en cualquier sitio. */
actual fun compartirTexto(texto: String) {
    runCatching {
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(texto), null)
    }
}

actual fun abrirEnlace(url: String): Boolean = runCatching {
    if (!java.awt.Desktop.isDesktopSupported()) return false
    val escritorio = java.awt.Desktop.getDesktop()
    // La denuncia es un `mailto:`: donde el sistema distingue el correo del
    // navegador se le pide el correo; donde no, `browse` lo entrega igual.
    if (url.startsWith("mailto:") && escritorio.isSupported(java.awt.Desktop.Action.MAIL)) {
        escritorio.mail(java.net.URI(url))
    } else {
        escritorio.browse(java.net.URI(url))
    }
    true
}.getOrDefault(false)

@androidx.compose.runtime.Composable
actual fun TextoEmoji(texto: String, tamano: androidx.compose.ui.unit.TextUnit, modifier: androidx.compose.ui.Modifier) {
    androidx.compose.material3.Text(texto, fontSize = tamano, modifier = modifier)
}

actual fun marcaDeTiempoLocal(): String =
    java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())

/** En un PC el origen es el fichero del usuario, que no caduca. */
actual fun conservarParaEnvio(f: Fichero): Fichero = f

actual fun limpiarSalientes(servicios: ServiciosEscritorio) {}

actual fun decodificarImagenAcotada(bytes: ByteArray, ladoMax: Int): ImageBitmap? = runCatching {
    Imagenes.desactivarFicherosTemporales()
    ImageIO.createImageInputStream(ByteArrayInputStream(bytes)).use { flujo ->
        val lectores = ImageIO.getImageReaders(flujo)
        if (!lectores.hasNext()) return@runCatching null
        val lector = lectores.next()
        try {
            lector.setInput(flujo, true, true)
            // Las dimensiones se miran antes de expandir nada.
            val ancho = lector.getWidth(0)
            val alto = lector.getHeight(0)
            if (ancho <= 0 || alto <= 0 || ancho.toLong() * alto > 100_000_000L) return@runCatching null
            val paso = maxOf(1, (maxOf(ancho, alto) + ladoMax - 1) / ladoMax)
            val parametros = lector.defaultReadParam.apply { setSourceSubsampling(paso, paso, 0, 0) }
            lector.read(0, parametros).toComposeImageBitmap()
        } finally {
            lector.dispose()
        }
    }
}.getOrNull()

/** En un PC no hay fototeca: el selector de ficheros. */
actual object SelectorFotos {
    actual fun elegir(titulo: String, alElegir: (ByteArray?) -> Unit) {
        Ficheros.abrir(titulo) { f ->
            if (f == null) return@abrir alElegir(null)
            val bytes = runCatching { f.readBytes() }.getOrNull()
            Ficheros.terminar(f)
            alElegir(bytes)
        }
    }

    /** Solo para las pruebas: lo que «se elige» sin abrir el diálogo del sistema. */
    @Volatile
    internal var paraPruebas: List<ByteArray>? = null

    actual fun elegirVarias(titulo: String, tope: Int, alElegir: (List<ByteArray>) -> Unit) {
        // El diálogo del PC no tiene tope: se devuelven TODAS (hasta tope + 1, para
        // no leer cientos) y la conversación recorta a [tope] y avisa. En el iPhone
        // el selector del sistema ya corta en [tope] (antes se pedía tope + 1 y el
        // iPhone decía «hasta 11», 15-11).
        paraPruebas?.let { return alElegir(it.take(tope + 1)) }
        val elegidos = Ficheros.abrirVarios(titulo)
        alElegir(elegidos.take(tope + 1).mapNotNull { f -> runCatching { f.readBytes() }.getOrNull() })
    }
}

/** En el PC no se publican historias: «Publicar solo con Wi-Fi» sale «No disponible». */
actual val redMedidaDisponible: Boolean = false

actual fun vigilarRedMedida(servicios: es.secureaudit.privchat.escritorio.ServiciosEscritorio) {}

actual val grabarVideoDisponible: Boolean = false

@androidx.compose.runtime.Composable
actual fun PantallaGrabarVideo(
    alVideo: (ByteArray) -> Unit,
    alCancelar: () -> Unit,
    limiteMs: Long,
    limiteBytes: Long,
    frontalInicial: Boolean,
) {
    androidx.compose.runtime.LaunchedEffect(Unit) { alCancelar() }
}

// ---------------- Escáner de documentos: «PDF de imágenes» ----------------

/** En un PC no hay escáner con cámara: la webcam da páginas malas (docs/diseno-escaner-pdf.md §7). */
actual val escanerConCamara: Boolean = false

actual fun abrirEscanerSistema(alPaginas: (List<ByteArray>?) -> Unit) = alPaginas(null)

/**
 * El diálogo de abrir con selección múltiple: el nativo en Windows (como
 * [Ficheros]) y el de Swing en Linux y macOS, filtrado a imágenes. Se
 * devuelven lectores, no bytes: cada imagen se lee cuando le llega el turno
 * de recortarse.
 */
actual fun elegirImagenes(titulo: String, alElegir: (List<() -> ByteArray?>) -> Unit) {
    val esWindows = System.getProperty("os.name").lowercase(Locale.ROOT).startsWith("windows")
    var elegidos: List<File> = emptyList()
    val abrir = {
        elegidos = if (esWindows) {
            val dialogo = FileDialog(null as Frame?, titulo, FileDialog.LOAD)
            dialogo.isMultipleMode = true
            dialogo.isVisible = true
            dialogo.files.toList()
        } else {
            val selector = JFileChooser()
            selector.dialogTitle = titulo
            selector.isMultiSelectionEnabled = true
            selector.fileFilter = javax.swing.filechooser.FileNameExtensionFilter(
                titulo, *Imagenes.EXTENSIONES.toTypedArray(),
            )
            if (selector.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) selector.selectedFiles.toList() else emptyList()
        }
    }
    runCatching { if (SwingUtilities.isEventDispatchThread()) abrir() else EventQueue.invokeAndWait(abrir) }
    alElegir(
        elegidos.filter { it.isFile }.sortedBy { it.name.lowercase(Locale.ROOT) }.map { f ->
            { runCatching { f.readBytes() }.getOrNull() }
        },
    )
}

/**
 * Llamadas en el PC: si hay salida de audio a 16 kHz (§15.4). El micro no hace
 * falta: sin él se manda silencio, como en el iPhone (ver [MediosLlamadaJvm]).
 */
actual fun cancelaElEco(): Boolean = false

actual fun mediosDeLlamada(): (() -> es.secureaudit.privchat.llamada.MediosLlamada)? {
    val formato = javax.sound.sampled.AudioFormat(16_000f, 16, 1, true, false)
    val hay = runCatching {
        javax.sound.sampled.AudioSystem.isLineSupported(javax.sound.sampled.DataLine.Info(javax.sound.sampled.SourceDataLine::class.java, formato))
    }.getOrDefault(false)
    return if (hay) ({ MediosLlamadaJvm() }) else null
}

/**
 * Los aparatos de las llamadas en el PC: los mezcladores de Java Sound que dan
 * una entrada (micro) o una salida (altavoz) a 16 kHz, y las webcams de la
 * cámara nativa. Los «Port …» de Java no dan líneas de datos y no salen.
 */
actual object DispositivosLlamada {
    private val formato = javax.sound.sampled.AudioFormat(16_000f, 16, 1, true, false)

    actual val disponible: Boolean = true

    private fun mezcladores(linea: Class<out javax.sound.sampled.DataLine>): List<javax.sound.sampled.Mixer.Info> =
        runCatching {
            javax.sound.sampled.AudioSystem.getMixerInfo().filter { info ->
                runCatching {
                    javax.sound.sampled.AudioSystem.getMixer(info).isLineSupported(javax.sound.sampled.DataLine.Info(linea, formato))
                }.getOrDefault(false)
            }
        }.getOrDefault(emptyList())

    actual fun microfonos(): List<String> = mezcladores(javax.sound.sampled.TargetDataLine::class.java).map { it.name }.distinct()
    actual fun altavoces(): List<String> = mezcladores(javax.sound.sampled.SourceDataLine::class.java).map { it.name }.distinct()
    actual fun camaras(): List<String> =
        runCatching { es.secureaudit.privchat.escritorio.Camara.disponibles().map { it.nombre } }.getOrDefault(emptyList())

    @Volatile actual var microfono: String? = null
    @Volatile actual var altavoz: String? = null
    @Volatile actual var camara: String? = null

    /** El mezclador elegido para [linea], o null (el del sistema) si no está. */
    internal fun mezclador(nombre: String?, linea: Class<out javax.sound.sampled.DataLine>): javax.sound.sampled.Mixer.Info? =
        nombre?.let { n -> mezcladores(linea).firstOrNull { it.name == n } }
}

/** Micro en el PC: una entrada de audio a 16 kHz, la que abre [MediosLlamadaJvm]. */
actual fun hayMicrofono(): Boolean = runCatching {
    val formato = javax.sound.sampled.AudioFormat(16_000f, 16, 1, true, false)
    javax.sound.sampled.AudioSystem.isLineSupported(javax.sound.sampled.DataLine.Info(javax.sound.sampled.TargetDataLine::class.java, formato))
}.getOrDefault(false)

/**
 * Vídeo en el PC: si el sistema da H.264 (Media Foundation en Windows, GStreamer en Linux).
 * Sin webcam o sin codificador también: se ve al otro y la cámara propia queda apagada.
 */
actual fun mediosDeVideo(): (() -> VideoPc)? =
    if (es.secureaudit.privchat.escritorio.H264Nativo.disponible) ({ MediosVideoJvm() }) else null

/** En el PC no hay forma fiable de saberlo desde Compose: queda el ajuste de Apariencia. */
actual fun sistemaPideMenosMovimiento(): Boolean = false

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
    val portapapeles = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    // Un fichero copiado (GIF, WebP, PNG...): sus bytes tal cual (se limpian al enviar).
    if (portapapeles.isDataFlavorAvailable(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) {
        @Suppress("UNCHECKED_CAST")
        val ficheros = portapapeles.getData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as List<java.io.File>
        val f = ficheros.firstOrNull { it.extension.lowercase() in setOf("gif", "webp", "png", "jpg", "jpeg") }
        if (f != null && f.length() in 1..es.secureaudit.p2pmsg.comun.ImagenAnimada.MAX_BYTES.toLong()) return@runCatching f.readBytes()
    }
    // Una imagen copiada (de un navegador, del panel Win+. ...): a PNG.
    if (portapapeles.isDataFlavorAvailable(java.awt.datatransfer.DataFlavor.imageFlavor)) {
        val imagen = portapapeles.getData(java.awt.datatransfer.DataFlavor.imageFlavor) as java.awt.Image
        val b = BufferedImage(imagen.getWidth(null), imagen.getHeight(null), BufferedImage.TYPE_INT_ARGB)
        b.createGraphics().apply { drawImage(imagen, 0, 0, null); dispose() }
        val salida = java.io.ByteArrayOutputStream()
        ImageIO.write(b, "png", salida)
        return@runCatching salida.toByteArray()
    }
    null
}.getOrNull()

actual fun hayImagenPegable(): Boolean = false

actual fun gifWebDelPortapapeles(): String? = runCatching {
    val portapapeles = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    // Si hay un fichero copiado, manda el fichero (imagenPegable), no la web.
    if (portapapeles.isDataFlavorAvailable(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) return@runCatching null
    // Con `document=all`: sin ese parámetro Java dice que no hay HTML (comprobado el 15-11 con el panel Win+.).
    val sabor = java.awt.datatransfer.DataFlavor("text/html;class=java.lang.String;document=all")
    if (!portapapeles.isDataFlavorAvailable(sabor)) return@runCatching null
    val html = portapapeles.getData(sabor) as? String ?: return@runCatching null
    urlGifConocida(html)
}.getOrNull()

actual val panelGifDelSistema: Boolean = System.getProperty("os.name").orEmpty().lowercase(Locale.ROOT).startsWith("windows")

actual val iconoAppDisponible: Boolean = true

/**
 * El color del icono de la ventana: `Principal.kt` lo lee y repinta la
 * ventana (y el Dock en el Mac) cuando cambia. Empieza en verde: antes de
 * abrir el almacén no se sabe el elegido, y no se guarda fuera de él.
 */
internal val colorIconoVentana = androidx.compose.runtime.mutableStateOf(es.secureaudit.privchat.apariencia.Acento.VERDE)

actual fun aplicarIconoApp(color: es.secureaudit.privchat.apariencia.Acento) {
    colorIconoVentana.value = color
}

actual fun temporalesDelSistema(): List<es.secureaudit.p2pmsg.comun.Fichero> = emptyList()

/** Lo aprovechable de un arrastre o del portapapeles: archivos (no carpetas) o, si no hay, texto. */
internal fun soltadoDe(t: java.awt.datatransfer.Transferable): Soltado? {
    val ficheros = runCatching {
        if (!t.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) return@runCatching emptyList()
        (t.getTransferData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as? List<*>)
            .orEmpty().filterIsInstance<java.io.File>().filter { it.isFile }
    }.getOrDefault(emptyList())
    val texto = if (ficheros.isNotEmpty()) {
        null
    } else {
        runCatching {
            if (!t.isDataFlavorSupported(java.awt.datatransfer.DataFlavor.stringFlavor)) return@runCatching null
            (t.getTransferData(java.awt.datatransfer.DataFlavor.stringFlavor) as? String)?.trim()?.takeIf { it.isNotEmpty() }
        }.getOrNull()
    }
    return if (ficheros.isEmpty() && texto == null) null else Soltado(ficheros, texto)
}

@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)
actual fun androidx.compose.ui.Modifier.zonaDeSoltar(
    activa: Boolean,
    alEncima: (Boolean) -> Unit,
    alSoltar: (Soltado) -> Unit,
): androidx.compose.ui.Modifier = composed {
    if (!activa) return@composed this
    val encima by androidx.compose.runtime.rememberUpdatedState(alEncima)
    val soltar by androidx.compose.runtime.rememberUpdatedState(alSoltar)
    val destino = androidx.compose.runtime.remember {
        object : androidx.compose.ui.draganddrop.DragAndDropTarget {
            override fun onEntered(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { encima(true) }
            override fun onExited(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { encima(false) }
            override fun onEnded(event: androidx.compose.ui.draganddrop.DragAndDropEvent) { encima(false) }
            override fun onDrop(event: androidx.compose.ui.draganddrop.DragAndDropEvent): Boolean {
                encima(false)
                val llegado = soltadoDe(event.awtTransferable) ?: return false
                soltar(llegado)
                return true
            }
        }
    }
    dragAndDropTarget(shouldStartDragAndDrop = { true }, target = destino)
}

actual fun ficherosPegables(): List<es.secureaudit.p2pmsg.comun.Fichero> = runCatching {
    val portapapeles = java.awt.Toolkit.getDefaultToolkit().systemClipboard
    if (!portapapeles.isDataFlavorAvailable(java.awt.datatransfer.DataFlavor.javaFileListFlavor)) return@runCatching emptyList()
    (portapapeles.getData(java.awt.datatransfer.DataFlavor.javaFileListFlavor) as? List<*>)
        .orEmpty().filterIsInstance<java.io.File>().filter { it.isFile }
}.getOrDefault(emptyList())
