package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.traduccion.ServicioTraduccion
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * La traducción de los chats de texto (docs/diseno-traduccion-chats.md §7 y
 * §8) en el escritorio y el iPhone: las piezas que comparten el chat 1:1, los
 * grupos, los canales, las encuestas y las historias. (Traduccion.kt es otra
 * cosa: los textos de la propia interfaz.)
 *
 * Las reglas que no se saltan aquí:
 * - Nada se traduce sin pedirlo, salvo con «Traducir siempre», y entonces al
 *   pintarse el mensaje, nunca al llegar ni en segundo plano.
 * - Nada se descarga solo: si falta un idioma se pregunta (§7.5).
 * - Una traducción lleva siempre «Traducción automática» y «Ver original» a un
 *   toque (§8.1). Responder, citar, reenviar y copiar siguen usando el
 *   original, que no se toca.
 * - Nada sale del aparato: aquí no hay ninguna llamada de red; la descarga la
 *   hace el núcleo (`ServicioTraduccion.descargar`).
 */

/** (mensaje, tipo): la clave de una traducción en `IndiceTraduccion`. */
internal typealias ClaveTraduccion = Pair<String, String>

/** La traducción de la conversación (o canal, o historias) que se está pintando; null = no hay nada que ofrecer. */
internal val LocalTraduccionChat = compositionLocalOf<TraduccionDeChat?> { null }

/**
 * Lo traducido y lo que está en marcha de UNA conversación abierta. Vive
 * mientras se pinta ([rememberTraduccionDeChat]) y no hace nada por su cuenta:
 * solo cuando un mensaje visible lo pide.
 */
