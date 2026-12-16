package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * **Dos escritorios hablandose por Tor de verdad, cada uno en su sistema.**
 *
 * [InteropRealTest] prueba escritorio contra telefono. Esta prueba el lado que
 * faltaba: **Linux contra Windows**, que es el criterio 3 de la fase 1
 * (docs/diseno-multiplataforma.md). Junto con la otra cierra el triangulo:
 * si Linux habla con Android, y Windows habla con Android, y ademas Linux y
 * Windows se hablan entre si, los tres estan emparejados de verdad.
 *
 * No corre sola: sale a la red, tarda minutos y necesita a alguien al otro
 * lado. Se levantan **las dos mitades a la vez**, una en cada sistema:
 *
 * ```
 * # en Windows
 * gradlew :escritorio:test --tests "*TrianguloRealTest*" ^
 *     -Dprivchat.triangulo=espera -Dprivchat.triangulo.yo=windows ^
 *     -Dprivchat.triangulo.otro=linux -Dprivchat.triangulo.buzon=C:\...\buzon
 *
 * # en Linux
 * ./gradlew :escritorio:test --tests "*TrianguloRealTest*" \
 *     -Dprivchat.triangulo=conecta -Dprivchat.triangulo.yo=linux \
 *     -Dprivchat.triangulo.otro=windows -Dprivchat.triangulo.buzon=/mnt/c/.../buzon
 * ```
 *
 * El **buzon** es una carpeta que los dos ven (en esta casa, la misma de
 * Windows vista desde WSL por `/mnt/c`). Solo viaja por ahi **la invitacion**,
 * que es lo mismo que se teclea o se escanea en el mundo real; los mensajes van
 * por Tor y por ningun otro sitio.
 *
 * Quien **conecta** hace lo que haria una persona: coge la invitacion del otro,
 * la anade y escribe primero. Quien **espera** recibe y contesta. Y los dos
 * exigen **ACK** de lo suyo, porque recibir solo demuestra la ida: el acuse del
 * otro extremo es lo unico que demuestra la vuelta.
 */
class TrianguloRealTest {

