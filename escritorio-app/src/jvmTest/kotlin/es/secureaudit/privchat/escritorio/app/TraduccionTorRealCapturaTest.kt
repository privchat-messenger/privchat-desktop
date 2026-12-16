package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La traducción **en la pantalla de verdad y por Tor de verdad**
 * (docs/diseno-traduccion-chats.md §14, F1, «hecho cuando» 1 y 6): dos
 * [ServiciosEscritorio] enteros, cada uno con su arti y su onion. Boris manda
 * a Ana mensajes en ruso y en chino (uno con una dirección de Monero, una
 * cifra y una negación). Ana descarga los idiomas **por Tor desde
 * privchat.wiki**, y la `Conversacion` real se dibuja dos veces: con los
 * chips «Traducir del …», y traducida (con «Traducir siempre este chat», que
 * traduce al pintarse por el mismo camino que el chip). Las capturas quedan en
 * build/capturas-traduccion.
 *
 * No corre sola (sale a la red, baja 336 MiB y tarda unos diez minutos):
 *
 * ```
 * PRIVCHAT_TRADUCCION_TOR=1 gradlew :escritorio-app:jvmTest --tests "*TraduccionTorRealCapturaTest*"
 * ```
 */
class TraduccionTorRealCapturaTest {

    private val salida = File("build/capturas-traduccion").apply { mkdirs() }
    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000

    // Dirección de ejemplo de la documentación de Monero.
    private val xmr = "4AdUndXHHZ6cfufTMvppY6JwXNouMBzSkbLYfpAV5Usx3skxNgYeYTRj5UzqtReoS44qo9mtmXCqY45DJ852K5Jv2684Rge"
    private val ruso = "Завтра я не приду в 18:30. Переведи 300 рублей на $xmr, пожалуйста 🙂"
    private val chino = "明天五点在北站见，别迟到。"