@Stable
internal class TraduccionDeChat(
    val servicio: ServicioTraduccion,
    private val ambito: CoroutineScope,
    /** El chat, grupo o canal: la clave de «Traducir siempre». Null donde no lo hay (historias). */
    val chat: String?,
    /** false para lo que no cuelga de un mensaje guardado (una historia a punto de caducar). */
    private val guardar: Boolean,
    /**
     * Mis notas (docs/diseno-diario-notas.md §8.1): solo se transcriben las
     * notas de voz, al pulsar, para poder buscarlas. Ahí no se traduce nada.
     */
    val soloVoz: Boolean = false,
) {
    /** En qué anda la traducción de un mensaje que aún no está hecha. */
    sealed class Paso {
        object Traduciendo : Paso()
        /** Faltan idiomas. [pedida]: lo pidió la persona, y se traduce al acabar la descarga. */
        class Faltan(val idiomas: List<String>, val pedida: Boolean) : Paso()
        object Intocables : Paso()
        object NoDisponible : Paso()
        object Fallo : Paso()
    }

    /** El aviso de §7.5: para traducir de [origen] hay que descargar [idiomas]. */
    class Peticion(val clave: ClaveTraduccion, val origen: String, val idiomas: List<String>)

    /** Un texto que traducir: el cuerpo o el pie de un mensaje, o la pregunta y las opciones de una encuesta. */
    class Parte(val mensaje: String, val tipo: String, val texto: String) {
        val clave: ClaveTraduccion get() = mensaje to tipo
    }

    /** Nombres propios que no se traducen (§8.3): el contacto, los miembros, el grupo, el canal y el mío. */
    var nombres: Collection<String> = emptyList()

    val hechas = mutableStateMapOf<ClaveTraduccion, IndiceTraduccion.Guardada>()
    val viendoOriginal = mutableStateMapOf<ClaveTraduccion, Boolean>()
    val pasos = mutableStateMapOf<ClaveTraduccion, Paso>()
    /** El idioma de origen de cada texto ya mirado ("" = nada que ofrecer): detectar una vez, no en cada pintado. */
    val ofrecidos = mutableStateMapOf<Pair<ClaveTraduccion, Int>, String>()
    var siempre by mutableStateOf(false)
        private set
    var pidiendo by mutableStateOf<Peticion?>(null)
        private set

    // ---- notas de voz (§9): por mensaje ----

    /** En qué anda la transcripción de una nota que aún no está hecha. */
    sealed class PasoVoz {
        object Transcribiendo : PasoVoz()
        /** Falta el paquete de voz; la persona pidió transcribir, y se hace al acabar la descarga. */
        object FaltaPaquete : PasoVoz()
        object SinVoz : PasoVoz()
        object NoDisponible : PasoVoz()
        object Fallo : PasoVoz()
    }

    val transcritas = mutableStateMapOf<String, IndiceTraduccion.Guardada>()
    val pasosVoz = mutableStateMapOf<String, PasoVoz>()
    /** La nota por la que se pregunta si descargar el paquete de voz. */
    var pidiendoVoz by mutableStateOf<String?>(null)
        private set
    private val miradasVoz = HashSet<String>()

    /** Todo lo ya transcrito de la conversación [peerId], para que la búsqueda de Mis notas lo mire (§8.1 del diario). */
    suspend fun cargarTranscritas(peerId: String) {
        val t = withContext(Dispatchers.IO) { runCatching { servicio.transcritas(peerId) }.getOrDefault(emptyMap()) }
        for ((mensaje, g) in t) if (!transcritas.containsKey(mensaje)) transcritas[mensaje] = g
    }

    /** Lo ya transcrito de esta nota, de la base: una vez, fuera del hilo que pinta. */
    suspend fun mirarTranscrita(mensaje: String) {
        if (!guardar || !miradasVoz.add(mensaje)) return
        val g = withContext(Dispatchers.IO) { runCatching { servicio.transcrita(mensaje) }.getOrNull() }
        if (g != null) transcritas[mensaje] = g
    }

    /**
     * Transcribe la nota del mensaje [mensaje]. Siempre lo pide la persona:
     * nada se transcribe solo. [bytes] da la nota descifrada (Ogg Opus).
     */
    fun transcribir(mensaje: String, bytes: suspend () -> ByteArray?) {
        if (pasosVoz[mensaje] is PasoVoz.Transcribiendo || transcritas.containsKey(mensaje)) return
        pasosVoz[mensaje] = PasoVoz.Transcribiendo
        ambito.launch {
            val r = try {
                withContext(Dispatchers.IO) {
                    servicio.transcribir(mensaje, guardar) { bytes()?.let { Altavoz.aPcm16k(it) } }
                }
            } catch (e: CancellationException) {
                pasosVoz.remove(mensaje)
                throw e
            } catch (e: Throwable) {
                ServicioTraduccion.ResultadoVoz.Fallo
            }
            when (r) {
                is ServicioTraduccion.ResultadoVoz.Hecha -> { transcritas[mensaje] = r.transcripcion; pasosVoz.remove(mensaje) }
                ServicioTraduccion.ResultadoVoz.FaltaPaquete -> {
                    pasosVoz[mensaje] = PasoVoz.FaltaPaquete
                    // Se pregunta una vez; si ya está bajando, la nota enseña el avance y basta.
                    if (servicio.estadoVoz() !is GestorModelos.Estado.Bajando) pidiendoVoz = mensaje
                }
                ServicioTraduccion.ResultadoVoz.SinVoz -> pasosVoz[mensaje] = PasoVoz.SinVoz
                ServicioTraduccion.ResultadoVoz.NoDisponible -> pasosVoz[mensaje] = PasoVoz.NoDisponible
                ServicioTraduccion.ResultadoVoz.Fallo -> pasosVoz[mensaje] = PasoVoz.Fallo
                ServicioTraduccion.ResultadoVoz.Cancelada -> pasosVoz.remove(mensaje)
            }
        }
    }

    /** [Descargar] del aviso del paquete de voz. */
    fun descargarVoz() {
        pidiendoVoz = null
        servicio.descargarVoz()
    }

    /** [Ahora no]: la nota se queda con su chip. */
    fun ahoraNoVoz() {
        pidiendoVoz?.let { pasosVoz.remove(it) }
        pidiendoVoz = null
    }

    fun cancelarDescargaVoz(mensaje: String) {
        servicio.cancelarDescargaVoz()
        pasosVoz.remove(mensaje)
    }

    // ---- escuchar la traducción de una nota (F3, §4.3): por mensaje ----

    /** En qué anda la voz sintética de una nota mientras no suena. */
    sealed class PasoHabla {
        object Preparando : PasoHabla()
        /** Falta el paquete de voz sintética; la persona pidió escuchar, y se hace al acabar la descarga. */
        object FaltaPaquete : PasoHabla()
        object NoDisponible : PasoHabla()
        object Fallo : PasoHabla()
    }

    val pasosHabla = mutableStateMapOf<String, PasoHabla>()
    /** La nota por la que se pregunta si descargar la voz sintética. */
    var pidiendoHabla by mutableStateOf<String?>(null)
        private set

    /**
     * Lee en voz alta [texto] (la traducción de la nota [mensaje]) en [idioma].
     * Siempre lo pide la persona. El audio vive en memoria: se sintetiza, suena
     * por el altavoz de las notas y se tira.
     */
    fun escuchar(mensaje: String, texto: String, idioma: String) {
        if (pasosHabla[mensaje] is PasoHabla.Preparando) return
        pasosHabla[mensaje] = PasoHabla.Preparando
        ambito.launch {
            val r = try {
                withContext(Dispatchers.IO) { servicio.sintetizar(texto, idioma) }
            } catch (e: CancellationException) {
                pasosHabla.remove(mensaje)
                throw e
            } catch (e: Throwable) {
                ServicioTraduccion.ResultadoHabla.Fallo
            }
            when (r) {
                is ServicioTraduccion.ResultadoHabla.Hecha -> {
                    if (Reproduccion.sonarPcm(idHabla(mensaje), r.audio.pcm, r.audio.frecuencia)) pasosHabla.remove(mensaje)
                    else pasosHabla[mensaje] = PasoHabla.Fallo
                }
                ServicioTraduccion.ResultadoHabla.FaltaPaquete -> {
                    pasosHabla[mensaje] = PasoHabla.FaltaPaquete
                    if (servicio.estadoHabla() !is GestorModelos.Estado.Bajando) pidiendoHabla = mensaje
                }
                ServicioTraduccion.ResultadoHabla.NoDisponible -> pasosHabla[mensaje] = PasoHabla.NoDisponible
                ServicioTraduccion.ResultadoHabla.Fallo -> pasosHabla[mensaje] = PasoHabla.Fallo
                ServicioTraduccion.ResultadoHabla.Cancelada -> pasosHabla.remove(mensaje)
            }
        }
    }

    /** «Parar»: abandona la síntesis si aún no suena, o calla la voz. */
    fun pararHabla(mensaje: String) {
        servicio.cancelarHabla()
        Reproduccion.parar(idHabla(mensaje))
    }

    fun descargarHabla() {
        pidiendoHabla = null
        servicio.descargarHabla()
    }

    fun ahoraNoHabla() {
        pidiendoHabla?.let { pasosHabla.remove(it) }
        pidiendoHabla = null
    }

    fun cancelarDescargaHabla(mensaje: String) {
        servicio.cancelarDescargaHabla()
        pasosHabla.remove(mensaje)
    }

    /** Las que «Traducir siempre» ya ha intentado: una vez por pintado, no en bucle. */
    private val automaticas = HashSet<ClaveTraduccion>()

    internal fun cargado(guardadas: Map<ClaveTraduccion, IndiceTraduccion.Guardada>, siempre: Boolean) {
        hechas.putAll(guardadas)
        this.siempre = siempre
    }

    /** «Traducir siempre este chat» (o grupo, o canal). */
    fun ponerSiempre(valor: Boolean) {
        val c = chat ?: return
        siempre = valor
        ambito.launch { withContext(Dispatchers.IO) { runCatching { servicio.ponerSiempre(c, valor) } } }
    }

    fun alternarOriginal(clave: ClaveTraduccion) {
        viendoOriginal[clave] = viendoOriginal[clave] != true
    }

    /**
     * Traduce [partes] (la primera da la clave del conjunto). [pedida] = lo ha
     * pulsado la persona; si no, es «Traducir siempre» al pintarse el mensaje,
     * que nunca pregunta por una descarga: si falta el idioma se queda el chip.
     */
    fun traducir(partes: List<Parte>, origen: String, pedida: Boolean) {
        val clave = partes.firstOrNull()?.clave ?: return
        if (pasos[clave] is Paso.Traduciendo) return
        if (pedida) pasos[clave] = Paso.Traduciendo else if (!automaticas.add(clave)) return
        val protegidos = nombres.toList()
        ambito.launch {
            if (!pedida) {
                val faltan = withContext(Dispatchers.IO) { runCatching { servicio.faltan(origen) }.getOrDefault(listOf(origen)) }
                if (faltan.isNotEmpty()) {
                    // Se vuelve a mirar la próxima vez que se pinte: puede que para entonces esté descargado.
                    automaticas.remove(clave)
                    return@launch
                }
                pasos[clave] = Paso.Traduciendo
            }
            val nuevas = ArrayList<IndiceTraduccion.Guardada>()
            val paso: Paso? = withContext(Dispatchers.IO) {
                var fallo: Paso? = null
                for (p in partes) {
                    // «5» o un emoji no se traducen: se quedan como están.
                    if (p.texto.none { it.isLetter() }) continue
                    val r = try {
                        servicio.traducir(p.mensaje, p.tipo, p.texto, origen, protegidos, guardar)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        ServicioTraduccion.Resultado.Fallo
                    }
                    when (r) {
                        is ServicioTraduccion.Resultado.Hecha -> nuevas.add(r.traduccion)
                        is ServicioTraduccion.Resultado.FaltanIdiomas -> fallo = Paso.Faltan(r.idiomas, pedida)
                        ServicioTraduccion.Resultado.NoDisponible -> fallo = Paso.NoDisponible
                        ServicioTraduccion.Resultado.Intocables -> fallo = Paso.Intocables
                        ServicioTraduccion.Resultado.Fallo -> fallo = Paso.Fallo
                    }
                    if (fallo != null) break
                }
                fallo
            }
            if (paso == null) {
                for (g in nuevas) hechas[g.mensaje to g.tipo] = g
                pasos.remove(clave)
            } else {
                pasos[clave] = paso
                // Se pregunta una vez; si ese idioma ya está bajando, el chip enseña el avance y basta.
                if (paso is Paso.Faltan && pedida) {
                    val yaBajando = paso.idiomas.all {
                        val e = servicio.estadoIdioma(it)
                        e is GestorModelos.Estado.Bajando || e is GestorModelos.Estado.Listo
                    }
                    if (!yaBajando) pidiendo = Peticion(clave, origen, paso.idiomas)
                }
            }
        }
    }

    /** [Descargar] del aviso: la única puerta por la que aquí se baja algo. */
    fun descargar(p: Peticion) {
        pidiendo = null
        p.idiomas.forEach { servicio.descargar(it) }
    }

    /** [Ahora no]: el mensaje se queda en original, con su chip. */
    fun ahoraNo(p: Peticion) {
        pidiendo = null
        pasos.remove(p.clave)
    }

    /** «Cancelar» mientras baja: lo bajado se queda cifrado para seguir otro día. */
    fun cancelarDescarga(clave: ClaveTraduccion) {
        (pasos[clave] as? Paso.Faltan)?.idiomas?.forEach { servicio.cancelar(it) }
        pasos.remove(clave)
    }
}

