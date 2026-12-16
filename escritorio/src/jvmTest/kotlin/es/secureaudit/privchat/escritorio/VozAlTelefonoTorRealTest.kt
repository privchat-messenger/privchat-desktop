package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.traduccion.AudioVoz
import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * El lado que **habla** en la prueba de transcribir notas de voz
 * (docs/diseno-traduccion-chats.md §14, F2, «hecho cuando» 1–4): un escritorio
 * de prueba que deja su enlace de invitación en `<perfil>/enlace.txt`, espera
 * a que el otro le añada y le manda **por Tor real**, como notas de voz, los
 * Ogg Opus de `-Dprivchat.interop.notas=<carpeta>` (voz humana grabada, la
 * misma distorsionada, silencio), en orden alfabético. Exige el ACK de todas.
 *
 * Con `-Dprivchat.interop.frase=grupo` manda además la primera nota a un
 * grupo con ese contacto (y otra cada vez que aparece `<perfil>/otra`); con `=canal`, la publica en un canal propio, deja la
 * invitación en `<perfil>/canal.txt` y se queda en línea sirviéndolo.
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*VozAlTelefonoTorRealTest*" -Dprivchat.interop=voz -Dprivchat.interop.dir=C:\tmp\boris -Dprivchat.interop.notas=C:\tmp\notas
 * ```
 */
class VozAlTelefonoTorRealTest {

    @Test
    fun notasDeVozAQuienAbraElEnlace() {
        assumeTrue("se pide con -Dprivchat.interop=voz", System.getProperty("privchat.interop") == "voz")
        val dir = File(System.getProperty("privchat.interop.dir") ?: error("falta -Dprivchat.interop.dir"))
        val notas = File(System.getProperty("privchat.interop.notas") ?: error("falta -Dprivchat.interop.notas"))
            .listFiles { f -> f.name.endsWith(".ogg") || f.name.endsWith(".opus") }.orEmpty().sortedBy { it.name }
        assertTrue("no hay notas", notas.isNotEmpty())
        val modo = System.getProperty("privchat.interop.frase").orEmpty()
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
            when (modo) {
                "grupo" -> {
                    val fichero = File(dir, "grupo-id.txt")
                    val gid = if (fichero.isFile) fichero.readText().trim() else e.createGroup("Vecinos", listOf(peer!!)).also { fichero.writeText(it) }
                    val audio = notas.first().readBytes()
                    // Deja que la creación del grupo llegue antes que la nota.
                    Thread.sleep(30_000)
                    val id = e.enviarNotaVozGrupo(gid, "nota-voz-grupo.opus", audio, duracionMs(audio))
                    println("[boris] nota al grupo ${gid.take(8)}: $id")
                    // Quien acepta la invitación entra después: con `<perfil>/otra` se manda otra nota.
                    val otra = File(dir, "otra")
                    esperar(limite) {
                        e.retryNow(peer!!)
                        if (otra.isFile) {
                            otra.delete()
                            println("[boris] otra nota al grupo: ${e.enviarNotaVozGrupo(gid, "nota-voz-grupo.opus", audio, duracionMs(audio))}")
                        }
                        false
                    }
                }
                "canal" -> {
                    val fichero = File(dir, "canal-id.txt")
                    val cid = if (fichero.isFile) fichero.readText().trim() else servicios.canales.crearCanal("Noticias de Boris", "").also { fichero.writeText(it) }
                    var inv: Canal.Invitacion? = null
                    while (System.currentTimeMillis() < limite && inv == null) { inv = servicios.canales.invitacionDe(cid); Thread.sleep(2_000) }
                    assertTrue("el canal no tiene onion", inv != null)
                    File(dir, "canal.txt").writeText(Canal.encodeInvitacion(inv!!))
                    if (!File(dir, "canal-publicado.txt").isFile) {
                        servicios.canales.publicarVoz(cid, notas.first().readBytes(), "")
                        File(dir, "canal-publicado.txt").writeText("1")
                    }
                    println("[boris] CANAL en ${File(dir, "canal.txt").absolutePath}; sirviendo hasta el plazo")
                    esperar(limite) { false }
                }
                else -> {
                    val antes = e.state.value.messages(peer!!).count { it.outgoing && it.state.name == "ACKED" }
                    notas.forEachIndexed { n, f ->
                        e.sendAttachment(peer, "nota-voz-20261206-0000%02d.opus".format(n + 1), f.readBytes())
                        println("[boris] enviada ${f.name} (${f.length()} B)")
                    }
                    var entregados = 0
                    while (System.currentTimeMillis() < limite && entregados < notas.size) {
                        Thread.sleep(5_000)
                        e.retryNow(peer)
                        entregados = e.state.value.messages(peer).count { it.outgoing && it.state.name == "ACKED" } - antes
                    }
                    println("[boris] ENTREGADAS (ACK): $entregados de ${notas.size}")
                    assertTrue("solo llegaron $entregados", entregados >= notas.size)
                    Thread.sleep(20_000)
                }
            }
        } finally {
            servicios.close()
        }
    }

    private fun esperar(limite: Long, cada: () -> Boolean) {
        // Hasta el plazo, o hasta que aparezca <perfil>/../parar.
        val parar = File(System.getProperty("privchat.interop.dir"), "parar")
        while (System.currentTimeMillis() < limite && !parar.isFile) { if (cada()) break; Thread.sleep(5_000) }
        parar.delete()
    }

    /** 20 ms por paquete de audio: lo que graban las apps. */
    private fun duracionMs(ogg: ByteArray): Int = ((AudioVoz.paquetesOgg(ogg)?.size ?: 2) - 2).coerceAtLeast(1) * 20
}
