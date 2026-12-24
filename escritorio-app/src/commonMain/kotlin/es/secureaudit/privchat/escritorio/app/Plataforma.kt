package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.Modifier
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.escritorio.ServiciosEscritorio

/*
 * La costura de plataforma de la ventana (docs/diseno-apple.md, B2): lo que
 * las pantallas necesitan del sistema y que un PC y un iPhone resuelven
 * distinto. Las pantallas son comunes; esto no.
 */

/**
 * Los diálogos de fichero del sistema. En un PC son modales y contestan en
 * el acto; en iOS el selector de documentos es una hoja asíncrona, así que
 * la respuesta llega siempre por retrollamada (en el hilo que pinta) y el
 * PC la llama sin más al volver del diálogo.
 *
 * El ciclo es el mismo en las dos plataformas:
 *  - [abrir] da un fichero que leer; cuando se ha terminado con él se llama a
 *    [terminar], que en iOS borra la copia que hizo el selector.
 *  - [guardar] da un fichero donde escribir; cuando está escrito se llama a
 *    [terminar], que en iOS lo ofrece al usuario (Archivos, iCloud, AirDrop…)
 *    y borra el temporal después. En un PC ya está donde el usuario lo puso.
 */
expect object Ficheros {
    fun abrir(titulo: String, alElegir: (Fichero?) -> Unit)
    fun guardar(titulo: String, sugerido: String, alElegir: (Fichero?) -> Unit)
    fun terminar(fichero: Fichero)

    /**
     * Una carpeta para la copia de seguridad (docs/diseno-copia-periodica.md
     * §4.1). Devuelve el **testigo** con el que `carpetaDeCopia` la vuelve a
     * abrir (la ruta en un PC, el marcador de seguridad en el iPhone) y un
     * nombre legible; null si se cancelo.
     */
    fun elegirCarpeta(titulo: String, alElegir: (testigo: String?, nombre: String?) -> Unit)
}

/** Si esto corre en un teléfono (iPhone): cambia textos que hablan de «este ordenador», no el diseño. */
expect val enTelefono: Boolean

/**
 * «Ver una demostración» en la pantalla de entrada (09-10-2026): solo en las
 * compilaciones de Apple, que es donde la revisión de la App Store lo exige
 * (pauta 2.1(a): un modo de demostración con contenido en todas las
 * pantallas). Windows y Linux no lo enseñan.
 */
expect val demoDisponible: Boolean

/**
 * «Donar» en los ajustes (19-10-2026). Apple solo admite donaciones fuera de
 * su compra integrada a entidades sin ánimo de lucro aprobadas (pautas 3.1.1
 * y 3.2.1), y la macOS 1.11.2 fue rechazada por esta pantalla. Pasar las
 * donaciones por Apple le daría a Apple la lista de donantes, que es justo lo
 * que la pantalla explica que no se quiere crear; así que en las copias de
 * las tiendas de Apple la pantalla no existe: nunca en el iPhone, y en macOS
 * solo cuando el paquete es el de la Mac App Store. El zip de la web, Windows,
 * Linux y Android siguen igual.
 */
expect val donarDisponible: Boolean

/** El idioma del sistema («es», «en»…), para el contenido de la demostración. */
expect fun idiomaDelSistema(): String

/** Los textos de los avisos, ya traducidos (salen de los recursos, en el hilo que pinta). */
data class TextosAviso(
    val titulo: String,
    val mensajeNuevo: String,
    val mencion: String,
    val recordatorio: String,
    val contactoNuevo: String,
    /** «Tienes un recordatorio»: lo unico que dice un aviso programado con la app cerrada. */
    val recordatorioGenerico: String = "",
)

/**
 * Avisos fuera de la ventana: la bandeja del sistema en un PC; notificaciones
 * locales en iOS. [sonido] es el aviso corto de dentro de la app (el mismo
 * `.wav` que Android), que suena si la preferencia lo pide.
 */
expect object Avisos {
    fun conectar(servicios: ServiciosEscritorio, textos: TextosAviso, sonido: ByteArray?)

    /**
     * Quita lo que se le haya dejado programado al sistema: el borrado total y
     * el PIN de panico no dejan nada que diga que hubo una agenda
     * (docs/diseno-calendario-notas.md §10.2). En un PC no hay nada que quitar.
     */
    fun olvidar()
}