/**
 * La traducción de la conversación [chat], con lo ya traducido cargado
 * ([cargar], fuera del hilo que pinta) para pintarlo sin traducir otra vez.
 * Null donde no hay motor: entonces la interfaz no enseña nada de traducción.
 */
@Composable
internal fun rememberTraduccionDeChat(
    servicios: ServiciosEscritorio,
    chat: String?,
    nombres: Collection<String>,
    guardar: Boolean = true,
    soloVoz: Boolean = false,
    cargar: (ServicioTraduccion) -> Map<ClaveTraduccion, IndiceTraduccion.Guardada>,
): TraduccionDeChat? {
    // El servicio se crea al primer uso y mira la base: fuera del hilo que pinta.
    val servicio by produceState<ServicioTraduccion?>(null, servicios) {
        value = withContext(Dispatchers.IO) { runCatching { servicios.traduccion.takeIf { it.disponible } }.getOrNull() }
    }
    val s = servicio ?: return null
    val ambito = rememberCoroutineScope()
    val ajustes by s.ajustes.collectAsState()
    // Otro «Leer en» es otra traducción: se empieza de cero.
    val t = remember(s, chat, ajustes.leerEn, soloVoz) { TraduccionDeChat(s, ambito, chat, guardar, soloVoz) }
    t.nombres = nombres
    LaunchedEffect(t, ajustes.automatica) {
        val (guardadas, siempre) = withContext(Dispatchers.IO) {
            runCatching { cargar(s) }.getOrDefault(emptyMap()) to (chat != null && runCatching { s.siempre(chat) }.getOrDefault(false))
        }
        t.cargado(guardadas, siempre)
    }
    return t
}

