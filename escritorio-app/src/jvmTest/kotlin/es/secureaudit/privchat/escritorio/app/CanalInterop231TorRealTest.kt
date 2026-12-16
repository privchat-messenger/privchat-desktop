package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.privchat.chat.Canales
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EmpezarDirectoCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.llamada.MediosLlamada
import es.secureaudit.privchat.llamada.TurnoDeVoz
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.concurrent.thread

/**
 * **Los canales, con los binarios publicados de la 2.31.0 al otro lado y por
 * Tor**, en los dos sentidos (fase 5 de
 * docs/diseno-llamadas-grupo-y-directos.md; el otro extremo es
 * `pruebas/interop-231/Canal231.kt`, en su propio proceso):
 *
 * - **lector viejo, emisor nuevo**: un lector con la 2.31.0 lee un canal de
 *   este árbol antes, durante y después de un directo. Tiene que ver la línea
 *   de texto del aviso, «⚠» donde van los dos registros que no conoce, y todo
 *   lo demás como siempre, sin romperse ni dejar de sondear;
 * - **lector nuevo, publicador viejo**: este árbol lee un canal publicado con
 *   la 2.31.0: sus publicaciones, y las de después de que rote su clave.
 *
 * ```
 * pruebas/interop-231/compilar.sh <trabajo> Canal231.kt
 * pruebas/interop-231/correr.sh <trabajo> <buzon> Canal231Kt &
 * PRIVCHAT_CANAL_231_BUZON=<buzon> gradlew :escritorio-app:jvmTest --tests "*CanalInterop231TorRealTest*"
 * ```
 */
class CanalInterop231TorRealTest {

    /** Un micro que da tramas del tamaño de las de Opus; nadie las oye aquí. */
    private class Micro : MediosLlamada {
        @Volatile private var vivo = false
        override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) = error("no se usa")
        override fun empezarMezcla(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarPcm: () -> ShortArray): Boolean {
            vivo = true
            thread(isDaemon = true) {
                while (vivo) {
                    alTrama(ByteArray(30) { 5 })
                    Thread.sleep(20)
                }
            }
            return true
        }
        override fun silenciar(si: Boolean) {}
        override fun distorsion(si: Boolean) {}
        override fun parar() { vivo = false }
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private lateinit var informe: File
    private val metricas = StringBuilder()

    private fun paso(linea: String) {
        println(">>> $linea")
        runCatching { File(informe, "pasos.txt").appendText("[t=${s()} s] $linea\n") }
    }

    private fun metrica(clave: String, valor: Any) {
        paso("METRICA $clave = $valor")
        metricas.appendLine("$clave = $valor")
    }

