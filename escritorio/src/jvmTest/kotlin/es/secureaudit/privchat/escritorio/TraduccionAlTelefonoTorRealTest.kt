package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * El lado que **escribe** en la prueba de la traducción en un teléfono o en
 * otra app (docs/diseno-traduccion-chats.md §14, F1, «hecho cuando» 1): un
 * escritorio de prueba que deja su **enlace de invitación** en
 * `<perfil>/enlace.txt`, espera a que el otro lo abra y le añada, y le manda
 * **por Tor real** un mensaje en ruso (con una dirección de Monero, una cifra
 * y una negación), otro en chino y otro en español. Exige el ACK de los tres.
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*TraduccionAlTelefonoTorRealTest*" -Dprivchat.interop=traduccion -Dprivchat.interop.dir=C:\tmp\boris
 * ```
 *
 * Con el perfil ya emparejado (segunda vuelta) no espera a nadie: manda otra vez.
 */
class TraduccionAlTelefonoTorRealTest {

    @Test
    fun rusoYChinoAQuienAbraElEnlace() {
        assumeTrue("se pide con -Dprivchat.interop=traduccion", System.getProperty("privchat.interop") == "traduccion")
        val dir = File(System.getProperty("privchat.interop.dir") ?: error("falta -Dprivchat.interop.dir"))
        val minutos = System.getProperty("privchat.interop.minutos")?.toLongOrNull() ?: 30L
        val frase = "una frase larga de prueba para la traduccion".toCharArray()
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        dir.mkdirs()
        val almacen = if (AlmacenEscritorio.existe(dir)) AlmacenEscritorio.abrir(dir, frase) else AlmacenEscritorio.estrenar(dir, frase)
        val servicios = ServiciosEscritorio(almacen, displayName = "Boris")
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            while (System.currentTimeMillis() < limite && servicios.tor.status.value !is TorStatus.Online) Thread.sleep(2_000)
            assertTrue("Tor no publicó: ${servicios.tor.status.value}", servicios.tor.status.value is TorStatus.Online)
            val e = servicios.engine
            if (e.state.value.contacts.isEmpty()) {
                e.createInvitation("Ana")
                val enlace = e.invitationLink(e.state.value.invitations.last().inviteId, "es")
                File(dir, "enlace.txt").writeText(enlace)
                println("[boris] ENLACE en ${File(dir, "enlace.txt").absolutePath} (${enlace.length} caracteres)")
            }
            while (System.currentTimeMillis() < limite && e.state.value.contacts.isEmpty()) Thread.sleep(2_000)
            val peer = e.state.value.contacts.firstOrNull()?.peerId
            assertTrue("nadie abrió el enlace en $minutos min", peer != null)
            println("[boris] contacto: $peer")
            val textos = listOf(RUSO, CHINO, "Y esto ya está en español, no hace falta traducirlo.")
            for (t in textos) e.sendText(peer!!, t)
            var entregados = 0
            while (System.currentTimeMillis() < limite && entregados < textos.size) {
                Thread.sleep(5_000)
                e.retryNow(peer!!)
                val idos = e.state.value.messages(peer).filter { it.outgoing && it.state.name == "ACKED" }.map { it.body }
                entregados = textos.count { t -> idos.count { it == t } >= 1 }
            }
            println("[boris] ENTREGADOS (ACK): $entregados de ${textos.size}")
            assertTrue("solo llegaron $entregados", entregados == textos.size)
            // Un rato más en línea, por si el otro contesta o pide algo.
            Thread.sleep(20_000)
            for (m in e.state.value.messages(peer!!).filter { !it.outgoing }) println("[boris] ENTRANTE: ${m.body}")
        } finally {
            servicios.close()
        }
    }

    companion object {
        // Dirección de ejemplo de la documentación de Monero.
        const val XMR = "4AdUndXHHZ6cfufTMvppY6JwXNouMBzSkbLYfpAV5Usx3skxNgYeYTRj5UzqtReoS44qo9mtmXCqY45DJ852K5Jv2684Rge"
        const val RUSO = "Завтра я не приду в 18:30. Переведи 300 рублей на $XMR, пожалуйста 🙂"
        const val CHINO = "明天五点在北站见，别迟到。"
    }
}