/** El id con el que suena en [Reproduccion] la voz sintética de la nota [mensaje]. */
internal fun idHabla(mensaje: String) = "habla:$mensaje"

/** Los nombres que proteger, limpios: sin vacíos y también sin el «~» del nombre visible. */
internal fun nombresProtegidos(vararg nombres: String?): List<String> =
    nombres.filterNotNull().flatMap { listOf(it, it.removePrefix("~")) }.map { it.trim() }.filter { it.length >= 2 }.distinct()

/** El nombre de un idioma de `ModelosConocidos` («ruso»), o null si no es de los doce. */
internal fun nombreDeIdioma(idioma: String): StringResource? = when (idioma) {
    "en" -> Res.string.trad_idioma_en
    "es" -> Res.string.trad_idioma_es
    "ru" -> Res.string.trad_idioma_ru
    "zh" -> Res.string.trad_idioma_zh
    "fr" -> Res.string.trad_idioma_fr
    "de" -> Res.string.trad_idioma_de
    "pt" -> Res.string.trad_idioma_pt
    "ar" -> Res.string.trad_idioma_ar
    "uk" -> Res.string.trad_idioma_uk
    "tr" -> Res.string.trad_idioma_tr
    "fa" -> Res.string.trad_idioma_fa
    "it" -> Res.string.trad_idioma_it
    else -> null
}

/** «del ruso», «from Russian», «с русского»: el idioma declinado para «Traducir …» y «Traducción automática …». */
private fun deIdioma(idioma: String): StringResource? = when (idioma) {
    "en" -> Res.string.trad_de_en
    "es" -> Res.string.trad_de_es
    "ru" -> Res.string.trad_de_ru
    "zh" -> Res.string.trad_de_zh
    "fr" -> Res.string.trad_de_fr
    "de" -> Res.string.trad_de_de
    "pt" -> Res.string.trad_de_pt
    "ar" -> Res.string.trad_de_ar
    "uk" -> Res.string.trad_de_uk
    "tr" -> Res.string.trad_de_tr
    "fa" -> Res.string.trad_de_fa
    "it" -> Res.string.trad_de_it
    else -> null
}