/** Avisa cuando la app se va al fondo y cuando vuelve (para el bloqueo con PIN). En un PC no pasa nada. */
expect fun observarCicloDeVida(alSalir: () -> Unit, alVolver: () -> Unit)

/** La hoja de compartir del sistema con un texto; en un PC, al portapapeles. */
expect fun compartirTexto(texto: String)

/** Abre una direccion web en el navegador del sistema. */
expect fun abrirEnlace(url: String): Boolean

/**
 * Tope de pixeles de una imagen que se decodifica para pintar: 1024x1024. La
 * foto de perfil de la casa son 256x256 (`diseno-foto-perfil.md`), asi que
 * sobra margen, y corta en seco una imagen que declare dimensiones absurdas
 * para que al expandirse se coma la memoria: 12 KB de JPEG pueden declarar
 * 20000x20000, que son 1,6 GB de raster.
 */
internal const val TOPE_PIXELES = 1_048_576L

/** Una imagen codificada (JPEG, PNG…) a bitmap, con el tope de [TOPE_PIXELES]; null si no se puede. */
expect fun decodificarImagen(bytes: ByteArray): ImageBitmap?

/** El codigo QR de [texto], de [lado] pixeles, o null si no cabe. */
expect fun pintarQr(texto: String, lado: Int): ImageBitmap?

/** El filtro de registros de arti pedido al arrancar (vacio = ninguno). */
expect fun filtroDeLogTor(): String

/** Por que se dibuja como se dibuja (solo tiene sentido en un PC; ver `Dibujo`). */
enum class MotivoDibujo { ACELERADO, DE_FUERA, PEDIDO, MAQUINA_VIRTUAL }

/** El interruptor de dibujo por software de Ajustes. En iOS no existe: [disponible] es falso. */
expect object AjustesDibujo {
    val disponible: Boolean
    val motivo: MotivoDibujo
    fun pedido(): Boolean
    fun pedir(software: Boolean)
}

/** Un dia del calendario local, para agrupar mensajes y decir «hoy» o «ayer». */
data class DiaLocal(val anio: Int, val mes: Int, val dia: Int)

/** El dia local de un instante en segundos Unix. */
expect fun diaDe(segundos: Double): DiaLocal

expect fun diaDeHoy(): DiaLocal

expect fun diaDeAyer(): DiaLocal

/** «d MMM yyyy» en el idioma del sistema. */
expect fun formatearDia(dia: DiaLocal): String

/** «d MMM yyyy, HH:mm» (la «Última copia» de Android, `CopiaUi.kt` fechaYHora; O63). */
expect fun formatearDiaYHora(segundos: Double): String

/**
 * La hora de un instante, para el estado «programado»: lo que importa ahi es
 * **cuando saldra**, no cuando se escribio. «d MMM HH:mm», o null si no hay.
 */
expect fun horaDe(segundos: Double?): String?

/** Hoy a las [hora] en punto, hora local, en segundos Unix (programar un envio). */
expect fun hoyALas(hora: Int): Double

/** Manana a las [hora] en punto, hora local, en segundos Unix. */
expect fun mananaALas(hora: Int): Double

/** Manana a las 9:00, hora local, en segundos Unix (el recordatorio «manana»). */
fun manana9(): Double = mananaALas(9)

/** La camara para hacer una foto y enviarla; en el PC la webcam, en iOS la del telefono. */
@Composable
expect fun DialogoCamara(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    soportaUnaVez: Boolean,
    nombre: String,
    alCerrar: () -> Unit,
)

/**
 * El lector de QR: camara, fichero o portapapeles en el PC; la camara en iOS.
 * [pista] va entre el visor y los botones de fichero y portapapeles (O80).
 */
@Composable
expect fun VisorQr(alLeer: (String) -> Unit, pista: (@Composable () -> Unit)? = null)

/** Por donde llegaron los puentes de moat: por dentro de Tor (el observador local no lo ve) o directo. */
enum class ViaMoat { TOR, DIRECTO }

class ResultadoMoat(val lineas: List<String>, val via: ViaMoat)

