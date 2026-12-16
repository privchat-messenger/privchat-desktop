package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EmpezarDirectoCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.chat.FaseVerDirecto
import es.secureaudit.privchat.chat.SubtitulosVer
import es.secureaudit.privchat.chat.VerDirectoCanal
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.DescodificadorVoz
import es.secureaudit.privchat.llamada.MediosLlamada
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusEncoder
import io.github.jaredmdobson.concentus.OpusSignal
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/**
 * **Los subtítulos de un directo de canal, de verdad** (docs/diseno-traduccion-chats.md
 * §10, F4, «hecho cuando»): dos escritorios enteros con su Tor. Ana emite en su
 * canal un directo de voz cuyo «micrófono» es **voz humana grabada** (un WAV de
 * 16 kHz, frases de FLEURS en inglés) pasada por el Opus de la app; Bruno baja
 * por Tor el paquete de voz y el español, entra, pone los subtítulos y se mira
 * **su pantalla** (la de la app, pintada sin ventana).
 *
 * Primero con «Leer en» español (transcribe y traduce cada trozo); luego con
 * «Leer en» inglés (solo transcribe: lo que sale se puede comparar con lo que
 * se dijo). Apunta cada línea, cuándo salió y con cuánto retraso.
 *
 * ```
 * PRIVCHAT_SUBTITULOS_TOR=<carpeta> PRIVCHAT_SUBTITULOS_WAV=<voz.wav> gradlew :escritorio-app:jvmTest --tests "*SubtitulosDirectoTorRealTest*"
 * ```
 */
class SubtitulosDirectoTorRealTest {

    /** Micro: un WAV (PCM de 16 bits, mono, 16 kHz) con el Opus de la app, en bucle. Altavoz: se tira lo que suena. */
    internal class MediosWav(val pcm: ShortArray?) : MediosLlamada {
        @Volatile private var vivo = false
        private val vuelta = AtomicInteger()

        /** Una llamada 1:1: el micro es el WAV (o nada) y lo que suena se pide cada 20 ms y se tira. */
        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
            arrancar(alTrama) { if (sacarTrama() == null) huecos.incrementAndGet() else sonadas.incrementAndGet(); ShortArray(0) }
        }

        /** En una llamada: tramas que sonaron y huecos (pérdidas ocultadas), para comparar con y sin subtítulos. */
        val sonadas = AtomicInteger()
        val huecos = AtomicInteger()

