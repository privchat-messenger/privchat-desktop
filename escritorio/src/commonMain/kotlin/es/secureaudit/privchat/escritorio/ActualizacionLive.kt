package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro as Log
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.HashSha256
import es.secureaudit.p2pmsg.comun.abrirLectura
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.escribirBytes
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.comun.name
import es.secureaudit.p2pmsg.comun.usableSpace
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/**
 * La versión nueva de **PrivChat Live** descargada desde dentro, por Tor
 * (docs/diseno-privchat-live.md §10.5, decisión P8). Hasta ahora el live solo
 * avisaba y hacía falta otro ordenador para bajar la imagen.
 *
 * - **Qué versión hay** lo dice la entrada `live` del mismo
 *   `/descargas/version.json` que ya lee [VersionNuevaPc], como mucho una vez
 *   al día y con el mismo interruptor de Ajustes. Se compara con la versión de
 *   la **imagen** (`/etc/privchat-live/version`), no con la de la app.
 * - **Qué se baja**: la ISO publicada, que lleva el mismo núcleo, `initrd` y
 *   squashfs que la imagen de disco y pesa la mitad. Va en trozos de 1 MiB
 *   (`/descargas/t/<fichero>/<desde>-<hasta>`), que es lo que cabe en el GET
 *   por Tor, de tres en tres, y se puede parar y seguir.
 * - **Dónde queda**: en `actualizacion-live/` de la carpeta de la app, que en
 *   el live es el volumen cifrado. Sin volumen no hay dónde y no se ofrece.
 * - **Quién la instala**: la app no. Corre sin privilegios y solo deja tres
 *   ficheros (la ISO, `SHA256SUMS` y `SHA256SUMS.asc`). En el siguiente
 *   arranque la bienvenida, como root y antes de que exista la sesión,
 *   comprueba la **firma** con la clave que lleva la imagen en uso y la suma, y
 *   escribe el hueco libre del USB. La suma que se comprueba aquí al terminar
 *   solo sirve para no hacer reiniciar a nadie con una descarga rota.
 * - **Nunca se baja nada solo**: solo cuando la persona pulsa «Descargar».
 */