/**
 * Pide puentes al Tor Project (moat), primero por Tor y si no directo. Solo
 * cuando la persona pulsa el boton (`privchat-puentes-sin-automatico`). En
 * iOS devuelve null: moat reparte obfs4, que sin lyrebird no sirve de nada.
 */
expect fun pedirPuentesMoat(tor: es.secureaudit.p2pmsg.transport.TorTransport): ResultadoMoat?

/** Anade a [actuales] las lineas [nuevas] que no estuvieran ya, normalizadas. */
expect fun ampliarPuentes(actuales: String, nuevas: List<String>): String

/** Un texto de emojis (reacciones): en iOS lo pinta el sistema, porque Skia no encuentra la fuente de emojis. */
@Composable
expect fun TextoEmoji(texto: String, tamano: androidx.compose.ui.unit.TextUnit, modifier: Modifier = Modifier)

/** `yyyyMMdd-HHmmss` en la hora local: el nombre de una nota de voz, como en Android. */
expect fun marcaDeTiempoLocal(): String

/**
 * Micro y altavoz para una llamada (docs/diseno-videollamadas.md §15.4), o null
 * si esta plataforma aún no los tiene (entonces no se ofrece llamar ni se
 * anuncia que se reciben llamadas). En el PC, `MediosLlamadaJvm`.
 */
expect fun mediosDeLlamada(): (() -> es.secureaudit.privchat.llamada.MediosLlamada)?

/**
 * Si el micro de esta plataforma cancela el eco del altavoz. El iPhone, sí
 * (el procesado de voz del sistema); el PC, no: en una sala entra con el micro
 * cerrado y «mantener para hablar» (docs/diseno-llamadas-grupo-y-directos.md §5.5).
 */
expect fun cancelaElEco(): Boolean

/**
 * Si este aparato tiene micrófono. Sin él se llama igual (se manda silencio) y
 * el botón del micro de la llamada sale tachado y sin poder pulsarse.
 */
expect fun hayMicrofono(): Boolean

/**
 * Los aparatos de las llamadas que se pueden elegir (Ajustes → Privacidad →
 * Llamadas): en el PC puede haber varios micrófonos, altavoces y cámaras. Lo
 * elegido se guarda en `Preferencias` por su nombre y se copia aquí al arrancar
 * y al cambiarlo; null = el del sistema. En el iPhone no se elige ([disponible]
 * es false): el sistema decide, como en cualquier llamada del teléfono.
 */
expect object DispositivosLlamada {
    val disponible: Boolean
    fun microfonos(): List<String>
    fun altavoces(): List<String>
    fun camaras(): List<String>
    var microfono: String?
    var altavoz: String?
    var camara: String?
}

/**
 * Cámara y pantalla de vídeo para una videollamada (§15.7), o null si esta
 * plataforma aún no las tiene (entonces se contesta solo con voz). En el PC,
 * `MediosVideoJvm` con el H.264 del sistema.
 */
expect fun mediosDeVideo(): (() -> VideoPc)?

/** Los medios de vídeo vistos desde la pantalla: la imagen del otro y la propia. */
interface VideoPc : es.secureaudit.privchat.llamada.MediosVideo {
    val remota: kotlinx.coroutines.flow.StateFlow<androidx.compose.ui.graphics.ImageBitmap?>
    val propia: kotlinx.coroutines.flow.StateFlow<androidx.compose.ui.graphics.ImageBitmap?>

    /** Si hay delantera y trasera que alternar («Girar cámara», como en Android): el iPhone. */
    val puedeCambiarCamara: Boolean get() = false

    /** Delantera ↔ trasera sin cortar la llamada; el otro recibe un clave nuevo. */
    fun cambiarCamara() {}
}

/** Una imagen ya enderezada, en píxeles ARGB (`0xAARRGGBB`), fila a fila. */
class ImagenArgb(val ancho: Int, val alto: Int, val argb: IntArray)

/**
 * RGBA de [ancho]×[alto] (desde [desde] en [rgba]) girado [giro] grados en el
 * sentido de las agujas del reloj: el giro que viaja con cada fotograma es lo
 * que hay que girar la imagen para enderezarla (el `rotationDegrees` de la
 * cámara de Android; §15.7). Sin esto, un teléfono en vertical se veía tumbado.
 */