        override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
            arrancar(alTrama, sacarPcm)
            return true
        }

        override fun empezarEscucha(sacarPcm: () -> ShortArray): Boolean {
            arrancar(null, sacarPcm)
            return true
        }

        private fun arrancar(alTrama: ((ByteArray) -> Unit)?, sacarPcm: () -> ShortArray) {
            val mia = vuelta.incrementAndGet()
            vivo = true
            if (alTrama != null && pcm != null) thread(name = "directo-wav-micro", isDaemon = true) {
                val cod = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply {
                    setBitrate(12_000); setUseVBR(false); setUseDTX(false); setSignalType(OpusSignal.OPUS_SIGNAL_VOICE)
                }
                val trama = ShortArray(320)
                val salida = ByteArray(256)
                var pos = 0
                val inicio = System.nanoTime()
                var n = 0L
                while (vivo && vuelta.get() == mia) {
                    for (i in trama.indices) {
                        trama[i] = pcm[pos]
                        pos = (pos + 1) % pcm.size
                    }
                    val largo = cod.encode(trama, 0, trama.size, salida, 0, salida.size)
                    if (largo > 0) alTrama(salida.copyOf(largo))
                    n++
                    val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
            thread(name = "directo-wav-altavoz", isDaemon = true) {
                val inicio = System.nanoTime()
                var n = 0L
                while (vivo && vuelta.get() == mia) {
                    sacarPcm()
                    n++
                    val espera = (inicio + n * 20_000_000L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            }
        }

        override fun descodificador(): DescodificadorVoz = MediosLlamadaJvm().descodificador()
        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() {
            vivo = false
            vuelta.incrementAndGet()
        }
    }

    private val t0 = System.currentTimeMillis()
    private lateinit var carpeta: File

    private fun paso(linea: String) {
        val l = "[t=${(System.currentTimeMillis() - t0) / 1000} s] $linea"
        println(">>> $l")
        runCatching { File(carpeta, "pasos.txt").appendText(l + "\n") }
    }

    private fun espera(que: String, segundos: Long, empujar: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            if (System.currentTimeMillis() - ultimo > 5_000) {
                runCatching(empujar)
                ultimo = System.currentTimeMillis()
            }
            Thread.sleep(250)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return false
    }

    private fun nodo(raiz: File, nombre: String, pcm: ShortArray?): ServiciosEscritorio {
        val almacen = AlmacenEscritorio.estrenar(File(raiz, nombre).apply { mkdirs() }, "una frase larga de prueba para los subtitulos".toCharArray())
        val s = ServiciosEscritorio(almacen, displayName = nombre)
        s.preferencias.condicionesAceptadas = true
        s.preferencias.avisoDirectoCanalVisto = true
        val medios = MediosWav(pcm)
        s.mediosLlamada = { medios }
        return s
    }

    private inner class Pantalla(ancho: Int, alto: Int, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        private val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
            TemaPrivChat {
                androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = androidx.compose.material3.MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize()) { contenido() }
                }
            }
        }
        private var reloj = 0L

        fun captura(nombre: String, ms: Long = 600) {
            var png = ByteArray(0)
            val hasta = System.currentTimeMillis() + ms
            while (System.currentTimeMillis() < hasta) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
            }
            File(carpeta, "$nombre.png").writeBytes(png)
        }

        fun cerrar() = escena.close()
    }

    private fun leerWav(f: File): ShortArray {
        val b = f.readBytes()
        var pos = 12
        while (pos + 8 <= b.size) {
            val n = ByteBuffer.wrap(b, pos + 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
            if (String(b, pos, 4) == "data") {
                val largo = minOf(n, b.size - pos - 8)
                val s = ShortArray(largo / 2)
                ByteBuffer.wrap(b, pos + 8, largo).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(s)
                return s
            }
            pos += 8 + n + (n and 1)
        }
        error("WAV sin datos")
    }

    /** Mira [segundos] los subtítulos de Bruno: apunta cada línea que sale, con su retraso, y hace tres capturas con texto. */
    private fun mirar(bruno: ServiciosEscritorio, pantalla: Pantalla, etiqueta: String, segundos: Int): List<String> {
        val lineas = ArrayList<String>()
        var ultima = ""
        var capturas = 0
        var peorTrozo = 0L
        var peorRetraso = 0L
        val fin = System.currentTimeMillis() + segundos * 1000L
        while (System.currentTimeMillis() < fin) {
            val v = bruno.directosCanal.estado.value as? EstadoDirectoCanal.Viendo ?: break
            if (v.subtitulo != ultima) {
                ultima = v.subtitulo
                if (ultima.isNotEmpty()) {
                    val m = bruno.directosCanal.medidaSubtitulos()
                    lineas.add(ultima)
                    peorTrozo = maxOf(peorTrozo, m?.ultimoTrozoMs ?: 0)
                    peorRetraso = maxOf(peorRetraso, m?.retrasoLineaMs ?: 0)
                    paso("$etiqueta | trozo ${m?.ultimoTrozoMs} ms, retraso ${m?.retrasoLineaMs} ms, saltados ${m?.saltados} | $ultima")
                    if (capturas < 3 && lineas.size in setOf(2, 5, 8)) pantalla.captura("$etiqueta-${++capturas}")
                }
            }
            Thread.sleep(100)
        }
        paso("METRICA $etiqueta.lineas = ${lineas.size} en $segundos s; peor trozo $peorTrozo ms; peor retraso $peorRetraso ms; saltados ${bruno.directosCanal.medidaSubtitulos()?.saltados}; trozos ${bruno.directosCanal.medidaSubtitulos()?.trozos}; vacíos ${bruno.directosCanal.medidaSubtitulos()?.vacios}")
        File(carpeta, "$etiqueta.txt").writeText(lineas.joinToString("\n"))
        return lineas
    }

    @Test
    fun unDirectoPorTorConSubtitulosEnPantalla() {
        val destino = System.getenv("PRIVCHAT_SUBTITULOS_TOR")?.takeIf { it.isNotBlank() }
        val wav = System.getenv("PRIVCHAT_SUBTITULOS_WAV")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_SUBTITULOS_TOR=<carpeta> y PRIVCHAT_SUBTITULOS_WAV=<voz.wav>", destino != null && wav?.isFile == true)
        carpeta = File(destino!!).apply { mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-subtitulos").toFile()
        val voz = leerWav(wav!!)
        val ana = nodo(raiz, "Ana", voz)
        val bruno = nodo(raiz, "Bruno", null)
        var pantalla: Pantalla? = null
        try {
            ana.arrancar()
            bruno.arrancar()
            assertTrue(espera("los dos con Tor en línea", 300) { ana.tor.status.value is TorStatus.Online && bruno.tor.status.value is TorStatus.Online })
            val canal = ana.canales.crearCanal("Radio del barrio", "Lo que pasa, contado")
            ana.canales.publicar(canal, "Esta tarde hablamos en directo.")
            var inv: Canal.Invitacion? = null
            assertTrue(espera("el canal de Ana publicado", 300, { ana.canales.arrancarServicios() }) { ana.canales.invitacionDe(canal)?.also { inv = it } != null })
            assertEquals(canal, bruno.canales.suscribirse(Canal.encodeInvitacion(inv!!)))
            assertTrue(espera("Bruno lee el canal por Tor", 600, { bruno.canales.sondear(canal) }) { (bruno.canales.state.value.suscrito(canal)?.posts?.size ?: 0) >= 1 })

            // Ana emite (solo voz). Bruno entra y, sin el paquete, los subtítulos dicen que falta.
            assertEquals(EmpezarDirectoCanal.HECHO, ana.directosCanal.empezar(canal, false, "Directo. Hace falta una versión más nueva de PrivChat para oírlo."))
            assertTrue(espera("el directo de Ana, emitiendo", 300) { (ana.directosCanal.estado.value as? EstadoDirectoCanal.Emitiendo)?.preparando == false })
            fun registro() = bruno.canales.state.value.suscrito(canal)?.posts?.mapNotNull { DirectosCanal.registroDe(it) }?.lastOrNull { DirectosCanal.enVivo(it, System.currentTimeMillis()) }
            assertTrue(espera("Bruno ve el directo en el canal", 600, { bruno.canales.sondear(canal) }) { registro() != null })
            assertEquals(VerDirectoCanal.HECHO, bruno.directosCanal.entrar(canal, registro()!!))
            fun viendo() = bruno.directosCanal.estado.value as? EstadoDirectoCanal.Viendo
            assertTrue(espera("a Bruno le suena", 600) { viendo()?.fase == FaseVerDirecto.SONANDO })
            pantalla = Pantalla(900, 700) {
                val estado by bruno.canales.state.collectAsState()
                estado.suscrito(canal)?.let { PanelCanalSuscrito(bruno, it) }
            }
            pantalla.captura("1-sin-subtitulos")
            assertEquals("nada se ha bajado solo", SubtitulosVer.FALTA_PAQUETE, bruno.directosCanal.subtitulos(true))
            assertEquals(SubtitulosVer.FALTA_PAQUETE, viendo()!!.subtitulos)
            pantalla.captura("2-falta-el-paquete")
            assertEquals(SubtitulosVer.APAGADOS, bruno.directosCanal.subtitulos(false))

            // El paquete de voz y el español, por Tor, con el directo sonando.
            val d0 = System.currentTimeMillis()
            bruno.traduccion.descargarVoz()
            assertTrue(espera("paquete de voz (64 MiB) por Tor", 1_500) { bruno.traduccion.modelos.listo(ModelosConocidos.ID_VOZ) })
            paso("METRICA descarga_voz_s = ${(System.currentTimeMillis() - d0) / 1000}")
            assertEquals("el directo ha seguido sonando mientras bajaba", FaseVerDirecto.SONANDO, viendo()!!.fase)

            // El motor, a solas, con cinco segundos del mismo audio: si esto no da texto, el fallo no es del directo.
            val cinco = FloatArray(16_000 * 5) { voz[16_000 * 2 + it] / 32768f }
            val solo = kotlinx.coroutines.runBlocking { bruno.traduccion.transcribir("sonda", guardar = false) { cinco } }
            paso("SONDA motor a solas: ${solo::class.simpleName} ${(solo as? es.secureaudit.p2pmsg.traduccion.ServicioTraduccion.ResultadoVoz.Hecha)?.transcripcion?.texto}")

            // 1. «Leer en» inglés: solo se transcribe, y se puede comparar con lo dicho.
            bruno.traduccion.cambiar { it.copy(leerEn = "en") }
            assertEquals(SubtitulosVer.ACTIVOS, bruno.directosCanal.subtitulos(true))
            val originales = mirar(bruno, pantalla, "3-original", 90)
            assertTrue("salen líneas (${originales.size})", originales.size >= 6)
            assertEquals(SubtitulosVer.ACTIVOS, viendo()!!.subtitulos)

            // 2. Quitarlos: la línea se va.
            assertEquals(SubtitulosVer.APAGADOS, bruno.directosCanal.subtitulos(false))
            assertTrue(espera("sin subtítulos no queda línea", 5) { viendo()?.subtitulo == "" })
            pantalla.captura("4-quitados")

            // 3. El español, por Tor, y «Leer en» español: cada trozo se transcribe y se traduce.
            bruno.traduccion.descargar("es")
            assertTrue(espera("español (112 MiB) por Tor", 1_800) { bruno.traduccion.estadoIdioma("es") is GestorModelos.Estado.Listo })
            assertEquals("el directo ha seguido sonando mientras bajaba", FaseVerDirecto.SONANDO, viendo()!!.fase)
            bruno.traduccion.cambiar { it.copy(leerEn = "es") }
            assertEquals(SubtitulosVer.ACTIVOS, bruno.directosCanal.subtitulos(true))
            val traducidas = mirar(bruno, pantalla, "5-traducido", 90)
            assertEquals("no se han apagado solos", SubtitulosVer.ACTIVOS, viendo()!!.subtitulos)
            assertTrue("salen líneas (${traducidas.size})", traducidas.size >= 6)

            // Nada se guarda: ni la transcripción ni la traducción de un directo.
            assertNull(bruno.traduccion.transcrita("directo"))
            assertTrue("ninguna traducción guardada", bruno.traduccion.guardadasConPrefijo("directo").isEmpty())
            assertEquals("Bruno no ha rechazado nada", 0, viendo()!!.rechazados)

            ana.directosCanal.terminar()
            assertTrue(espera("a Bruno se le acaba", 120) { bruno.directosCanal.estado.value is EstadoDirectoCanal.Libre })
            pantalla.captura("6-terminado")
            paso("resultado = OK")
        } finally {
            runCatching { pantalla?.cerrar() }
            runCatching { ana.close() }
            runCatching { bruno.close() }
            raiz.deleteRecursively()
        }
    }
}
