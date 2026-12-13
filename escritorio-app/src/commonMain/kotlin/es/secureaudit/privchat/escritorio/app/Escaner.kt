@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.escaner.Bordes
import es.secureaudit.p2pmsg.escaner.Cuadrilatero
import es.secureaudit.p2pmsg.escaner.EscanerPdf
import es.secureaudit.p2pmsg.escaner.Estabilidad
import es.secureaudit.p2pmsg.escaner.FiltroEscaner
import es.secureaudit.p2pmsg.escaner.OrigenesEscaner
import es.secureaudit.p2pmsg.escaner.PaginasEscaneadas
import es.secureaudit.p2pmsg.escaner.Perspectiva
import es.secureaudit.p2pmsg.escaner.Punto
import es.secureaudit.p2pmsg.escaner.Raster
import es.secureaudit.privchat.escritorio.CodecEscaner
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_anadir
import es.secureaudit.privchat.escritorio.app.recursos.escaner_anadir_imagenes
import es.secureaudit.privchat.escritorio.app.recursos.escaner_antes
import es.secureaudit.privchat.escritorio.app.recursos.escaner_auto
import es.secureaudit.privchat.escritorio.app.recursos.escaner_buscando
import es.secureaudit.privchat.escritorio.app.recursos.escaner_descartar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_descartar_texto
import es.secureaudit.privchat.escritorio.app.recursos.escaner_descartar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.escaner_despues
import es.secureaudit.privchat.escritorio.app.recursos.escaner_disparar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_enviar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_fallo
import es.secureaudit.privchat.escritorio.app.recursos.escaner_filtro_color
import es.secureaudit.privchat.escritorio.app.recursos.escaner_filtro_documento
import es.secureaudit.privchat.escritorio.app.recursos.escaner_filtro_grises
import es.secureaudit.privchat.escritorio.app.recursos.escaner_girar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_ilegible
import es.secureaudit.privchat.escritorio.app.recursos.escaner_linterna
import es.secureaudit.privchat.escritorio.app.recursos.escaner_menu
import es.secureaudit.privchat.escritorio.app.recursos.escaner_menu_pc
import es.secureaudit.privchat.escritorio.app.recursos.escaner_nombre
import es.secureaudit.privchat.escritorio.app.recursos.escaner_nombre_defecto
import es.secureaudit.privchat.escritorio.app.recursos.escaner_pagina
import es.secureaudit.privchat.escritorio.app.recursos.escaner_paginas
import es.secureaudit.privchat.escritorio.app.recursos.escaner_preparando
import es.secureaudit.privchat.escritorio.app.recursos.escaner_privado
import es.secureaudit.privchat.escritorio.app.recursos.escaner_quieto
import es.secureaudit.privchat.escritorio.app.recursos.escaner_quitar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_recortar_pista
import es.secureaudit.privchat.escritorio.app.recursos.escaner_recortar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.escaner_repetir
import es.secureaudit.privchat.escritorio.app.recursos.escaner_saltar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_seguir
import es.secureaudit.privchat.escritorio.app.recursos.escaner_sin_paginas
import es.secureaudit.privchat.escritorio.app.recursos.escaner_todo
import es.secureaudit.privchat.escritorio.app.recursos.escaner_tope
import es.secureaudit.privchat.escritorio.app.recursos.escaner_usar
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.ic_borrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_camara
import es.secureaudit.privchat.escritorio.app.recursos.ic_cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_galeria
import es.secureaudit.privchat.escritorio.app.recursos.ic_girar
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.volver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import kotlin.math.hypot
import kotlin.time.TimeSource

/*
 * El escáner de documentos del escritorio y del iPhone
 * (docs/diseno-escaner-pdf.md §6 y §7): unas páginas que se juntan en un PDF
 * y se mandan como un archivo más.
 *
 *  - En el iPhone, como en Android (`EscanerScreen.kt`, decisión del usuario
 *    del 13-11, O65): la cámara propia con la hoja resaltada en vivo, el
 *    disparo automático cuando está quieta, la linterna y el disparador; luego
 *    el recorte (esquinas arrastrables) y las páginas. La cámara de verdad
 *    (AVFoundation y Vision) está en `CamaraEscanerIos.kt`; la pantalla, aquí.
 *  - En el PC (y desde «Añadir imágenes») salen de fotos ya hechas: cada una
 *    pasa por el mismo recorte, con la hoja detectada sola, y se endereza con
 *    el código común de `:nucleo`.
 *
 * Las páginas se guardan cifradas con una clave que solo vive en memoria
 * (`PaginasEscaneadas`) y se borran al enviar o al descartar. El filtro y el
 * giro se aplican al final, al armar el PDF.
 */