fun argbEnderezado(rgba: ByteArray, desde: Int, ancho: Int, alto: Int, giro: Int): ImagenArgb {
    val g = ((giro % 360) + 360) % 360
    val (w, h) = if (g == 90 || g == 270) alto to ancho else ancho to alto
    val px = IntArray(w * h)
    var o = desde
    for (y in 0 until alto) for (x in 0 until ancho) {
        val c = (0xff shl 24) or ((rgba[o].toInt() and 0xff) shl 16) or ((rgba[o + 1].toInt() and 0xff) shl 8) or (rgba[o + 2].toInt() and 0xff)
        o += 4
        val (nx, ny) = when (g) {
            90 -> (alto - 1 - y) to x
            180 -> (ancho - 1 - x) to (alto - 1 - y)
            270 -> y to (ancho - 1 - x)
            else -> x to y
        }
        px[ny * w + nx] = c
    }
    return ImagenArgb(w, h, px)
}

/** [e] en espejo: izquierda ↔ derecha. */
fun espejoHorizontal(e: ImagenArgb): ImagenArgb {
    val px = IntArray(e.argb.size)
    for (y in 0 until e.alto) for (x in 0 until e.ancho) px[y * e.ancho + x] = e.argb[y * e.ancho + (e.ancho - 1 - x)]
    return ImagenArgb(e.ancho, e.alto, px)
}

/**
 * La orientación de la cámara del iPhone (O314, 29-11-2026): **una sola cuenta** para lo que se manda y para lo que uno
 * se ve a sí mismo.
 *
 * `AVCaptureVideoDataOutput` da las dos cámaras en la misma postura apaisada del sensor: con el teléfono de pie, las dos
 * se enderezan girando **90°** en el sentido de las agujas. Se mandaba 270° con la delantera —el `rotationDegrees` de la
 * delantera en Android, copiado: en Android el sensor delantero va montado de otra forma—, y el otro la veía **cabeza
 * abajo**. Quien la usaba se veía bien porque su vista propia hacía el espejo sobre la imagen apaisada (cambiando
 * izquierda por derecha ANTES de girar), y ese espejo, girado 270°, es un espejo de verdad de la imagen derecha: los
 * dos errores se anulaban solo en su pantalla.
 *
 * Ahora lo que se manda es lo que da la cámara con [giro] (90 las dos), y la vista propia es **eso mismo enderezado y,
 * con la delantera, en espejo**: lo que ve el otro es siempre lo que uno se ve, sin espejo. La vista propia queda igual
 * que antes, píxel a píxel (lo comprueba la prueba).
 */
object OrientacionCamaraIos {
    /** Lo que hay que girar, en el sentido de las agujas, lo que da la cámara para enderezarla con el teléfono de pie. */
    fun giro(@Suppress("UNUSED_PARAMETER") delantera: Boolean): Int = 90

    /** La vista propia de [rgba] (lo que da la cámara, sin girar): enderezada como la verá el otro y, con la delantera, en espejo. */
    fun propia(rgba: ByteArray, ancho: Int, alto: Int, delantera: Boolean): ImagenArgb {
        val derecha = argbEnderezado(rgba, 0, ancho, alto, giro(delantera))
        return if (delantera) espejoHorizontal(derecha) else derecha
    }
}

/**
 * Grabar una nota de voz. En el iPhone, AAC en ADTS a 16 kHz mono (Android
 * reconoce y reproduce `nota-voz-*.aac`); en un PC no hay: [disponible] es false.
 */
expect object Microfono {
    val disponible: Boolean
    suspend fun permiso(): Boolean
    /** [distorsion]: voz distorsionada (docs/diseno-panico-y-voz.md §4): el filtro entre el micro y el codec, en memoria. */
    fun empezar(distorsion: Boolean = false): Boolean
    fun milisegundos(): Int
    /** Para y devuelve los bytes grabados (y borra el temporal); null si no hubo grabacion. */
    fun parar(): ByteArray?
    fun cancelar()

    /**
     * Grabar una nota de voz **Codec2** para la malla (docs/diseno-codec2-voip.md
     * §2): misma captura de PCM, pero codificada con Codec2 (1300) en vez de
     * Opus. [codec2Disponible] es false donde no haya biblioteca nativa.
     * [empezarCodec2] arranca; [pararCodec2] devuelve las **tramas** Codec2
     * (modo 1300, duración por [milisegundos]), o null. Comparte [cancelar].
     */
    val codec2Disponible: Boolean
    fun empezarCodec2(distorsion: Boolean = false): Boolean
    fun pararCodec2(): ByteArray?
}