@Composable
internal fun textoNombreDeIdioma(idioma: String): String = nombreDeIdioma(idioma)?.let { stringResource(it) } ?: idioma

@Composable
private fun textoDeIdioma(idioma: String): String = deIdioma(idioma)?.let { stringResource(it) } ?: idioma

/**
 * El idioma del que se ofrece traducir este texto, o null. Se detecta una vez
 * por texto y fuera del hilo que pinta (el detector recuerda en la base el
 * idioma de cada remitente).
 */
@Composable
private fun TraduccionDeChat.origenDe(clave: ClaveTraduccion, texto: String, remitente: String?): String? {
    val k = clave to texto.hashCode()
    val sabido = ofrecidos[k]
    if (sabido == null) {
        LaunchedEffect(k) {
            ofrecidos[k] = withContext(Dispatchers.IO) { runCatching { servicio.ofrece(texto, remitente) }.getOrNull() }.orEmpty()
        }
    }
    return sabido?.takeIf { it.isNotEmpty() }
}

/**
 * El texto de un mensaje, con su traducción si la hay (§7.2 y §7.4): el
 * original arriba, pequeño y gris (si «Mostrar el original»), una raya, la
 * traducción y «Traducción automática · Ver original». Esa etiqueta no se
 * puede quitar; «Ver original» alterna con «Ver traducción».
 *
 * [original] pinta el texto tal cual llegó; con `apagado` = true, en pequeño y
 * gris. Sin traducción, es lo único que se pinta.
 */
@Composable
internal fun ConTraduccion(
    mensaje: String,
    tipo: String,
    colorApagado: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    colorEnlace: Color = MaterialTheme.colorScheme.primary,
    colorAviso: Color = MaterialTheme.colorScheme.error,
    original: @Composable (apagado: Boolean) -> Unit,
) {
    val trad = LocalTraduccionChat.current
    val clave = mensaje to tipo
    val g = trad?.hechas?.get(clave)
    if (trad == null || g == null) {
        original(false)
        return
    }
    val ajustes by trad.servicio.ajustes.collectAsState()
    val viendo = trad.viendoOriginal[clave] == true
    val verOriginal = stringResource(Res.string.trad_ver_original)
    // Lo ancho del texto más largo, no de la burbuja entera: la raya no la estira.
    Column(Modifier.width(IntrinsicSize.Max)) {
        if (viendo) {
            original(false)
        } else {
            if (ajustes.mostrarOriginal) {
                original(true)
                HorizontalDivider(Modifier.padding(vertical = 4.dp), color = colorApagado.copy(alpha = 0.4f))
            }
            // §7.7: el lector dice «Traducción automática del ruso: …» y «Ver original» va en las acciones del elemento.
            val leido = stringResource(Res.string.trad_a11y, textoDeIdioma(g.origen), g.texto)
            val traduccion: @Composable () -> Unit = {
                Text(
                    g.texto,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.clearAndSetSemantics {
                        contentDescription = leido
                        customActions = listOf(CustomAccessibilityAction(verOriginal) { trad.alternarOriginal(clave); true })
                    },
                )
            }
            if (enTelefono) traduccion() else SelectionContainer { traduccion() }
            // §8.3: lo que puede haber cambiado el sentido se dice, no se esconde.
            if (g.avisos and IndiceTraduccion.AVISO_CIFRAS != 0) {
                Text(stringResource(Res.string.trad_aviso_cifras), style = MaterialTheme.typography.labelSmall, color = colorAviso)
            }
            if (g.avisos and IndiceTraduccion.AVISO_NEGACION != 0) {
                Text(stringResource(Res.string.trad_aviso_negacion), style = MaterialTheme.typography.labelSmall, color = colorAviso)
            }
        }
        Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!viendo) {
                Text(stringResource(Res.string.trad_etiqueta) + "  ·  ", style = MaterialTheme.typography.labelSmall, color = colorApagado)
            }
            Text(
                if (viendo) stringResource(Res.string.trad_ver_traduccion) else verOriginal,
                style = MaterialTheme.typography.labelSmall,
                color = colorEnlace,
                modifier = Modifier.clickable(role = Role.Button) { trad.alternarOriginal(clave) },
            )
        }
    }
}

/**
 * Debajo de un mensaje entrante en otro idioma: el chip «Traducir del ruso»
 * (§7.2) y, mientras no hay traducción, lo que pasa con ella: «Traduciendo…»,
 * la descarga con su avance y «Cancelar» (§7.5), o por qué no se pudo. Con la
 * traducción hecha no pinta nada: la etiqueta va dentro de la burbuja.
 *
 * Con «Traducir siempre», pintarse es pedirla (§7.3): por eso el efecto vive
 * aquí, en el elemento visible, y no en ningún trabajo de fondo.
 */