/** El lado mayor de la vista del recorte: cabe en el tope de [decodificarImagen]. */
private const val LADO_VISTA_RECORTE = 960

/** El verde de «la hoja está quieta» (el mismo que Android). */
private val VERDE_QUIETA = Color(0xFF4CAF50)

/** Una página en la lista, con su giro (en cuartos de vuelta). */
private class PaginaEnLista(val pagina: PaginasEscaneadas.Pagina, val giro: Int)

/** Una foto esperando a que se ajusten sus esquinas; [deCamara] dice adónde se vuelve después. */
private class Recorte(val original: Raster, val vista: ImageBitmap, val detectado: Cuadrilatero?, val deCamara: Boolean)

// ------------------------------------------------- la cámara de cada plataforma

/** Lo que la cámara del escáner dice de sí misma. */
internal enum class EstadoCamaraEscaner { LISTA, SIN_PERMISO, FALLO }

/** Los mandos de la cámara del escáner que necesita la pantalla común. */
internal interface MandoCamaraEscaner {
    /** Si la cámara tiene linterna (los iPad sin flash no). */
    val hayLinterna: Boolean

    fun linterna(encendida: Boolean)

    /**
     * Hace una foto. [alTener] recibe, en el hilo que pinta, el JPEG (null si
     * no salió) y la hoja encontrada en la foto entera, ya derecha (o null).
     */
    fun disparar(alTener: (jpeg: ByteArray?, hoja: Cuadrilatero?) -> Unit)
}

/**
 * La vista previa de la cámara trasera, encajada sin recortar en [modifier]
 * (como el `FIT_CENTER` de Android), con la hoja buscada unas cinco veces por
 * segundo. Pide el permiso si hace falta. [alEstado] dice si está lista (con
 * sus mandos) o por qué no; [alFotograma] da, en el hilo que pinta, la hoja
 * vista (o null) y la proporción ancho/alto de la imagen tal como se ve.
 * Solo el iPhone tiene una de verdad; en el PC no se llega a mostrar.
 */
@Composable
internal expect fun VistaCamaraEscaner(
    modifier: Modifier,
    alEstado: (EstadoCamaraEscaner, MandoCamaraEscaner?) -> Unit,
    alFotograma: (hoja: Cuadrilatero?, aspecto: Float) -> Unit,
)

// ---------------------------------------------------------------- el diálogo

/** Lo que dice la entrada del menú de adjuntar en esta plataforma. */
@Composable
fun textoMenuEscaner(): String =
    stringResource(if (escanerConCamara) Res.string.escaner_menu else Res.string.escaner_menu_pc)

@Composable
fun DialogoEscaner(servicios: ServiciosEscritorio, chatId: String, alCerrar: () -> Unit) {
    // El cierre lo decide el contenido (pregunta antes de tirar páginas);
    // aquí se le pasa la petición de salir por [salir].
    var salir by remember { mutableStateOf(0) }
    Dialog(
        onDismissRequest = { salir++ },
        // Pantalla entera en el iPhone: las barras del sistema las aparta
        // cada pantalla con `safeDrawing`, como el borde a borde de Android.
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false, usePlatformInsets = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(if (enTelefono) 0.dp else 24.dp),
            shape = RoundedCornerShape(if (enTelefono) 0.dp else 16.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            ContenidoEscaner(servicios, chatId, alCerrar, peticionSalir = salir)
        }
    }
}

/** La barra de arriba se aparta de la barra de estado y del recorte de la pantalla. */
@Composable
private fun insetsBarra(): WindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)

@Composable
private fun coloresBarra() = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

/**
 * Lo de dentro del diálogo. [inicial], solo para las pruebas: las imágenes
 * que daría el selector, sin abrirlo (en una prueba no hay a quién preguntar).
 */
