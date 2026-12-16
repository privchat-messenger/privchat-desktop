package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.traduccion.ServicioTraduccion
import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * Este árbol (con la traducción) hablando **por Tor real con una versión
 * publicada**, que no sabe nada de traducir (docs/diseno-traduccion-chats.md
 * §14, F1, «hecho cuando» 4: el cable no cambia). El otro lado es el
 * `privchat-bot` publicado en la web, arrancado aparte; aquí se le añade con
 * su invitación, se le escribe (y tiene que constar su ACK), se espera su
 * respuesta en ruso y se traduce con el idioma bajado por Tor.
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*TraduccionConPublicadaTorRealTest*" -Dprivchat.interop=publicada -Dprivchat.interop.dir=C:\tmp\carpeta-con-invitacion.txt
 * ```
 *
 * En la carpeta: `invitacion.txt` (la del bot). La prueba deja `escrito.txt`
 * cuando su mensaje está entregado, que es la señal para que el otro conteste.
 */
class TraduccionConPublicadaTorRealTest {

    @Test
    fun laVersionPublicadaYEstaSeHablanYLoSuyoSeTraduce() {
        assumeTrue("se pide con -Dprivchat.interop=publicada", System.getProperty("privchat.interop") == "publicada")
        val carpeta = File(System.getProperty("privchat.interop.dir") ?: error("falta -Dprivchat.interop.dir"))
        val minutos = System.getProperty("privchat.interop.minutos")?.toLongOrNull() ?: 30L
        val invitacion = File(carpeta, "invitacion.txt").readText().trim()
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val dir = Files.createTempDirectory("privchat-publicada").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la interop".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = "Nueva")
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            fun espera(que: String, paso: () -> Unit = {}, condicion: () -> Boolean) {
                var ultimo = 0L
                while (System.currentTimeMillis() < limite && !condicion()) {
                    if (System.currentTimeMillis() - ultimo > 10_000) { runCatching(paso); ultimo = System.currentTimeMillis() }
                    Thread.sleep(1_000)
                }
                assertTrue("tiempo agotado: $que", condicion())
                println("[nueva] OK: $que")
            }
            espera("Tor publicado") { servicios.tor.status.value is TorStatus.Online }
            val e = servicios.engine
            val peer = e.addContactFromInvitation(invitacion, "Publicada")
            val saludo = "Hola desde la versión con traducción"
            e.sendText(peer, saludo)
            espera("la publicada confirma (ACK) lo nuestro", paso = { e.retryNow(peer) }) {
                e.state.value.messages(peer).any { it.outgoing && it.body == saludo && it.state.name == "ACKED" }
            }
            File(carpeta, "escrito.txt").writeText("ok")
            fun entrantes() = e.state.value.messages(peer).filter { !it.outgoing }
            espera("llega lo de la publicada") { entrantes().isNotEmpty() }
            val m = entrantes().first()
            println("[nueva] ENTRANTE: ${m.body}")
            val t = servicios.traduccion
            assertEquals("ru", t.ofrece(m.body, peer))
            for (idioma in t.faltan("ru")) {
                t.descargar(idioma)
                espera("descarga de $idioma por Tor") { t.estadoIdioma(idioma) is GestorModelos.Estado.Listo }
            }
            val r = runBlocking { t.traducir(m.id, IndiceTraduccion.TIPO_TEXTO, m.body, "ru") }
            println("[nueva] TRADUCCION: $r")
            assertTrue("no tradujo: $r", r is ServicioTraduccion.Resultado.Hecha)
            // Traducir no manda nada: el otro lado no recibe nada nuevo (lo comprueba quien lo conduce).
            Thread.sleep(20_000)
            assertEquals("solo salió nuestro saludo", 1, e.state.value.messages(peer).count { it.outgoing })
        } finally {
            servicios.close()
            dir.deleteRecursively()
        }
    }
}