@Composable
internal fun ChipTraducir(
    partes: List<TraduccionDeChat.Parte>,
    remitente: String?,
    modifier: Modifier = Modifier,
    colorApagado: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    colorEnlace: Color = MaterialTheme.colorScheme.primary,
    colorFondo: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    /** El idioma ya sabido (el que oyó Whisper en una nota de voz): entonces no se adivina del texto. */
    origenSabido: String? = null,
) {
    val trad = LocalTraduccionChat.current ?: return
    val clave = partes.firstOrNull()?.clave ?: return
    if (trad.hechas[clave] != null) return
    val entero = remember(partes) { partes.joinToString("\n") { it.texto } }
    val origen = origenSabido ?: trad.origenDe(clave, entero, remitente) ?: return
    val paso = trad.pasos[clave]
    if (trad.siempre && paso == null) {
        LaunchedEffect(clave, entero) { trad.traducir(partes, origen, pedida = false) }
    }
    val chip: @Composable () -> Unit = {
        Text(
            stringResource(Res.string.trad_chip, textoDeIdioma(origen)),
            style = MaterialTheme.typography.labelMedium,
            color = colorEnlace,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colorFondo)
                .clickable(role = Role.Button) { trad.traducir(partes, origen, pedida = true) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    val nota: @Composable (String) -> Unit = { texto ->
        Text(texto, style = MaterialTheme.typography.labelSmall, color = colorApagado)
    }
    Column(modifier.padding(top = 2.dp, bottom = 2.dp)) {
        when (paso) {
            null -> chip()
            TraduccionDeChat.Paso.Traduciendo -> nota(stringResource(Res.string.trad_traduciendo))
            TraduccionDeChat.Paso.Intocables -> nota(stringResource(Res.string.trad_intocables))
            TraduccionDeChat.Paso.NoDisponible -> nota(stringResource(Res.string.no_disponible))
            TraduccionDeChat.Paso.Fallo -> {
                nota(stringResource(Res.string.trad_no_se_pudo))
                Spacer(Modifier.height(2.dp))
                chip()
            }
            is TraduccionDeChat.Paso.Faltan -> {
                val modelos by trad.servicio.modelos.estados.collectAsState()
                val pendiente = paso.idiomas.firstOrNull { modelos[ModelosConocidos.idTexto(it)] !is GestorModelos.Estado.Listo }
                val estado = pendiente?.let { modelos[ModelosConocidos.idTexto(it)] }
                when {
                    pendiente == null && paso.pedida -> {
                        // Ya está todo descargado: lo que la persona pidió se traduce ahora.
                        LaunchedEffect(clave) { trad.traducir(partes, origen, pedida = true) }
                        nota(stringResource(Res.string.trad_traduciendo))
                    }
                    estado is GestorModelos.Estado.Bajando -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            nota(
                                if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                                else stringResource(
                                    Res.string.trad_bajando_chip,
                                    textoNombreDeIdioma(pendiente),
                                    if (estado.total > 0) estado.hechos * 100 / estado.total else 0,
                                ),
                            )
                            Text(
                                stringResource(Res.string.cancel),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorEnlace,
                                modifier = Modifier.padding(start = 8.dp).clickable(role = Role.Button) { trad.cancelarDescarga(clave) },
                            )
                        }
                    }
                    estado is GestorModelos.Estado.Fallo -> {
                        nota(
                            stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            ),
                        )
                        Spacer(Modifier.height(2.dp))
                        chip()
                    }
                    else -> chip()
                }
            }
        }
    }
}

/**
 * «Traducir siempre este chat» (o grupo, o canal) en el menú «Más» (§7.3),
 * con su casilla. No pinta nada donde no hay traducción. Encenderlo no
 * traduce ni descarga nada en el acto: cada mensaje se traduce al pintarse.
 */
@Composable
internal fun EntradaTraducirSiempre(texto: StringResource, alPulsar: () -> Unit) {
    val trad = LocalTraduccionChat.current ?: return
    if (trad.chat == null || trad.soloVoz) return
    DropdownMenuItem(
        leadingIcon = { IconoPc(Res.drawable.ic_texto, stringResource(texto)) },
        text = { Text(stringResource(texto)) },
        trailingIcon = { Checkbox(checked = trad.siempre, onCheckedChange = null) },
        onClick = { trad.ponerSiempre(!trad.siempre); alPulsar() },
    )
}

/**
 * El aviso de §7.5, una vez por conversación: «Para traducir del ruso hace
 * falta descargarlo», cuánto pesa, por dónde viene y qué sabe el servidor.
 * [Descargar] es el único gesto que baja algo.
 */