@Composable
internal fun ContenidoEscaner(
    servicios: ServiciosEscritorio,
    chatId: String,
    alCerrar: () -> Unit,
    peticionSalir: Int = 0,
    inicial: List<() -> ByteArray?>? = null,
) {
    val ambito = rememberCoroutineScope()
    val paginas = remember {
        PaginasEscaneadas.limpiarRestos(servicios.carpetaEscaner)
        PaginasEscaneadas(Fichero(servicios.carpetaEscaner, "actual"))
    }
    val lista = remember { mutableStateListOf<PaginaEnLista>() }
    val pendientes = remember { mutableStateListOf<() -> ByteArray?>() }
    var recorte by remember { mutableStateOf<Recorte?>(null) }
    // Con cámara (el iPhone) se empieza por ella, como en Android; en el PC, por el selector.
    var enCamara by remember { mutableStateOf(escanerConCamara && inicial == null) }
    var cuadro by remember { mutableStateOf(Cuadrilatero.marco()) }
    var cargando by remember { mutableStateOf(false) }
    var enderezando by remember { mutableStateOf(false) }
    var filtro by remember { mutableStateOf(EscanerPdf.FILTRO_POR_DEFECTO) }
    val porDefecto = stringResource(Res.string.escaner_nombre_defecto, fechaParaNombre())
    var nombre by remember { mutableStateOf(porDefecto) }
    var preparando by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }
    var confirmarSalida by remember { mutableStateOf(false) }
    val textoTope = stringResource(Res.string.escaner_tope, EscanerPdf.MAX_PAGINAS)
    val textoIlegible = stringResource(Res.string.escaner_ilegible)
    val textoFallo = stringResource(Res.string.escaner_fallo)
    val tituloAbrir = stringResource(Res.string.escaner_anadir_imagenes)

    // Al cerrar, pase lo que pase, no queda nada en disco.
    DisposableEffect(Unit) { onDispose { runCatching { paginas.cerrar() } } }

    fun hueco(): Int = EscanerPdf.MAX_PAGINAS - lista.size - pendientes.size - (if (recorte != null) 1 else 0)

    fun anadirParaRecortar(lectores: List<() -> ByteArray?>) {
        val caben = lectores.take(maxOf(0, hueco()))
        if (caben.size < lectores.size) aviso = textoTope
        pendientes.addAll(caben)
    }

    fun anadirImagenes() = elegirImagenes(tituloAbrir) { lectores ->
        anadirParaRecortar(lectores)
        // En el PC el selector es la puerta: cancelarlo sin nada hecho cierra.
        // Con cámara se vuelve adonde se estaba, como en Android.
        if (!escanerConCamara && lista.isEmpty() && lectores.isEmpty()) alCerrar()
    }

    // Una foto de la cámara pasa al recorte con la hoja que se encontró.
    fun alFotoDeCamara(jpeg: ByteArray, enFoto: Cuadrilatero?, vivo: Cuadrilatero?) {
        cargando = true
        ambito.launch {
            val listo = withContext(Dispatchers.Default) {
                runCatching { prepararRecorte(jpeg, enFoto, vivo, deCamara = true) }.getOrNull()
            }
            cargando = false
            if (listo != null) {
                cuadro = listo.detectado ?: Cuadrilatero.marco()
                recorte = listo
            }
        }
    }

    // Lo primero, lo que la persona venía a hacer: la cámara o el selector.
    LaunchedEffect(Unit) {
        when {
            inicial != null -> anadirParaRecortar(inicial)
            !escanerConCamara -> anadirImagenes()
        }
    }

    // La siguiente foto pendiente pasa al recorte: se lee, se busca la hoja y
    // se prepara una vista pequeña para la pantalla. Un solo bucle, que
    // atiende de una en una mientras no haya un recorte delante ni una hoja
    // enderezándose; las claves de un LaunchedEffect no sirven aquí porque
    // el propio trabajo las cambiaría y lo cancelaría a medias.
    LaunchedEffect(Unit) {
        snapshotFlow { pendientes.isNotEmpty() && recorte == null && !enderezando }
            .collect { toca ->
                if (!toca) return@collect
                val lector = pendientes.removeAt(0)
                cargando = true
                val listo = withContext(Dispatchers.Default) {
                    runCatching {
                        val bytes = lector() ?: return@runCatching null
                        prepararRecorte(bytes, null, null, deCamara = false)
                    }.getOrNull()
                }
                cargando = false
                if (listo == null) {
                    aviso = textoIlegible
                } else {
                    cuadro = listo.detectado ?: Cuadrilatero.marco()
                    recorte = listo
                }
            }
    }

    fun salir() {
        if (lista.isEmpty() && recorte == null) alCerrar() else confirmarSalida = true
    }

    // «Atrás» (Escape en el PC), como el BackHandler de Android.
    fun atras() {
        val r = recorte
        when {
            preparando != null -> Unit
            r != null -> {
                recorte = null
                enCamara = r.deCamara
            }
            enCamara && lista.isNotEmpty() -> enCamara = false
            else -> salir()
        }
    }

    LaunchedEffect(peticionSalir) { if (peticionSalir > 0) atras() }

    val r = recorte
    when {
        preparando != null -> Preparando(preparando!!)
        r != null -> PantallaRecorte(
            recorte = r,
            cuadro = cuadro,
            alCambiar = { cuadro = it },
            alRepetir = {
                recorte = null
                enCamara = r.deCamara
            },
            alUsar = {
                val q = cuadro
                enderezando = true
                recorte = null
                enCamara = r.deCamara && lista.size + 1 < EscanerPdf.MAX_PAGINAS
                ambito.launch {
                    withContext(Dispatchers.Default) {
                        runCatching {
                            val hoja = Perspectiva.enderezar(r.original, q, EscanerPdf.LADO_PAGINA)
                            paginas.anadir(CodecEscaner.codificar(hoja, 95))
                        }.getOrNull()
                    }?.let { lista.add(PaginaEnLista(it, 0)) }
                    enderezando = false
                }
            },
        )
        enCamara -> PantallaCamara(
            paginasHechas = lista.size + (if (enderezando) 1 else 0),
            ocupado = cargando,
            alFoto = ::alFotoDeCamara,
            alGaleria = ::anadirImagenes,
            alVerPaginas = { enCamara = false },
            alCancelar = { if (lista.isEmpty()) alCerrar() else enCamara = false },
        )
        else -> PantallaPaginas(
            paginas = paginas,
            lista = lista,
            trabajando = cargando || enderezando || pendientes.isNotEmpty(),
            filtro = filtro,
            alFiltro = { filtro = it },
            nombre = nombre,
            alNombre = { nombre = it },
            aviso = aviso,
            alAnadirCamara = if (escanerConCamara) ({ enCamara = true }) else null,
            alAnadirImagenes = ::anadirImagenes,
            alCerrar = ::salir,
            alEnviar = {
                val orden = lista.map { it.pagina to it.giro }
                val final = EscanerPdf.nombreLimpio(nombre, porDefecto)
                val f = filtro
                preparando = 0 to orden.size
                ambito.launch {
                    val ok = withContext(Dispatchers.Default) {
                        runCatching {
                            val doc = paginas.preparar(orden, f, CodecEscaner, final.removeSuffix(".pdf")) { hechas, total ->
                                preparando = hechas to total
                            }
                            OrigenesEscaner.enviar(servicios.engine, chatId, final, doc)
                            // Enviado: las páginas intermedias sobran ya, sin esperar a cerrar la pantalla.
                            paginas.cerrar()
                        }.isSuccess
                    }
                    preparando = null
                    if (ok) alCerrar() else aviso = textoFallo
                }
            },
        )
    }

    if (confirmarSalida) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { confirmarSalida = false },
            title = { Text(stringResource(Res.string.escaner_descartar_titulo)) },
            text = { Text(stringResource(Res.string.escaner_descartar_texto)) },
            confirmButton = {
                TextButton(onClick = { confirmarSalida = false; alCerrar() }) {
                    Text(stringResource(Res.string.escaner_descartar), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmarSalida = false }) { Text(stringResource(Res.string.escaner_seguir)) } },
        )
    }
}