/**
 * Reproducir una nota de voz o un audio ([extensiones]): Ogg Opus decodificado,
 * Codec2 de la malla y, donde el sistema los abre, AAC, m4a, mp3, wav... Una a
 * la vez, a 1x, 1,5x o 2x sin cambiar el tono ([ponerVelocidad]).
 */
expect object Altavoz {
    val disponible: Boolean
    /** Prepara estos bytes para sonar; false si no se entienden. Bloquea (decodifica): fuera del hilo que pinta. */
    fun cargar(bytes: ByteArray): Boolean
    /**
     * Prepara una nota de voz **Codec2** recibida por la malla: el contenido
     * del adjunto `.c2` (el cuerpo `PCV2`). Decodifica con Codec2 a PCM y queda
     * lista para sonar como cualquier nota. false si no es una nota válida o no
     * hay biblioteca nativa (docs/diseno-codec2-voip.md §2).
     */
    fun cargarCodec2(cuerpoPcv2: ByteArray): Boolean
    /**
     * Una nota Ogg Opus como la pide el transcriptor (docs/diseno-traduccion-chats.md
     * §9.1): PCM mono a 16 kHz en [-1, 1]. No toca lo que esté sonando. Null si
     * no es Ogg Opus o no se pudo descodificar. Bloquea.
     */
    fun aPcm16k(bytes: ByteArray): FloatArray?
    /**
     * Prepara PCM ya en memoria (mono, en [-1, 1]) para sonar como cualquier
     * nota: la voz sintética de «Escuchar la traducción»
     * (docs/diseno-traduccion-chats.md §4.3). Nada toca el disco.
     */
    fun cargarPcm(pcm: FloatArray, frecuencia: Int): Boolean
    fun reanudar()
    fun pausar()
    fun sonando(): Boolean
    /** Posicion y duracion en el tiempo de la NOTA (no del reloj): a 2x, una nota de 10 s sigue durando 10 s. */
    fun posicionMs(): Int
    fun duracionMs(): Int

    /**
     * Extensiones (en minusculas, sin punto) de los audios que esta plataforma
     * sabe reproducir; el resto de audios se quedan como fichero (O72).
     */
    val extensiones: Set<String>

    /** Si se puede cambiar la velocidad (1x/1,5x/2x) sin cambiar el tono. */
    val velocidadDisponible: Boolean

    /**
     * Cambia la velocidad (1x, 1,5x o 2x) sin cambiar el tono. Se aplica a la
     * nota cargada, si la hay, conservando la posicion y si sonaba o no, y se
     * hereda en las siguientes. false si no se pudo (la nota sigue a 1x). Puede
     * bloquear (el PC estira el PCM): fuera del hilo que pinta.
     */
    fun ponerVelocidad(v: Float): Boolean
}

/**
 * Un archivo grande se envia a trozos durante minutos u horas y el motor lo
 * va leyendo de su origen. En el iPhone el selector da una copia temporal que
 * se borraria al terminar el gesto: aqui se muda a una carpeta del perfil
 * (protegida y fuera de copias) y se devuelve la ruta nueva. En un PC el
 * origen es el propio fichero del usuario y se devuelve tal cual.
 */
expect fun conservarParaEnvio(f: Fichero): Fichero

/** Borra las copias de [conservarParaEnvio] que ya no usa ninguna transferencia. En un PC no hay nada. */
expect fun limpiarSalientes(servicios: ServiciosEscritorio)

/**
 * Una foto recibida a un bitmap de, como mucho, [ladoMax] de lado, sin
 * expandir la imagen entera: se reduce al leerla. Lo que viene del otro
 * extremo puede declarar dimensiones absurdas; por encima de cien
 * megapixeles ni se intenta. null si no se puede.
 */
expect fun decodificarImagenAcotada(bytes: ByteArray, ladoMax: Int): ImageBitmap?

/**
 * «Foto de la galeria» (Android: PickVisualMedia, solo imagenes). En el
 * iPhone, el selector de fotos del sistema, que no pide permiso a la
 * fototeca: la app solo ve la foto elegida. En un PC, el selector de ficheros.
 * Devuelve los bytes tal cual; quien llama los limpia con `Imagenes`.
 */