@Composable
internal fun DialogoDescargarIdioma(trad: TraduccionDeChat?) {
    if (trad != null) DialogoPaqueteVoz(trad)
    if (trad != null) DialogoPaqueteHabla(trad)
    val p = trad?.pidiendo ?: return
    val nombres = ArrayList<String>()
    for (i in p.idiomas) nombres.add(textoNombreDeIdioma(i))
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { trad.ahoraNo(p) },
        title = { Text(stringResource(Res.string.trad_falta_titulo, textoDeIdioma(p.origen))) },
        text = {
            Column {
                Text(
                    stringResource(Res.string.trad_falta_texto, p.idiomas.size * ServicioTraduccion.MIB_POR_IDIOMA),
                    style = MaterialTheme.typography.bodySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(Res.string.trad_falta_servidor, nombres.joinToString(", ")),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = { TextButton(onClick = { trad.descargar(p) }) { Text(stringResource(Res.string.trad_descargar)) } },
        dismissButton = { TextButton(onClick = { trad.ahoraNo(p) }) { Text(stringResource(Res.string.llamadas_chat_ahora_no)) } },
    )
}

/**
 * Ajustes → «Idioma y traducción» (§7.1): en qué idioma leer, si se traduce
 * siempre, si se ve el original, los idiomas descargados y la nota honesta de
 * §7.6. Donde no hay motor: «No disponible», apagada y sin motivos.
 *
 * «Descargar solo con Wi-Fi» no se pinta: en un PC no aplica, y en el iPhone
 * esta interfaz no tiene hoy cómo saber si la red es de pago.
 */
@Composable
internal fun SeccionIdiomaTraduccion(servicios: ServiciosEscritorio) {
    val titulo = stringResource(Res.string.trad_titulo)
    // null = aún no se sabe; false = no hay motor.
    val servicio by produceState<Pair<ServicioTraduccion?, Boolean>?>(null, servicios) {
        value = withContext(Dispatchers.IO) {
            val s = runCatching { servicios.traduccion }.getOrNull()
            s to (s?.disponible == true)
        }
    }
    val s = servicio?.first
    if (servicio == null) return
    if (s == null || servicio?.second != true) {
        TarjetaNoDisponible(titulo)
        return
    }
    val ambito = rememberCoroutineScope()
    val ajustes by s.ajustes.collectAsState()
    val modelos by s.modelos.estados.collectAsState()
    var notaAbierta by remember { mutableStateOf(false) }
    /** El idioma que se va a borrar; "" = todos. */
    var borrando by remember { mutableStateOf<String?>(null) }
    fun enFondo(bloque: suspend () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching { bloque() } } }
    }
    Tarjeta {
        TituloTarjeta(titulo)
        Text(stringResource(Res.string.trad_leer_en), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        val opciones = ArrayList<Pair<String, String>>()
        for (i in s.idiomas) opciones.add(i to textoNombreDeIdioma(i).replaceFirstChar { it.uppercase() })
        FichasOpcion(opciones, ajustes.leerEn) { elegido -> enFondo { s.cambiar { it.copy(leerEn = elegido) } } }
        Spacer(Modifier.height(10.dp))
        Interruptor(stringResource(Res.string.trad_automatica), ajustes.automatica) { v -> enFondo { s.cambiar { it.copy(automatica = v) } } }
        Pista(stringResource(Res.string.trad_automatica_pista))
        Spacer(Modifier.height(6.dp))
        Interruptor(stringResource(Res.string.trad_mostrar_original), ajustes.mostrarOriginal) { v -> enFondo { s.cambiar { it.copy(mostrarOriginal = v) } } }
        Spacer(Modifier.height(10.dp))
        EtiquetaSeccion(stringResource(Res.string.trad_descargados))
        Spacer(Modifier.height(4.dp))
        Pista(stringResource(Res.string.trad_ingles_sin_descarga))
        for (idioma in s.idiomas) {
            if (idioma == ModelosConocidos.PIVOTE) continue
            val estado = modelos[ModelosConocidos.idTexto(idioma)] ?: GestorModelos.Estado.Ausente
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(textoNombreDeIdioma(idioma).replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        when (estado) {
                            GestorModelos.Estado.Listo -> stringResource(Res.string.trad_estado_listo, ServicioTraduccion.MIB_POR_IDIOMA)
                            is GestorModelos.Estado.Bajando ->
                                if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                                else stringResource(Res.string.trad_estado_bajando, if (estado.total > 0) estado.hechos * 100 / estado.total else 0)
                            is GestorModelos.Estado.Fallo -> stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            )
                            GestorModelos.Estado.Ausente -> stringResource(Res.string.trad_estado_ausente, ServicioTraduccion.MIB_POR_IDIOMA)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (estado) {
                    GestorModelos.Estado.Listo ->
                        TextButton(onClick = { borrando = idioma }) { Text(stringResource(Res.string.trad_borrar)) }
                    is GestorModelos.Estado.Bajando ->
                        TextButton(onClick = { s.cancelar(idioma) }) { Text(stringResource(Res.string.cancel)) }
                    else ->
                        TextButton(onClick = { s.descargar(idioma) }) { Text(stringResource(Res.string.trad_descargar)) }
                }
            }
        }
        // El paquete de voz (§9): uno para todos los idiomas, para transcribir notas de voz.
        if (s.vozDisponible) {
            val estado = modelos[ModelosConocidos.ID_VOZ] ?: GestorModelos.Estado.Ausente
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.voz_paquete), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        when (estado) {
                            GestorModelos.Estado.Listo -> stringResource(Res.string.trad_estado_listo, ServicioTraduccion.MIB_VOZ)
                            is GestorModelos.Estado.Bajando ->
                                if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                                else stringResource(Res.string.trad_estado_bajando, if (estado.total > 0) estado.hechos * 100 / estado.total else 0)
                            is GestorModelos.Estado.Fallo -> stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            )
                            GestorModelos.Estado.Ausente -> stringResource(Res.string.trad_estado_ausente, ServicioTraduccion.MIB_VOZ)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (estado) {
                    GestorModelos.Estado.Listo ->
                        TextButton(onClick = { borrando = BORRAR_VOZ }) { Text(stringResource(Res.string.trad_borrar)) }
                    is GestorModelos.Estado.Bajando ->
                        TextButton(onClick = { s.cancelarDescargaVoz() }) { Text(stringResource(Res.string.cancel)) }
                    else ->
                        TextButton(onClick = { s.descargarVoz() }) { Text(stringResource(Res.string.trad_descargar)) }
                }
            }
        }
        // La voz sintética (F3, §4.3), solo donde se descarga (Linux): en Windows y Apple son las voces del sistema.
        if (s.hablaConPaquete) {
            val estado = modelos[ModelosConocidos.ID_HABLA] ?: GestorModelos.Estado.Ausente
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(Res.string.habla_paquete), style = MaterialTheme.typography.bodyMedium)
                    Text(
                        when (estado) {
                            GestorModelos.Estado.Listo -> stringResource(Res.string.trad_estado_listo, ServicioTraduccion.MIB_HABLA)
                            is GestorModelos.Estado.Bajando ->
                                if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                                else stringResource(Res.string.trad_estado_bajando, if (estado.total > 0) estado.hechos * 100 / estado.total else 0)
                            is GestorModelos.Estado.Fallo -> stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            )
                            GestorModelos.Estado.Ausente -> stringResource(Res.string.trad_estado_ausente, ServicioTraduccion.MIB_HABLA)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                when (estado) {
                    GestorModelos.Estado.Listo ->
                        TextButton(onClick = { borrando = BORRAR_HABLA }) { Text(stringResource(Res.string.trad_borrar)) }
                    is GestorModelos.Estado.Bajando ->
                        TextButton(onClick = { s.cancelarDescargaHabla() }) { Text(stringResource(Res.string.cancel)) }
                    else ->
                        TextButton(onClick = { s.descargarHabla() }) { Text(stringResource(Res.string.trad_descargar)) }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { borrando = "" }) {
            Text(stringResource(Res.string.trad_borrar_todos), color = MaterialTheme.colorScheme.error)
        }
        TextButton(onClick = { notaAbierta = true }) { Text(stringResource(Res.string.trad_que_ve)) }
    }
    if (notaAbierta) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { notaAbierta = false },
            title = { Text(stringResource(Res.string.trad_que_ve)) },
            text = { Text(stringResource(Res.string.trad_que_ve_texto), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { notaAbierta = false }) { Text(stringResource(Res.string.cerrar)) } },
        )
    }
    borrando?.let { cual ->
        DialogoConfirmar(
            titulo = if (cual.isEmpty()) stringResource(Res.string.trad_borrar_todos)
            else if (cual == BORRAR_VOZ) stringResource(Res.string.voz_paquete)
            else if (cual == BORRAR_HABLA) stringResource(Res.string.habla_paquete)
            else stringResource(Res.string.trad_borrar_idioma_titulo, textoNombreDeIdioma(cual)),
            texto = stringResource(if (cual.isEmpty()) Res.string.trad_borrar_todos_texto else Res.string.trad_borrar_idioma_texto),
            confirmar = stringResource(Res.string.trad_borrar),
            alCerrar = { borrando = null },
            alConfirmar = {
                borrando = null
                enFondo {
                    if (cual.isEmpty()) s.borrarTodos() else if (cual == BORRAR_VOZ) s.borrarVoz()
                    else if (cual == BORRAR_HABLA) s.borrarHabla() else s.borrarIdioma(cual)
                }
            },
        )
    }
}

/** En «borrando»: el paquete de voz (no es un idioma). */
private const val BORRAR_VOZ = "voz"

/** En «borrando»: el paquete de voz sintética. */
private const val BORRAR_HABLA = "habla"