/**
 * De la foto a lo que necesita el recorte: los píxeles (acotados a 4096 de
 * lado), la hoja (la que la cámara encontró en la foto entera, si no la que
 * se busca aquí y si no la que se vio en la vista previa) y una vista
 * reducida para la pantalla.
 */
private fun prepararRecorte(bytes: ByteArray, enFoto: Cuadrilatero?, vivo: Cuadrilatero?, deCamara: Boolean): Recorte? {
    val original = CodecEscaner.descodificar(bytes, EscanerPdf.LADO_FOTO) ?: return null
    val reducida = original.reducida(LADO_VISTA_RECORTE)
    val vista = decodificarImagen(CodecEscaner.codificar(reducida, 85)) ?: return null
    return Recorte(original, vista, enFoto ?: Bordes.detectar(reducida) ?: vivo, deCamara)
}

/** «2026-10-11 14.30» en la hora local, para el nombre propuesto. */
private fun fechaParaNombre(): String {
    val m = marcaDeTiempoLocal() // yyyyMMdd-HHmmss
    return if (m.length >= 13) "${m.substring(0, 4)}-${m.substring(4, 6)}-${m.substring(6, 8)} ${m.substring(9, 11)}.${m.substring(11, 13)}" else m
}

@Composable
private fun Preparando(progreso: Pair<Int, Int>) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator()
        Spacer(Modifier.height(16.dp))
        Text(
            stringResource(Res.string.escaner_preparando, minOf(progreso.first + 1, progreso.second), progreso.second),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }
}