    private fun espera(que: String, segundos: Long, cada: Long = 5_000, empujar: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            if (System.currentTimeMillis() - ultimo > cada) {
                runCatching(empujar)
                ultimo = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return runCatching(condicion).getOrDefault(false)
    }

    @Test
    fun unLectorYUnPublicadorDeLa231SiguenIgualConElDirectoDeCanal() {
        val buzonEnv = System.getenv("PRIVCHAT_CANAL_231_BUZON")
        assumeTrue("solo con PRIVCHAT_CANAL_231_BUZON=<carpeta compartida con Canal231Kt>", !buzonEnv.isNullOrBlank())
        val buzon = File(buzonEnv!!).apply { mkdirs() }
        informe = File("build/canal-231").apply { deleteRecursively(); mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-canal-231").toFile()
        val tor = TorTransport(File(raiz, "tor_state"), File(raiz, "tor_cache"), File(raiz, "tor_hsid.bin"), ByteArray(32) { 3 })
        val storage = SecureStorage(AlmacenJdbc.abrir(File(raiz, "privchat.db").absolutePath, "clave-de-prueba".toCharArray()))
        val canales = Canales(File(raiz, "canales"), storage, tor, ByteArray(32) { 1 }).also { tor.manejadorCanales = it::servir }
        val micro = Micro()
        // Fase 7: con PRIVCHAT_CANAL_231_VIDEO=1 el directo lleva vídeo (H.264 de la app, sin webcam). Al lector de la 2.31.0
        // le tiene que dar igual: ve la misma línea de aviso y un «⚠» por registro, y no pide nada al onion del directo.
        val conVideo = System.getenv("PRIVCHAT_CANAL_231_VIDEO") == "1"
        val video = if (conVideo) VideoSintetico(2) else null
        val directos = DirectosCanal(canales, File(raiz, "directos"), tor, { micro }, TurnoDeVoz(), mediosVideo = { video }).also { canales.directos = it }
        fun viejo() = File(buzon, "viejo-eventos.txt").takeIf { it.exists() }?.readLines().orEmpty()
        fun lecturasDelViejo() = viejo().filter { it.startsWith("lectura ") }
        val aviso = "🔴 Directo. Hace falta una versión más nueva de PrivChat para verlo."
        try {
            assertTrue("Tor en línea", tor.start() is TorStatus.Online)
            // ---- Lector viejo, emisor nuevo ----
            val mio = canales.crearCanal("Canal nuevo", "árbol de la fase 5")
            canales.publicar(mio, "nuevo 1")
            File(buzon, "invitacion-canal-nuevo.txt.tmp").writeText(Canal.encodeInvitacion(canales.invitacionDe(mio)!!))
            File(buzon, "invitacion-canal-nuevo.txt.tmp").renameTo(File(buzon, "invitacion-canal-nuevo.txt"))
            assertTrue("el lector de la 2.31.0 lee la primera publicación", espera("el viejo lee «nuevo 1»", 900) { lecturasDelViejo().any { it.endsWith("texto=nuevo 1") } })

            assertEquals(EmpezarDirectoCanal.HECHO, directos.empezar(mio, true, aviso, conVideo))
            assertTrue(espera("el directo emite", 300) { (directos.estado.value as? EstadoDirectoCanal.Emitiendo)?.preparando == false })
            metrica("directo.con_video", (directos.estado.value as EstadoDirectoCanal.Emitiendo).conVideo)
            if (conVideo) {
                assertTrue("emite con vídeo y con la cámara encendida", (directos.estado.value as EstadoDirectoCanal.Emitiendo).let { it.conVideo && it.camara })
                val registro = canales.state.value.propio(mio)!!.publicaciones.mapNotNull { p -> DirectosCanal.registroDe(p)?.let { p.media!!.size to it } }.last()
                metrica("directo.bytes_del_registro", registro.first)
                assertEquals("el registro de un directo con vídeo mide 92 B", 92, registro.first)
                assertTrue(registro.second.conVideo)
                assertTrue(espera("salen segmentos con vídeo", 120) { (directos.estado.value as? EstadoDirectoCanal.Emitiendo)?.segmentos ?: 0 >= 1 && video!!.emitidos.get() > 100 })
            }
            assertTrue("el viejo recibe la línea de aviso", espera("el viejo ve la línea de aviso del directo", 300) { lecturasDelViejo().any { it.contains("texto=$aviso") } })
            canales.publicar(mio, "nuevo durante el directo")
            assertTrue(espera("el viejo lee lo publicado durante el directo", 300) { lecturasDelViejo().any { it.endsWith("texto=nuevo durante el directo") } })
            espera("se emiten al menos tres segmentos", 120) { ((directos.estado.value as? EstadoDirectoCanal.Emitiendo)?.segmentos ?: 0) >= 3 }
            directos.terminar()
            canales.publicar(mio, "nuevo despues")
            assertTrue(espera("el viejo lee lo publicado después del directo", 300) { lecturasDelViejo().any { it.endsWith("texto=nuevo despues") } })

            val textos = lecturasDelViejo().map { it.substringAfter("texto=") }
            metrica("viejo.lo_que_pinta_del_canal_nuevo", textos.joinToString(" | "))
            assertEquals(
                "lo que pinta la 2.31.0: lo de siempre, la línea de aviso, y «⚠» donde van los dos registros del directo",
                listOf("nuevo 1", aviso, "⚠", "nuevo durante el directo", "⚠", "nuevo despues"), textos,
            )
            assertFalse("el viejo no ha dado ningún error", viejo().any { it.startsWith("ERROR") })
            assertFalse("ni ha visto la clave caducada ni la historia recortada", viejo().any { it.startsWith("AVISO") })

            // ---- Lector nuevo, publicador viejo ----
            assertTrue("el publicador de la 2.31.0 deja su invitación", espera("invitación del canal viejo", 900) { File(buzon, "invitacion-canal-viejo.txt").exists() })
            val suyo = canales.suscribirse(File(buzon, "invitacion-canal-viejo.txt").readText().trim())
            fun leidos() = canales.state.value.suscrito(suyo)?.posts?.map { it.texto }.orEmpty()
            assertTrue("se leen sus dos publicaciones", espera("el nuevo lee el canal del viejo", 600, empujar = { canales.sondear(suyo) }) { leidos() == listOf("viejo 1", "viejo 2") })
            assertEquals("Canal de la 2.31.0", canales.state.value.suscrito(suyo)!!.nombreOficial)
            File(buzon, "orden-publicar-viejo_3").writeText("")
            assertTrue(espera("el nuevo lee «viejo 3»", 600, empujar = { canales.sondear(suyo) }) { leidos().lastOrNull() == "viejo 3" })
            // Rota su clave: quien ya leía deriva la nueva solo.
            File(buzon, "orden-rotar").writeText("")
            assertTrue("tras rotar la clave se sigue leyendo", espera("el nuevo lee «viejo tras rotar»", 600, empujar = { canales.sondear(suyo) }) { leidos().lastOrNull() == "viejo tras rotar" })
            val s = canales.state.value.suscrito(suyo)!!
            metrica("nuevo.lo_que_lee_del_canal_viejo", leidos().joinToString(" | "))
            assertEquals(listOf("viejo 1", "viejo 2", "viejo 3", "viejo tras rotar"), leidos())
            assertFalse(s.claveCaducada || s.historiaRecortada || s.inalcanzable)
            assertFalse("el viejo sigue sin errores", viejo().any { it.startsWith("ERROR") })
            metrica("resultado", "OK")
        } finally {
            File(buzon, "fin").writeText("")
            File(informe, "metricas.txt").writeText(metricas.toString())
            runCatching { File(buzon, "viejo-eventos.txt").copyTo(File(informe, "extremo-2.31.0-eventos.txt"), overwrite = true) }
            runCatching { directos.cerrar() }
            runCatching { tor.stop() }
            runCatching { storage.close() }
            raiz.deleteRecursively()
        }
    }
}