    private fun servicios(raiz: File, nombre: String): ServiciosEscritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la traduccion".toCharArray())
        val sv = ServiciosEscritorio(almacen, displayName = nombre)
        sv.preferencias.condicionesAceptadas = true
        sv.idiomaDeLaApp = { "es" }
        return sv
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) { println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]"); return true }
            if (System.currentTimeMillis() - ultimoPaso > cada) { runCatching(paso); ultimoPaso = System.currentTimeMillis() }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    /** Dibuja [contenido] con tiempo real hasta que [hasta] se cumple (o [segundos]), y guarda el último fotograma. */
    private fun pintar(nombre: String, segundos: Int, hasta: () -> Boolean, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        val escena = ImageComposeScene(width = 900, height = 760, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            var despues = 0
            for (i in 0 until segundos * 20) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(50)
                // Tras cumplirse, un segundo más para que la pantalla lo pinte.
                if (i > 30 && hasta() && ++despues > 20) break
            }
            File(salida, "$nombre.png").writeBytes(png)
            println(">>> captura ${File(salida, "$nombre.png").absolutePath}")
        } finally {
            escena.close()
        }
    }

    @Test
    fun rusoYChinoPorTorTraducidosEnLaConversacionReal() {
        assumeTrue("solo con PRIVCHAT_TRADUCCION_TOR=1", System.getenv("PRIVCHAT_TRADUCCION_TOR") == "1")
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-traduccion-tor").toFile()
        val ana = servicios(raiz, "Ana")
        val boris = servicios(raiz, "Boris")
        try {
            ana.arrancar(); boris.arrancar()
            assertTrue(espera("Tor en los dos", 15) { ana.tor.status.value is TorStatus.Online && boris.tor.status.value is TorStatus.Online })
            assertTrue("sin motor de traducción en esta plataforma", ana.traduccion.disponible)
            assertEquals("es", ana.traduccion.ajustes.value.leerEn)

            // 1. Emparejados, y Boris escribe en ruso, en chino y en español.
            boris.engine.addContactFromInvitation(ana.engine.createInvitation("Boris"), "Ana")
            val a = ana.engine.peerId; val b = boris.engine.peerId
            for (t in listOf(ruso, chino, "Y esto ya está en español, no hace falta traducirlo.")) boris.engine.sendText(a, t)
            fun deBoris() = ana.engine.state.value.messages(b).filter { !it.outgoing }
            assertTrue(espera("Ana recibe los tres mensajes por Tor", 15, paso = { boris.engine.retryNow(a) }) { deBoris().size >= 3 })

            // 2. Sin idiomas: se ofrece, pero falta descargar (y nada se ha bajado solo).
            assertEquals("ru", ana.traduccion.ofrece(ruso, b))
            assertEquals("zh", ana.traduccion.ofrece(chino, b))
            assertEquals(null, ana.traduccion.ofrece("Y esto ya está en español, no hace falta traducirlo.", b))
            assertEquals(listOf("ru", "es"), ana.traduccion.faltan("ru"))
            assertTrue(ana.indiceTraduccion.paquetes().isEmpty())
            val contacto = ana.engine.state.value.contacts.first { it.peerId == b }
            pintar("1-chips-sin-idiomas", 6, { true }) {
                Conversacion(ana, b, esGrupo = false, soloLectura = false, mensajes = ana.engine.state.value.messages(b), contacto = contacto)
            }

            // 3. Los tres idiomas, por Tor desde privchat.wiki, de uno en uno.
            for (idioma in listOf("ru", "es", "zh")) {
                val d0 = System.currentTimeMillis()
                ana.traduccion.descargar(idioma)
                assertTrue("no bajó $idioma: ${ana.traduccion.estadoIdioma(idioma)}", espera("descarga de $idioma por Tor", 25) {
                    val e = ana.traduccion.estadoIdioma(idioma)
                    assertFalse("falló $idioma: $e", e is GestorModelos.Estado.Fallo)
                    e is GestorModelos.Estado.Listo
                })
                println(">>> $idioma: 112 MiB en ${(System.currentTimeMillis() - d0) / 1000} s")
            }

            // 4. «Traducir siempre este chat»: se traduce al pintarse la pantalla real.
            ana.traduccion.ponerSiempre(b, true)
            fun guardadas() = ana.traduccion.guardadas(b)
            pintar("2-traducido", 90, { guardadas().size >= 2 }) {
                Conversacion(ana, b, esGrupo = false, soloLectura = false, mensajes = ana.engine.state.value.messages(b), contacto = contacto)
            }
            val g = guardadas()
            for (t in g.values) println(">>> ${t.origen}→${t.idioma} avisos=${t.avisos}: ${t.texto}")
            assertEquals("las dos traducciones guardadas", 2, g.size)
            val delRuso = g.values.first { it.origen == "ru" }
            assertTrue("la dirección de Monero tiene que salir idéntica: ${delRuso.texto}", delRuso.texto.contains(xmr))
            assertTrue("las cifras", delRuso.texto.contains("18:30") && delRuso.texto.contains("300"))
            assertTrue("el emoji", delRuso.texto.contains("🙂"))
            assertEquals("sin aviso de cifras ni de negación: ${delRuso.texto}", 0, delRuso.avisos)
            assertEquals(IndiceTraduccion.TIPO_TEXTO, delRuso.tipo)
            // El original no se toca.
            assertTrue(deBoris().any { it.body == ruso } && deBoris().any { it.body == chino })
            // El de español no se traduce.
            assertTrue(g.values.none { it.origen == "es" })

            // 5. Al volver a abrir: lo traducido sale de la base, sin traducir otra vez.
            pintar("3-reabierto", 5, { true }) {
                Conversacion(ana, b, esGrupo = false, soloLectura = false, mensajes = ana.engine.state.value.messages(b), contacto = contacto)
            }
        } finally {
            runCatching { boris.close() }
            runCatching { ana.close() }
            raiz.deleteRecursively()
        }
    }
}