class ActualizacionLive(
    private val dir: Fichero,
    private val storage: SecureStorage,
    /** GET por Tor a privchat.wiki: la respuesta con su código, o null. Bloquea. */
    private val red: (ruta: String) -> TorTransport.RespuestaHttp?,
    private val torEnLinea: () -> Boolean,
    private val despachador: CoroutineDispatcher,
    /** La versión de la imagen en uso. */
    private val enUso: String,
    /** true si la carpeta de la app está en el volumen cifrado. */
    private val conVolumen: Boolean,
) {
    /** Lo que dice `version.json` del live. */
    data class Publicada(val version: String, val fichero: String, val bytes: Long, val sha256: String)

    enum class Motivo { RED, NO_CUADRA, SIN_ESPACIO }

    sealed class Estado {
        object Nada : Estado()
        /** Hay versión nueva. [hechos] > 0: una descarga parada a medias. Sin volumen no es [descargable]. */
        data class Disponible(val version: String, val descargable: Boolean, val hechos: Long, val total: Long) : Estado()
        data class Bajando(val version: String, val hechos: Long, val total: Long, val esperando: Boolean) : Estado()
        data class Comprobando(val version: String) : Estado()
        /** Entera y con la suma publicada: la instala la bienvenida al reiniciar. */
        data class Lista(val version: String) : Estado()
        data class Fallo(val version: String, val motivo: Motivo, val faltanMb: Long = 0) : Estado()
    }

    private val ambito = CoroutineScope(SupervisorJob() + despachador)
    private val cerrojo = Mutex()
    private var trabajo: Job? = null
    /** Hasta dónde ha dejado ESTE proceso el fichero a medias asegurado en el disco (-1: nada todavía). */
    private var asegurado = -1L
    private val _estado = MutableStateFlow<Estado>(Estado.Nada)
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    private fun publicada(): Publicada? =
        runCatching { storage.getSetting(CLAVE_NUEVA) }.getOrNull()?.let { deTexto(it) }?.takeIf { esMasNueva(it.version, enUso) }

    /** Recalcula [estado] con lo guardado y lo que hay en disco. Toca el disco: desde IO. */
    fun refrescar() {
        if (trabajo?.isActive == true) return
        val p = publicada()
        if (p == null) {
            // Nada que bajar (o ya instalada): lo que quede en la carpeta sobra.
            limpiar(null)
            _estado.value = Estado.Nada
            return
        }
        limpiar(p)
        val entera = Fichero(dir, p.fichero).isFile() && Fichero(dir, SUMAS).isFile() && Fichero(dir, FIRMA).isFile()
        val parcial = Fichero(dir, p.fichero + PARCIAL).let { if (it.isFile()) it.length() else 0L }
        _estado.value = when {
            entera -> Estado.Lista(p.version)
            !VersionNuevaPc.avisar(storage) -> Estado.Nada
            parcial == 0L && p.version == runCatching { storage.getSetting(CLAVE_OCULTADA) }.getOrNull() -> Estado.Nada
            else -> Estado.Disponible(p.version, conVolumen, parcial.coerceAtMost(p.bytes), p.bytes)
        }
    }

    /** La persona no quiere seguir viendo esta versión (una más nueva volverá a salir). */
    fun ocultar() {
        publicada()?.let { runCatching { storage.setSetting(CLAVE_OCULTADA, it.version) } }
        refrescar()
    }

    /**
     * Si toca (interruptor encendido y más de un día desde la última vez),
     * pregunta a la web por Tor. Bloquea: desde IO. Un fallo de red no cuenta.
     */
    fun comprobarSiToca() {
        refrescar()
        if (!VersionNuevaPc.avisar(storage)) return
        val ultima = runCatching { storage.getSetting(CLAVE_COMPROBADA) }.getOrNull()?.toLongOrNull() ?: 0L
        if (ultima > 0 && ahoraMs() - ultima < UN_DIA_MS) return
        val cuerpo = red(VersionNuevaPc.RUTA)?.takeIf { it.codigo == 200 }?.cuerpo?.decodeToString() ?: run {
            Log.i(TAG, "La web no contestó por Tor; se probará más tarde")
            return
        }
        procesarRespuesta(cuerpo)
    }

    /** Interpreta `version.json`. Separado de la red para probarlo sin ella. */
    fun procesarRespuesta(cuerpo: String): Boolean {
        val p = deJson(cuerpo) ?: run {
            Log.w(TAG, "version.json ilegible o sin «live»")
            return false
        }
        runCatching {
            storage.setSetting(CLAVE_COMPROBADA, ahoraMs().toString())
            storage.setSetting(CLAVE_NUEVA, if (esMasNueva(p.version, enUso)) aTexto(p) else "")
        }
        refrescar()
        return true
    }

    /** Empieza la descarga o sigue la que estaba a medias. */
    fun descargar() {
        if (!conVolumen) return
        val p = publicada() ?: return
        ambito.launch {
            cerrojo.withLock {
                if (trabajo?.isActive == true || _estado.value is Estado.Lista) return@withLock
                trabajo = ambito.launch {
                    try {
                        bajar(p)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        Log.w(TAG, "Descarga del live fallida", e)
                        _estado.value = Estado.Fallo(p.version, Motivo.RED)
                    }
                }
            }
        }
    }

    /** Para la descarga; lo bajado se queda para seguir después. */
    fun pausar() {
        ambito.launch {
            cerrojo.withLock { trabajo?.let { it.cancel(); it.join() }; trabajo = null }
            refrescar()
        }
    }

    /** Borra lo descargado, entero o a medias. */
    fun descartar() {
        ambito.launch {
            cerrojo.withLock { trabajo?.let { it.cancel(); it.join() }; trabajo = null }
            limpiar(null)
            refrescar()
        }
    }

    // ---------------------------------------------------------------- dentro

    /** Borra de la carpeta lo que no sea de [p] (con null, todo). Solo ficheros: nunca sigue carpetas. */
    private fun limpiar(p: Publicada?) {
        val vivos = if (p == null) emptySet() else setOf(p.fichero, p.fichero + PARCIAL, SUMAS, FIRMA)
        runCatching { dir.hijos()?.forEach { if (it.isFile() && it.name !in vivos) it.delete() } }
    }

    private suspend fun bajar(p: Publicada) = coroutineScope {
        if (!dir.isDirectory()) dir.mkdirs()
        limpiar(p)
        val parcial = Fichero(dir, p.fichero + PARCIAL)
        var hechos = if (parcial.isFile()) parcial.length() else 0L
        if (hechos > p.bytes) { parcial.delete(); hechos = 0 }
        // Un corte a mitad de un trozo: se vuelve al último entero.
        if (hechos < p.bytes && hechos % TROZO != 0L) {
            hechos -= hechos % TROZO
            parcial.recortarA(hechos)
        }
        // Lo que no aseguró este proceso puede no estar en el disco: tras un corte
        // de corriente el fichero conserva su tamaño y el final sale a ceros (medido
        // el 13-12 en la imagen: 24 de 54 MiB). Como cada tanda se asegura antes de
        // seguir, lo dudoso es como mucho la última: se vuelve a bajar.
        if (hechos > 0 && hechos != asegurado) {
            hechos = maxOf(0L, hechos / TROZO * TROZO - PARALELO * TROZO)
            parcial.recortarA(hechos)
            parcial.asegurar()
        }
        asegurado = hechos
        val faltan = p.bytes - hechos + MARGEN_DISCO - dir.usableSpace
        if (faltan > 0) {
            _estado.value = Estado.Fallo(p.version, Motivo.SIN_ESPACIO, (faltan + 1024 * 1024 - 1) / (1024 * 1024))
            return@coroutineScope
        }
        _estado.value = Estado.Bajando(p.version, hechos, p.bytes, esperando = !torEnLinea())

        while (hechos < p.bytes) {
            coroutineContext.ensureActive()
            val base = hechos
            val tanda = (0 until PARALELO).map { base + it.toLong() * TROZO }.filter { it < p.bytes }
            val trozos = tanda.map { desde ->
                val hasta = minOf(desde + TROZO, p.bytes) - 1
                async {
                    pedir(p, base) {
                        red(rutaTrozo(p.fichero, desde, hasta))?.takeIf { it.codigo == 206 && it.cuerpo.size.toLong() == hasta - desde + 1 }?.cuerpo
                    }
                }
            }.awaitAll()
            // En orden: lo que llegó detrás de uno que falló no se escribe.
            for (t in trozos) {
                if (t == null) {
                    parcial.asegurar(); asegurado = hechos
                    _estado.value = Estado.Fallo(p.version, Motivo.RED)
                    return@coroutineScope
                }
                parcial.anadirBytes(t)
                hechos += t.size
                _estado.value = Estado.Bajando(p.version, hechos, p.bytes, esperando = false)
            }
            parcial.asegurar()
            asegurado = hechos
        }

        // Entera: su suma contra la de version.json y la de SHA256SUMS. La firma
        // de SHA256SUMS la comprueba la bienvenida, que es quien instala.
        _estado.value = Estado.Comprobando(p.version)
        val sumas = pedir(p, hechos) { red(RUTA_DESCARGAS + SUMAS)?.takeIf { it.codigo == 200 && it.cuerpo.isNotEmpty() }?.cuerpo }
        val firma = pedir(p, hechos) { red(RUTA_DESCARGAS + FIRMA)?.takeIf { it.codigo == 200 && it.cuerpo.isNotEmpty() }?.cuerpo }
        if (sumas == null || firma == null) { _estado.value = Estado.Fallo(p.version, Motivo.RED); return@coroutineScope }
        val suma = sha256De(parcial)
        if (suma != p.sha256 || sumaPublicada(sumas.decodeToString(), p.fichero) != suma) {
            Log.w(TAG, "La descarga del live no cuadra con lo publicado: se borra")
            limpiar(null)
            _estado.value = Estado.Fallo(p.version, Motivo.NO_CUADRA)
            return@coroutineScope
        }
        Fichero(dir, SUMAS).escribirBytes(sumas)
        Fichero(dir, FIRMA).escribirBytes(firma)
        val entera = Fichero(dir, p.fichero)
        if (entera.exists()) entera.delete()
        if (!parcial.renameTo(entera)) { _estado.value = Estado.Fallo(p.version, Motivo.RED); return@coroutineScope }
        _estado.value = Estado.Lista(p.version)
    }

    /** Una petición con sus reintentos; sin Tor espera sin gastarlos (como los paquetes de idioma). */
    private suspend fun pedir(p: Publicada, hechos: Long, una: () -> ByteArray?): ByteArray? {
        var fallos = 0
        while (fallos < INTENTOS) {
            coroutineContext.ensureActive()
            if (!torEnLinea()) {
                if (_estado.value is Estado.Bajando) _estado.value = Estado.Bajando(p.version, hechos, p.bytes, esperando = true)
                delay(ESPERA_SIN_TOR_MS)
                continue
            }
            val r = runCatching { una() }.getOrNull()
            if (r != null) return r
            fallos++
            delay(ESPERA_REINTENTO_MS * fallos)
        }
        return null
    }

    private suspend fun sha256De(f: Fichero): String {
        val h = HashSha256()
        val bufer = ByteArray(1024 * 1024)
        f.abrirLectura().use { e ->
            while (true) {
                coroutineContext.ensureActive()
                val n = e.read(bufer, 0, bufer.size)
                if (n < 0) break
                if (n > 0) h.update(bufer, 0, n)
            }
        }
        return h.digest().joinToString("") { b -> HEX[(b.toInt() and 0xff) ushr 4].toString() + HEX[b.toInt() and 0xf] }
    }

    companion object {
        private const val TAG = "ActualizacionLive"
        const val CARPETA = "actualizacion-live"
        const val RUTA_DESCARGAS = "/descargas/"
        const val SUMAS = "SHA256SUMS"
        const val FIRMA = "SHA256SUMS.asc"
        const val PARCIAL = ".parcial"
        const val TROZO = 1024L * 1024
        /** Peticiones a la vez: arti deja cuatro al mismo destino; una queda para lo demás. */
        const val PARALELO = 3
        const val MARGEN_DISCO = 64L * 1024 * 1024
        const val INTENTOS = 6
        const val ESPERA_REINTENTO_MS = 2_000L
        const val ESPERA_SIN_TOR_MS = 3_000L
        const val PLAZO_TROZO_MS = 60_000
        private const val UN_DIA_MS = 24L * 60 * 60 * 1000
        private const val HEX = "0123456789abcdef"
        private const val CLAVE_COMPROBADA = "live_version_comprobada"
        private const val CLAVE_NUEVA = "live_version_nueva"
        private const val CLAVE_OCULTADA = "live_version_ocultada"

        /** Dónde dice la imagen qué versión es. */
        const val FICHERO_VERSION = "/etc/privchat-live/version"

        private val NOMBRE = Regex("""^privchat-live-[0-9][0-9A-Za-z.+~-]*-amd64\.iso$""")
        private val VERSION = Regex("""^[0-9]+(\.[0-9]+)*(-[0-9]+)?$""")
        private val SUMA = Regex("""^[0-9a-f]{64}$""")

        fun rutaTrozo(fichero: String, desde: Long, hasta: Long) = "${RUTA_DESCARGAS}t/$fichero/$desde-$hasta"

        /** La versión de la imagen en uso, o null fuera del live. */
        fun versionEnUso(): String? = runCatching {
            Fichero(FICHERO_VERSION).takeIf { it.isFile() }?.abrirLectura()?.use { e ->
                val b = ByteArray(64)
                val n = e.read(b, 0, b.size)
                if (n > 0) b.decodeToString(0, n).trim() else null
            }
        }.getOrNull()?.takeIf { VERSION.matches(it) }

        /**
         * true si [nueva] es mayor que [actual]: número a número y, a igualdad,
         * la revisión de la base («1.27.0-2» > «1.27.0», §10.2).
         */
        fun esMasNueva(nueva: String, actual: String): Boolean {
            if (!VERSION.matches(nueva) || !VERSION.matches(actual)) return false
            fun partes(v: String): Pair<List<Int>, Int> {
                val base = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
                val rev = v.substringAfter('-', "0").toIntOrNull() ?: 0
                return base to rev
            }
            val (n, nr) = partes(nueva)
            val (a, ar) = partes(actual)
            for (i in 0 until maxOf(n.size, a.size)) {
                val x = n.getOrElse(i) { 0 }
                val y = a.getOrElse(i) { 0 }
                if (x != y) return x > y
            }
            return nr > ar
        }

        /** La entrada `live` de `version.json`, o null si falta o no es lo que se espera. */
        fun deJson(json: String): Publicada? {
            val inicio = json.indexOf("\"live\"").takeIf { it >= 0 } ?: return null
            val abre = json.indexOf('{', inicio).takeIf { it >= 0 } ?: return null
            val cierra = json.indexOf('}', abre).takeIf { it >= 0 } ?: return null
            val objeto = json.substring(abre, cierra + 1)
            val bytes = Regex(""""bytes"\s*:\s*([0-9]{1,12})""").find(objeto)?.groupValues?.get(1)?.toLongOrNull() ?: return null
            return validar(
                Preferencias.valorDeJson(objeto, "version") ?: return null,
                Preferencias.valorDeJson(objeto, "fichero") ?: return null,
                bytes,
                Preferencias.valorDeJson(objeto, "sha256") ?: return null,
            )
        }

        private fun validar(version: String, fichero: String, bytes: Long, sha256: String): Publicada? =
            if (VERSION.matches(version) && NOMBRE.matches(fichero) && bytes in MIN_BYTES..MAX_BYTES && SUMA.matches(sha256)) {
                Publicada(version, fichero, bytes, sha256)
            } else {
                null
            }

        private const val MIN_BYTES = 64L * 1024 * 1024
        private const val MAX_BYTES = 8L * 1024 * 1024 * 1024

        private fun aTexto(p: Publicada) = "${p.version}|${p.fichero}|${p.bytes}|${p.sha256}"

        private fun deTexto(t: String): Publicada? {
            val c = t.split('|')
            if (c.size != 4) return null
            return validar(c[0], c[1], c[2].toLongOrNull() ?: return null, c[3])
        }

        /** La suma de [fichero] en un `SHA256SUMS`, o null. */
        fun sumaPublicada(sumas: String, fichero: String): String? =
            sumas.lineSequence().mapNotNull { l ->
                val c = l.trim().split(Regex("""\s+"""))
                if (c.size == 2 && c[1].removePrefix("*") == fichero && SUMA.matches(c[0])) c[0] else null
            }.firstOrNull()
    }
}

/** Añade [datos] al final del fichero; lo crea si no existe. */
expect fun Fichero.anadirBytes(datos: ByteArray)

/** Deja el fichero en sus primeros [largo] bytes. */
expect fun Fichero.recortarA(largo: Long)

/** Obliga a que lo escrito en el fichero esté en el disco antes de volver (fsync). Si no existe, no hace nada. */
expect fun Fichero.asegurar()

/** true si la sesión del live abrió el volumen cifrado (`PRIVCHAT_LIVE_VOLUMEN=1`). */
expect val liveConVolumen: Boolean

/** Reinicia PrivChat Live (la sesión puede, como puede apagar). Falso si no se pudo pedir. */
expect fun liveReiniciar(): Boolean