expect object SelectorFotos {
    fun elegir(titulo: String, alElegir: (ByteArray?) -> Unit)

    /**
     * §18.3 (O103, 15-11): varias fotos de una vez, como mucho [tope], en el
     * orden en que se eligieron. Lista vacía si se cancela. En el iPhone, el
     * selector del sistema con `selectionLimit`; en un PC, el de ficheros con
     * selección múltiple.
     */
    fun elegirVarias(titulo: String, tope: Int, alElegir: (List<ByteArray>) -> Unit)
}

/** Si esta plataforma graba videomensajes (el iPhone; un PC no). */
expect val grabarVideoDisponible: Boolean

/**
 * «Publicar solo con Wi-Fi» de las historias (O1 de docs/diseno-apariencia.md):
 * si esta plataforma sabe decir si la red de ahora es de pago. En el iPhone sí
 * (`NWPathMonitor`: cara o limitada, como `isActiveNetworkMetered` de Android);
 * en el PC no se publican historias.
 */
expect val redMedidaDisponible: Boolean

/** Le dice al motor quién contesta a «¿la red de ahora es de pago?» (`ChatEngine.redMedida`). */
expect fun vigilarRedMedida(servicios: ServiciosEscritorio)

/**
 * Grabar un videomensaje, a pantalla completa (Android: GrabarVideoScreen).
 * [alVideo] recibe el MP4 entero. Los limites son los del videomensaje por
 * defecto; una historia (2.9.0) pasa los suyos ([es.secureaudit.p2pmsg.protocol.Reels]:
 * 15 s y un fichero que cabe en un fragmento) y abre con la camara frontal.
 */
@Composable
expect fun PantallaGrabarVideo(
    alVideo: (ByteArray) -> Unit,
    alCancelar: () -> Unit,
    limiteMs: Long = VIDEO_LIMITE_MS,
    limiteBytes: Long = VIDEO_LIMITE_BYTES,
    frontalInicial: Boolean = false,
)

/** Si esta plataforma reproduce videos dentro de la app (el iPhone; un PC todavia no). */
expect val reproducirVideoDisponible: Boolean

/** Reproduce un video desde memoria, sin escribirlo en claro. false si no se pudo. */
expect fun reproducirVideo(bytes: ByteArray, nombre: String): Boolean

/** El primer fotograma de un video, para la burbuja; null si no se puede. */
expect fun fotogramaDeVideo(bytes: ByteArray, nombre: String): ImageBitmap?

/**
 * Historias (2.9.0, docs/diseno-reels.md §10): los clips de un autor
 * seguidos, como el visor de Android; (bytes, nombre) por clip, desde
 * memoria. false si esta plataforma no reproduce o la lista esta vacia.
 */
expect fun reproducirSecuencia(clips: List<Pair<ByteArray, String>>): Boolean

/**
 * Escáner de documentos (docs/diseno-escaner-pdf.md): si hay un escáner con
 * cámara del sistema. En el iPhone, el de VisionKit (el mismo que Notas, que
 * trabaja en el teléfono y no sale a la red); en un PC no hay, y lo que se
 * ofrece es el «PDF de imágenes».
 */
expect val escanerConCamara: Boolean

/**
 * Abre el escáner del sistema. [alPaginas] recibe, en el hilo que pinta, los
 * JPEG de las páginas ya recortadas y enderezadas, o null si se canceló.
 */
expect fun abrirEscanerSistema(alPaginas: (List<ByteArray>?) -> Unit)

/**
 * Elegir varias imágenes de una vez. Cada elemento se lee cuando se va a usar
 * (300 fotos no tienen por qué estar a la vez en memoria). Lista vacía si se
 * canceló.
 */
expect fun elegirImagenes(titulo: String, alElegir: (List<() -> ByteArray?>) -> Unit)

/**
 * Si el sistema pide menos movimiento (fase 3 de docs/diseno-apariencia.md):
 * en el iPhone, Accesibilidad → Movimiento → «Reducir movimiento». En el PC
 * Compose no lo sabe leer: falso, y queda el ajuste de Apariencia.
 */