    @Test
    fun dosEscritoriosDeSistemasDistintosSeHablan() {
        val papel = System.getProperty("privchat.triangulo")
        if (papel != "espera" && papel != "conecta") {
            println("TrianguloRealTest: saltada (se pide con -Dprivchat.triangulo=espera|conecta)")
            return
        }
        val yo = System.getProperty("privchat.triangulo.yo") ?: papel
        val otro = System.getProperty("privchat.triangulo.otro") ?: "el otro"
        val minutos = System.getProperty("privchat.triangulo.minutos")?.toLongOrNull() ?: 20L
        val buzon = File(
            System.getProperty("privchat.triangulo.buzon")
                ?: File(System.getProperty("java.io.tmpdir"), "privchat-buzon").absolutePath
        )
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        buzon.mkdirs()

        // Un almacen **en disco** y propio de cada lado: si la identidad
        // cambiara en cada vuelta habria que volver a anadir el contacto.
        val dir = System.getProperty("privchat.triangulo.dir")?.takeIf { it.isNotBlank() }
            ?.let { File(it) }
            ?: File(System.getProperty("user.home"), "privchat-triangulo-$yo")
        val frase = (System.getProperty("privchat.triangulo.frase")
            ?: "una frase larga de prueba para el triangulo").toCharArray()
        println("[$yo] PERFIL: ${dir.absolutePath}")
        val almacen = if (AlmacenEscritorio.existe(dir)) {
            AlmacenEscritorio.abrir(dir, frase)
        } else {
            dir.mkdirs()
            AlmacenEscritorio.estrenar(dir, frase)
        }
        val servicios = ServiciosEscritorio(
            almacen,
            displayName = "Escritorio $yo",
            logArti = System.getProperty("privchat.tor.log").orEmpty(),
        )
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000

            var estado: TorStatus = servicios.tor.status.value
            while (System.currentTimeMillis() < limite && estado !is TorStatus.Online) {
                Thread.sleep(5_000)
                estado = servicios.tor.status.value
            }
            assertTrue("[$yo] Tor no publico el onion en $minutos min", estado is TorStatus.Online)
            println("[$yo] ONION: ${(estado as TorStatus.Online).onionAddress}")

            // La invitacion propia, al buzon. Se escribe a un lado y se mueve
            // al sitio: asi el otro no lee nunca un fichero a medio escribir.
            val mia = servicios.engine.createInvitation("Escritorio $otro")
            val aMedias = File(buzon, "invitacion-$yo.parcial")
            aMedias.writeText(mia)
            val puesta = File(buzon, "invitacion-$yo.txt")
            puesta.delete()
            assertTrue("[$yo] no se pudo dejar la invitacion", aMedias.renameTo(puesta))
            println("[$yo] INVITACION puesta (${mia.length} caracteres) en ${puesta.absolutePath}")

            // Y la **compacta**, que es la que cabe en un QR: unos 160 caracteres
            // en vez de nueve mil. Hace falta para emparejar con un telefono sin
            // teclear la larga --que se pierde caracteres por el camino-- y de
            // paso ejercita el camino PCIF: quien la recibe pide la completa por
            // Tor a la direccion que viene dentro.
            val recien = servicios.engine.state.value.invitations.lastOrNull()
            if (recien != null) {
                val compacta = runCatching {
                    es.secureaudit.p2pmsg.protocol.Invitation.asPastableText(
                        servicios.engine.invitationQrPayload(recien.inviteId)
                    )
                }.getOrNull()
                if (compacta != null) {
                    File(buzon, "invitacion-$yo-compacta.txt").writeText(compacta)
                    println("[$yo] COMPACTA (${compacta.length} caracteres): $compacta")
                }
            }

            val mensajeMio = "hola desde $yo"
            val peer: String

            if (papel == "conecta") {
                // Hace lo que haria una persona: coger la invitacion del otro,
                // anadirla y escribir primero.
                val suya = File(buzon, "invitacion-$otro.txt")
                while (System.currentTimeMillis() < limite && !suya.isFile) Thread.sleep(3_000)
                assertTrue("[$yo] no aparecio la invitacion de $otro en $minutos min", suya.isFile)
                val texto = suya.readText().trim()
                println("[$yo] leida la invitacion de $otro (${texto.length} caracteres)")
                servicios.engine.addContactFromInvitation(texto, "Escritorio $otro")
                peer = esperaContacto(servicios, limite)
                println("[$yo] contacto anadido: $peer")
                servicios.engine.sendText(peer, mensajeMio)
            } else {
                // Espera a que el otro le anada y escriba.
                peer = esperaContacto(servicios, limite)
                println("[$yo] me han anadido: $peer")
                val suyo = esperaEntrante(servicios, peer, limite)
                println("[$yo] ENTRANTE: $suyo")
                assertTrue("[$yo] no llego nada de $otro en $minutos min", suyo != null)
                servicios.engine.sendText(peer, mensajeMio)
            }

            // Lo mio tiene que constar entregado: el ACK es la unica prueba
            // del camino de vuelta.
            var entregado = false
            while (System.currentTimeMillis() < limite && !entregado) {
                Thread.sleep(5_000)
                servicios.engine.processRetryTick(peer)
                entregado = servicios.engine.state.value.messages(peer)
                    .any { it.outgoing && it.body == mensajeMio && it.state.name == "ACKED" }
            }
            println("[$yo] MI MENSAJE ENTREGADO (ACK): $entregado")
            assertTrue("[$yo] «$mensajeMio» no llego a $otro", entregado)

            // Y quien conecto tiene que ver ademas la contestacion, que es lo
            // que cierra la conversacion en los dos sentidos.
            if (papel == "conecta") {
                val suyo = esperaEntrante(servicios, peer, limite)
                println("[$yo] CONTESTACION: $suyo")
                assertTrue("[$yo] $otro no contesto en $minutos min", suyo != null)
            }
            println("[$yo] EMPAREJADO CON $otro")
        } finally {
            servicios.close()
        }
    }

    /** Espera a que haya un contacto y devuelve su identificador. */
    private fun esperaContacto(servicios: ServiciosEscritorio, limite: Long): String {
        var peer: String? = null
        while (System.currentTimeMillis() < limite && peer == null) {
            peer = servicios.engine.state.value.contacts.firstOrNull()?.peerId
            if (peer == null) Thread.sleep(3_000)
        }
        assertTrue("no aparecio ningun contacto a tiempo", peer != null)
        return peer!!
    }

    /** Espera un mensaje entrante de `peer` y devuelve su cuerpo, o null. */
    private fun esperaEntrante(servicios: ServiciosEscritorio, peer: String, limite: Long): String? {
        var cuerpo: String? = null
        while (System.currentTimeMillis() < limite && cuerpo == null) {
            cuerpo = servicios.engine.state.value.messages(peer)
                .lastOrNull { !it.outgoing }?.body
            if (cuerpo == null) Thread.sleep(5_000)
        }
        return cuerpo
    }
}