// ------------------------------------------------------------- la cámara

/** La pantalla de la cámara, la de Android (`CamaraEscaner`) control a control. */
@Composable
private fun PantallaCamara(
    paginasHechas: Int,
    ocupado: Boolean,
    /** El JPEG, la hoja encontrada en la foto entera y la que se vio en la vista previa. */
    alFoto: (ByteArray, Cuadrilatero?, Cuadrilatero?) -> Unit,
    alGaleria: () -> Unit,
    alVerPaginas: () -> Unit,
    alCancelar: () -> Unit,
) {
    var estado by remember { mutableStateOf<EstadoCamaraEscaner?>(null) }
    var mando by remember { mutableStateOf<MandoCamaraEscaner?>(null) }
    /** La hoja detectada en el último fotograma analizado, ya en la orientación de la pantalla. */
    var vivo by remember { mutableStateOf<Cuadrilatero?>(null) }
    /** Ancho/alto del fotograma tal como se ve (para dibujar encima de la vista previa). */
    var aspecto by remember { mutableStateOf(3f / 4f) }
    var auto by remember { mutableStateOf(true) }
    var linterna by remember { mutableStateOf(false) }
    var capturando by remember { mutableStateOf(false) }
    var estable by remember { mutableStateOf(false) }
    /** Cuenta los fotogramas analizados: la hoja quieta da el mismo cuadrilátero y sin esto no se volvería a mirar. */
    var fotograma by remember { mutableStateOf(0L) }
    val reloj = remember { TimeSource.Monotonic.markNow() }

    val vivoActual by rememberUpdatedState(vivo)
    val alFotoActual by rememberUpdatedState(alFoto)
    val ocupadoActual by rememberUpdatedState(ocupado)
    fun disparar() {
        val m = mando ?: return
        if (capturando || ocupadoActual) return
        capturando = true
        val hoja = vivoActual
        m.disparar { jpeg, enFoto ->
            capturando = false
            if (jpeg != null) alFotoActual(jpeg, enFoto, hoja)
        }
    }

    // El disparo automático: con la hoja quieta un segundo (decisión 3).
    val estabilidad = remember { Estabilidad() }
    LaunchedEffect(fotograma, auto) {
        val listo = estabilidad.observar(vivo, reloj.elapsedNow().inWholeMilliseconds)
        estable = vivo != null && listo
        if (auto && listo && !capturando && !ocupado) {
            estabilidad.reiniciar()
            disparar()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = Color.Black,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.escaner_menu), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { TextButton(onClick = alCancelar) { Text(stringResource(Res.string.cancel)) } },
                actions = {
                    IconButton(onClick = alGaleria) {
                        IconoPc(Res.drawable.ic_galeria, stringResource(Res.string.escaner_anadir_imagenes), tamano = 22.dp, color = LocalContentColor.current)
                    }
                },
                windowInsets = insetsBarra(),
                colors = coloresBarra(),
            )
        },
    ) { relleno ->
        val e = estado
        if (e == EstadoCamaraEscaner.SIN_PERMISO || e == EstadoCamaraEscaner.FALLO) {
            Column(
                Modifier.padding(relleno).fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(stringResource(Res.string.qr_error_permiso), textAlign = TextAlign.Center)
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = alCancelar) { Text(stringResource(Res.string.volver)) }
            }
            return@Scaffold
        }
        Column(Modifier.padding(relleno).fillMaxSize()) {
            BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
                VistaCamaraEscaner(
                    modifier = Modifier.fillMaxSize(),
                    alEstado = { nuevo, m ->
                        estado = nuevo
                        mando = m
                    },
                    alFotograma = { q, a ->
                        vivo = q
                        fotograma++
                        if (a > 0f) aspecto = a
                    },
                )
                // La hoja, encima de la vista previa: donde la imagen queda
                // encajada (sin recortar) dentro del hueco.
                val acento = MaterialTheme.colorScheme.primary
                Canvas(Modifier.fillMaxSize()) {
                    val q = vivo ?: return@Canvas
                    val hueco = size.width / size.height
                    val (w, h) = if (aspecto > hueco) size.width to size.width / aspecto else size.height * aspecto to size.height
                    val x0 = (size.width - w) / 2
                    val y0 = (size.height - h) / 2
                    val esquinas = q.esquinas.map { Offset(x0 + it.x.toFloat() * w, y0 + it.y.toFloat() * h) }
                    val camino = Path().apply {
                        moveTo(esquinas[0].x, esquinas[0].y)
                        for (k in 1..3) lineTo(esquinas[k].x, esquinas[k].y)
                        close()
                    }
                    val color = if (estable) VERDE_QUIETA else acento
                    drawPath(camino, color.copy(alpha = 0.22f))
                    drawPath(camino, color, style = Stroke(width = 3.dp.toPx()))
                }
                Text(
                    stringResource(if (vivo == null) Res.string.escaner_buscando else Res.string.escaner_quieto),
                    color = Color.White,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 12.dp)
                        .background(Color(0x99000000), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                )
                if (ocupado || capturando) {
                    CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Color.Black).padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Izquierda: automático y linterna.
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    FilterChip(
                        selected = auto,
                        onClick = { auto = !auto },
                        label = { Text(stringResource(Res.string.escaner_auto), maxLines = 1, softWrap = false) },
                    )
                    if (mando?.hayLinterna == true) {
                        FilterChip(
                            selected = linterna,
                            onClick = {
                                linterna = !linterna
                                mando?.linterna(linterna)
                            },
                            label = { Text(stringResource(Res.string.escaner_linterna), maxLines = 1, softWrap = false) },
                        )
                    }
                }
                // El disparador, siempre a mano.
                FilledIconButton(
                    onClick = ::disparar,
                    enabled = !capturando && !ocupado && mando != null,
                    modifier = Modifier.size(72.dp),
                    shape = CircleShape,
                ) { IconoPc(Res.drawable.ic_camara, stringResource(Res.string.escaner_disparar), tamano = 30.dp, color = LocalContentColor.current) }
                // Derecha: las páginas hechas.
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    if (paginasHechas > 0) {
                        Button(onClick = alVerPaginas) {
                            Text(stringResource(Res.string.escaner_paginas, paginasHechas), maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------- el recorte

@Composable
private fun PantallaRecorte(
    recorte: Recorte,
    cuadro: Cuadrilatero,
    alCambiar: (Cuadrilatero) -> Unit,
    alRepetir: () -> Unit,
    alUsar: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.escaner_recortar_titulo), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                windowInsets = insetsBarra(),
                colors = coloresBarra(),
            )
        },
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize().padding(12.dp)) {
            Text(
                stringResource(Res.string.escaner_recortar_pista),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            EditorEsquinas(
                imagen = recorte.vista,
                cuadro = cuadro,
                alCambiar = alCambiar,
                modifier = Modifier.fillMaxWidth().weight(1f).background(Color.Black, RoundedCornerShape(12.dp)),
            )
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = alRepetir) {
                    Text(
                        stringResource(if (recorte.deCamara) Res.string.escaner_repetir else Res.string.escaner_saltar),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                TextButton(onClick = { alCambiar(Cuadrilatero.marco(0.0)) }) {
                    Text(stringResource(Res.string.escaner_todo), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Spacer(Modifier.weight(1f))
                Button(onClick = alUsar, enabled = cuadro.convexo()) {
                    Text(stringResource(Res.string.escaner_usar), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

/**
 * La foto con el cuadrilátero encima y una asa en cada esquina. Se arrastra
 * la esquina más cercana al dedo (o al ratón); las coordenadas se guardan
 * normalizadas, así que valen para la foto entera aunque aquí se vea reducida.
 * En el teléfono, las medidas de Android; en el PC, asas que se alcanzan con
 * el ratón algo más lejos.
 */
@Composable
fun EditorEsquinas(
    imagen: ImageBitmap,
    cuadro: Cuadrilatero,
    alCambiar: (Cuadrilatero) -> Unit,
    modifier: Modifier = Modifier,
) {
    val actual by rememberUpdatedState(cuadro)
    val cambiar by rememberUpdatedState(alCambiar)
    val acento = MaterialTheme.colorScheme.primary
    val tel = enTelefono
    BoxWithConstraints(modifier.padding(if (tel) 16.dp else 12.dp)) {
        // Dónde queda la foto dentro del hueco (encajada, sin recortar).
        val anchoHueco = constraints.maxWidth.toFloat()
        val altoHueco = constraints.maxHeight.toFloat()
        val escala = minOf(anchoHueco / imagen.width, altoHueco / imagen.height)
        val w = imagen.width * escala
        val h = imagen.height * escala
        val x0 = (anchoHueco - w) / 2
        val y0 = (altoHueco - h) / 2
        var arrastrando by remember { mutableStateOf(-1) }
        Canvas(
            Modifier.fillMaxSize().pointerInput(imagen) {
                detectDragGestures(
                    onDragStart = { p ->
                        val esquinas = actual.esquinas.map { Offset(x0 + it.x.toFloat() * w, y0 + it.y.toFloat() * h) }
                        val (i, d) = esquinas.mapIndexed { i, e -> i to hypot(e.x - p.x, e.y - p.y) }.minBy { it.second }
                        arrastrando = if (d < (if (tel) 56.dp else 64.dp).toPx()) i else -1
                    },
                    onDragEnd = { arrastrando = -1 },
                    onDragCancel = { arrastrando = -1 },
                    onDrag = { cambio, delta ->
                        cambio.consume()
                        val i = arrastrando
                        if (i >= 0) {
                            val e = actual.esquinas[i]
                            val nx = (e.x + delta.x / w).coerceIn(0.0, 1.0)
                            val ny = (e.y + delta.y / h).coerceIn(0.0, 1.0)
                            cambiar(actual.con(i, Punto(nx, ny)))
                        }
                    },
                )
            },
        ) {
            drawImage(
                imagen,
                srcOffset = IntOffset.Zero,
                srcSize = IntSize(imagen.width, imagen.height),
                dstOffset = IntOffset(x0.toInt(), y0.toInt()),
                dstSize = IntSize(w.toInt(), h.toInt()),
            )
            val e = cuadro.esquinas.map { Offset(x0 + it.x.toFloat() * w, y0 + it.y.toFloat() * h) }
            val camino = Path().apply {
                moveTo(e[0].x, e[0].y)
                for (k in 1..3) lineTo(e[k].x, e[k].y)
                close()
            }
            drawPath(camino, acento.copy(alpha = 0.18f))
            drawPath(camino, acento, style = Stroke(width = 2.5.dp.toPx()))
            val normal = if (tel) 13 else 12
            val grande = if (tel) 16 else 15
            e.forEachIndexed { i, p ->
                val radio = (if (i == arrastrando) grande else normal).dp.toPx()
                drawCircle(Color.White, radius = radio, center = p)
                drawCircle(acento, radius = radio, center = p, style = Stroke(3.dp.toPx()))
            }
        }
    }
}

// -------------------------------------------------------------- las páginas

@Composable
private fun PantallaPaginas(
    paginas: PaginasEscaneadas,
    lista: MutableList<PaginaEnLista>,
    trabajando: Boolean,
    filtro: FiltroEscaner,
    alFiltro: (FiltroEscaner) -> Unit,
    nombre: String,
    alNombre: (String) -> Unit,
    aviso: String?,
    alAnadirCamara: (() -> Unit)?,
    alAnadirImagenes: () -> Unit,
    alCerrar: () -> Unit,
    alEnviar: () -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(textoMenuEscaner(), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            stringResource(Res.string.escaner_paginas, lista.size),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = alCerrar) {
                        IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), tamano = 22.dp, color = LocalContentColor.current)
                    }
                },
                actions = { if (trabajando) CircularProgressIndicator(Modifier.size(22.dp).padding(end = 4.dp), strokeWidth = 2.dp) },
                windowInsets = insetsBarra(),
                colors = coloresBarra(),
            )
        },
    ) { relleno ->
        Column(Modifier.padding(relleno).fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Box(Modifier.fillMaxWidth().weight(1f)) {
                if (lista.isEmpty()) {
                    Text(
                        stringResource(Res.string.escaner_sin_paginas),
                        modifier = Modifier.align(Alignment.Center),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    LazyVerticalGrid(columns = GridCells.Adaptive(140.dp), modifier = Modifier.fillMaxSize()) {
                        itemsIndexed(lista, key = { _, p -> p.pagina.id }) { i, p ->
                            TarjetaPagina(
                                paginas = paginas,
                                pagina = p,
                                indice = i,
                                total = lista.size,
                                filtro = filtro,
                                alGirar = { lista[i] = PaginaEnLista(p.pagina, (p.giro + 1) % 4) },
                                alQuitar = {
                                    lista.removeAt(i)
                                    paginas.quitar(p.pagina)
                                },
                                alMover = { destino -> lista.add(destino, lista.removeAt(i)) },
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    FiltroEscaner.COLOR to Res.string.escaner_filtro_color,
                    FiltroEscaner.GRISES to Res.string.escaner_filtro_grises,
                    FiltroEscaner.DOCUMENTO to Res.string.escaner_filtro_documento,
                ).forEach { (f, texto) ->
                    FilterChip(selected = filtro == f, onClick = { alFiltro(f) }, label = { Text(stringResource(texto), maxLines = 1) })
                }
            }
            OutlinedTextField(
                value = nombre,
                onValueChange = { alNombre(it.take(120)) },
                label = { Text(stringResource(Res.string.escaner_nombre)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                aviso ?: stringResource(Res.string.escaner_privado),
                style = MaterialTheme.typography.bodySmall,
                color = if (aviso != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 6.dp),
            )
            // Con la letra grande no cabe todo en una fila (fallo 91): añadir
            // arriba y «Enviar» en su propia línea a la derecha.
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                alAnadirCamara?.let {
                    OutlinedButton(onClick = it, enabled = lista.size < EscanerPdf.MAX_PAGINAS, modifier = Modifier.weight(1f)) {
                        Text(stringResource(Res.string.escaner_anadir), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                OutlinedButton(onClick = alAnadirImagenes, enabled = lista.size < EscanerPdf.MAX_PAGINAS, modifier = Modifier.weight(1f)) {
                    Text(stringResource(Res.string.escaner_anadir_imagenes), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.End) {
                Button(onClick = alEnviar, enabled = lista.isNotEmpty() && !trabajando) {
                    Text(stringResource(Res.string.escaner_enviar), maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun TarjetaPagina(
    paginas: PaginasEscaneadas,
    pagina: PaginaEnLista,
    indice: Int,
    total: Int,
    filtro: FiltroEscaner,
    alGirar: () -> Unit,
    alQuitar: () -> Unit,
    alMover: (Int) -> Unit,
) {
    val miniatura by produceState<ImageBitmap?>(null, pagina.pagina.id, pagina.giro, filtro) {
        value = withContext(Dispatchers.Default) {
            runCatching {
                paginas.miniatura(pagina.pagina, filtro, pagina.giro, CodecEscaner)
                    ?.let { decodificarImagen(CodecEscaner.codificar(it, 80)) }
            }.getOrNull()
        }
    }
    Column(
        Modifier.padding(5.dp).border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(6.dp))) {
            val m = miniatura
            if (m != null) {
                Image(m, contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            } else {
                CircularProgressIndicator(Modifier.size(20.dp).align(Alignment.Center), strokeWidth = 2.dp)
            }
        }
        Text(
            stringResource(Res.string.escaner_pagina, indice + 1),
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(top = 4.dp),
        )
        // Los iconos toman el color del botón (como `IconoUi` de Android): así
        // «antes» y «después» se apagan cuando no se pueden pulsar.
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { alMover(indice - 1) }, enabled = indice > 0, modifier = Modifier.size(32.dp)) {
                IconoPc(Res.drawable.ic_atras, stringResource(Res.string.escaner_antes), tamano = 16.dp, color = LocalContentColor.current)
            }
            IconButton(onClick = alGirar, modifier = Modifier.size(32.dp)) {
                IconoPc(Res.drawable.ic_girar, stringResource(Res.string.escaner_girar), tamano = 18.dp, color = LocalContentColor.current)
            }
            IconButton(onClick = alQuitar, modifier = Modifier.size(32.dp)) {
                IconoPc(Res.drawable.ic_borrar, stringResource(Res.string.escaner_quitar), tamano = 18.dp, color = LocalContentColor.current)
            }
            IconButton(onClick = { alMover(indice + 1) }, enabled = indice < total - 1, modifier = Modifier.size(32.dp)) {
                IconoPc(
                    Res.drawable.ic_atras,
                    stringResource(Res.string.escaner_despues),
                    tamano = 16.dp,
                    color = LocalContentColor.current,
                    modifier = Modifier.rotate(180f),
                )
            }
        }
    }
}