expect fun sistemaPideMenosMovimiento(): Boolean

/**
 * O99 (docs/diseno-apariencia.md §17): los fotogramas de un GIF o WebP
 * **animado**, con lo que dura cada uno en ms (Skia, igual en el PC y en el
 * iPhone). null si no es animado o no se puede descodificar. Se acota la
 * memoria: si hay demasiados fotogramas grandes, se salta alguno.
 */
expect fun fotogramasAnimados(bytes: ByteArray): List<Pair<ImageBitmap, Int>>?

/**
 * O99: si [bytes] es una imagen con transparencia (una pegatina del teclado),
 * la misma vuelta a codificar en PNG (sin metadatos) y acotada a [ladoMax];
 * null si no tiene transparencia o no es una imagen.
 */
expect fun pegatinaPng(bytes: ByteArray, ladoMax: Int): ByteArray?

/**
 * O99: la imagen que haya en el portapapeles (GIF, WebP o PNG en bytes), o
 * null. En el PC se mira al pulsar Ctrl+V (o Cmd+V) en el campo; en el
 * iPhone, al tocar «Pegar imagen».
 */
expect fun imagenPegable(): ByteArray?

/**
 * O99: si el portapapeles tiene una imagen, sin leerla (en el iPhone, leerla
 * pide permiso; mirar si hay no). En el PC siempre false: allí basta Ctrl+V.
 */
expect fun hayImagenPegable(): Boolean

/**
 * O99 (fallo 126, 14-11): el panel de emojis de Windows (Win+.) no deja el GIF
 * en el portapapeles: deja un mapa de bits QUIETO (el primer fotograma) y un
 * HTML con la dirección del GIF en GIPHY. Esto devuelve esa dirección, solo si
 * es de un servicio de GIF conocido (GIPHY, Tenor), o null. Se descarga por
 * Tor (`descargarGifPorTor`), nunca por la red directa. En el iPhone, null.
 */
expect fun gifWebDelPortapapeles(): String?

/** O99 (15-11): el sistema tiene su propio panel de GIF (Windows: Win+.). Se dice en el panel de expresiones. */
expect val panelGifDelSistema: Boolean

/**
 * El color del icono (Ajustes → Apariencia, 19-11-2026). En el PC, el de la
 * ventana y la barra de tareas (y el Dock en el Mac) mientras está abierta:
 * el acceso directo instalado y el Finder conservan el verde. En el iPhone,
 * un icono alternativo del sistema (`setAlternateIconName`), que en cada
 * cambio avisa con una alerta suya.
 */
expect val iconoAppDisponible: Boolean

/** Pone el icono en [color]. No hace nada si ya lo está (en el iPhone, sin alerta). Volver a llamarlo con el mismo color reintenta. */
expect fun aplicarIconoApp(color: es.secureaudit.privchat.apariencia.Acento)

/**
 * Las carpetas temporales del sistema que son **solo** de la app, para
 * «Vaciar temporales» de Almacenamiento: en el iPhone, su `tmp` (donde el
 * selector deja las copias); en un PC ninguna, porque la temporal es de todos.
 */
expect fun temporalesDelSistema(): List<Fichero>

/**
 * Lo que llega de fuera al soltar sobre «Mis notas» (docs/diseno-diario-notas.md
 * §5.5): archivos y, si no los hay, texto. Los directorios no cuentan.
 */
class Soltado(val ficheros: List<es.secureaudit.p2pmsg.comun.Fichero>, val texto: String?)

/** Tope de elementos de una vez, el mismo que al compartir en Android (§5.1). */
const val MAX_SOLTADOS = 20

/**
 * Hace de [this] un destino donde soltar archivos o texto arrastrados desde
 * otra aplicación. [alEncima] dice si hay algo encima, para pintarlo. Donde
 * no hay arrastre desde fuera (el iPhone) no hace nada.
 */
expect fun androidx.compose.ui.Modifier.zonaDeSoltar(
    activa: Boolean,
    alEncima: (Boolean) -> Unit,
    alSoltar: (Soltado) -> Unit,
): androidx.compose.ui.Modifier

/** Los archivos copiados en el portapapeles (Ctrl+C en el explorador); vacío si no hay. */
expect fun ficherosPegables(): List<es.secureaudit.p2pmsg.comun.Fichero>
