package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.transport.TorStatus
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Siembra una conversacion **montada** entre dos perfiles nuestros, por Tor
 * real, para poder hacer las capturas de la ficha de Microsoft Store.
 *
 * Por que existe. Microsoft rechazo el primer envio por la politica 10.1.1.3:
 * la unica imagen de la ficha era un **banner promocional**, no una captura del
 * producto. Lo que si vale es la aplicacion de verdad con contenido preparado:
 * sigue siendo una captura directa del producto, y ademas no expone las
 * conversaciones reales de nadie, que es justo lo que no se puede hacer con un
 * mensajero.
 *
 * **Dos procesos**, como [TrianguloRealTest], porque es el patron que ya estaba
 * probado. El primer intento los metia en la misma JVM y fallo; lo apunte como
 * «dos motores de arti no conviven», y **era una conclusion falsa**: al
 * repetirlo con dos procesos fallaron las dos mitades igual, y la causa era que
 * **Avast estaba bloqueando Tor** en la maquina --las tres autoridades de
 * directorio, rechazadas a nivel TCP--. Lo de un solo proceso queda **sin
 * comprobar**. La leccion, que ya esta en la memoria del proyecto: cuando Tor
 * no arranca en este PC, lo primero que hay que mirar es Avast, no el codigo.
 *
 * El texto va **en ingles** porque la ficha que se rechazo es la `en-US`, y las
 * capturas tienen que estar en el idioma de su ficha (politica 10.7).
 *
 * Como Gradle no puede lanzar dos veces la misma tarea a la vez --cerrojo del
 * build--, las dos mitades se lanzan con `java` a pelo, con el classpath que
 * deja `:escritorio:imprimirClasspathPruebas`:
 *
 *     java -cp @classpath -Dprivchat.nativo=<nativo/windows-x86_64> ^
 *          -Dprivchat.captura.papel=maya ^
 *          org.junit.runner.JUnitCore es.secureaudit...SembradorCapturasTest
 *
 * y lo mismo con `daniel`, a la vez. Deja dos perfiles en
 * `~/privchat-captura-<papel>`, los dos con la misma [FRASE]. Despues se abre
 * la ventana sobre el de Maya con `PRIVCHAT_DATOS`.
 *
 * Es **idempotente**: si ya estan emparejados o ya hay conversacion, no la
 * duplica. Se ejecuta mas de una vez mientras se ajustan las capturas.
 */
class SembradorCapturasTest {

    /**
     * Los turnos, en orden. `true` = lo escribe Maya, que es el lado que se
     * fotografia; `false` = lo escribe Daniel y a Maya le llega como entrante.
     *
     * Deliberadamente anodino y creible: una conversacion que presume de las
     * funciones se nota a la legua, y ademas seria publicidad metida dentro de
     * la propia captura.
     */
    private val GUION: List<Pair<Boolean, String>> = listOf(
        false to "Got your invitation, we're connected now.",
        true to "Great. This is my desktop, by the way, not my phone.",
        false to "Same person, different device?",
        true to "Different identity, actually. Each install has its own.",
        false to "Makes sense. Did the fingerprint match?",
        true to "Checked it with you last Tuesday. All good.",
        false to "Perfect. I'll send the venue details tonight.",
        true to "No rush, I'm around until Friday.",
    )

    private val FRASE = "una frase larga de prueba para las capturas"

    private val NOMBRES = mapOf("maya" to "Maya Ortega", "daniel" to "Daniel Reyes")

    @Test
    fun siembraLaConversacionDeLasCapturas() {
        val papel = System.getProperty("privchat.captura.papel")
        if (papel != "maya" && papel != "daniel") {
            println("SembradorCapturasTest: saltada (se pide con -Dprivchat.captura.papel=maya|daniel)")
            return
        }
        val soyMaya = papel == "maya"
        val otro = if (soyMaya) "daniel" else "maya"
        val minutos = System.getProperty("privchat.captura.minutos")?.toLongOrNull() ?: 25L

        val buzon = File(
            System.getProperty("privchat.captura.buzon")
                ?: File(System.getProperty("java.io.tmpdir"), "privchat-buzon-capturas").absolutePath
        )
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        buzon.mkdirs()

        val dir = File(System.getProperty("user.home"), "privchat-captura-$papel")
        println("[$papel] PERFIL: ${dir.absolutePath}")
        val frase = FRASE.toCharArray()
        val almacen = if (AlmacenEscritorio.existe(dir)) {
            AlmacenEscritorio.abrir(dir, frase)
        } else {
            dir.mkdirs()
            AlmacenEscritorio.estrenar(dir, frase)
        }
        // Con `-Dprivchat.captura.puentes=1` se siembra **a traves de los
        // puentes incorporados**, que es el camino que usaria alguien en una red
        // que bloquea Tor. Hizo falta el 2026-09-15: el cortafuegos de Avast de
        // esta maquina rechaza las autoridades de directorio a nivel TCP --el
        // HTTPS normal pasa, las tres autoridades no-- y no se puede pedir que
        // se bajen defensas cada vez que haya que hacer capturas.
        if (!System.getProperty("privchat.captura.puentes").isNullOrBlank() &&
            Puentes.leer(almacen.storage).isBlank()
        ) {
            val lineas = Puentes.incorporados()
            assertTrue("no hay puentes incorporados en el jar", lineas.isNotBlank())
            Puentes.guardar(almacen.storage, lineas)
            println("[$papel] puentes incorporados puestos (${lineas.lines().size} lineas)")
            println("[$papel] lyrebird: ${Puentes.binarioTransportes().ifBlank { "NO ENCONTRADO" }}")
        }
        val servicios = ServiciosEscritorio(
            almacen,
            displayName = NOMBRES.getValue(papel),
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
            assertTrue("[$papel] Tor no publico el onion a tiempo", estado is TorStatus.Online)
            println("[$papel] ONION: ${(estado as TorStatus.Online).onionAddress}")

            val peer = emparejar(servicios, papel, otro, buzon, limite)
            println("[$papel] emparejado con $peer")

            val yaHay = servicios.engine.state.value.messages(peer).size
            if (yaHay >= GUION.size) {
                println("[$papel] ya habia $yaHay mensajes; no se siembra otra vez")
                return
            }
            recorrerGuion(servicios, peer, soyMaya, papel, limite)
            val total = servicios.engine.state.value.messages(peer).size
            println("[$papel] CONVERSACION SEMBRADA: $total mensajes en ${dir.absolutePath}")
            assertTrue("[$papel] faltan turnos", total >= GUION.size)
        } finally {
            servicios.close()
        }
    }

    /**
     * Cada uno deja su invitacion en el buzon; **Daniel** es quien anade y
     * escribe primero, que ademas es el turno 1 del guion. La invitacion se
     * escribe a un lado y se **mueve** al sitio, para que el otro no lea nunca
     * un fichero a medias.
     */
    private fun emparejar(
        servicios: ServiciosEscritorio,
        papel: String,
        otro: String,
        buzon: File,
        limite: Long,
    ): String {
        servicios.engine.state.value.contacts.firstOrNull()?.peerId?.let {
            println("[$papel] ya habia contacto: $it")
            return it
        }
        val nombreDelOtro = NOMBRES.getValue(otro)
        val mia = servicios.engine.createInvitation(nombreDelOtro)
        val aMedias = File(buzon, "invitacion-$papel.parcial")
        aMedias.writeText(mia)
        val puesta = File(buzon, "invitacion-$papel.txt")
        puesta.delete()
        assertTrue("[$papel] no se pudo dejar la invitacion", aMedias.renameTo(puesta))
        println("[$papel] invitacion puesta (${mia.length} caracteres)")

        if (papel == "daniel") {
            val suya = File(buzon, "invitacion-$otro.txt")
            while (System.currentTimeMillis() < limite && !suya.isFile) Thread.sleep(3_000)
            assertTrue("[$papel] no aparecio la invitacion de $otro", suya.isFile)
            servicios.engine.addContactFromInvitation(suya.readText().trim(), nombreDelOtro)
        }
        // Maya no ve a Daniel hasta que el le escribe: el primer sobre es lo que
        // crea el contacto del otro lado. Por eso el turno 1 del guion es suyo.
        var peer: String? = null
        while (System.currentTimeMillis() < limite && peer == null) {
            peer = servicios.engine.state.value.contacts.firstOrNull()?.peerId
            if (peer == null) Thread.sleep(3_000)
        }
        assertTrue("[$papel] no aparecio ningun contacto a tiempo", peer != null)
        return peer!!
    }

    /**
     * Recorre [GUION] en orden. En mi turno escribo y **espero el acuse**; en el
     * suyo espero a que haya llegado. Sin esa espera el orden en pantalla
     * saldria mezclado, que es exactamente lo que se nota en una captura falsa.
     */
    private fun recorrerGuion(
        servicios: ServiciosEscritorio,
        peer: String,
        soyMaya: Boolean,
        papel: String,
        limite: Long,
    ) {
        var entrantesEsperados = 0
        for ((i, turno) in GUION.withIndex()) {
            val (deMaya, texto) = turno
            if (deMaya == soyMaya) {
                val yaEsta = servicios.engine.state.value.messages(peer)
                    .any { it.outgoing && it.body == texto }
                if (!yaEsta) servicios.engine.sendText(peer, texto)
                var entregado = false
                while (System.currentTimeMillis() < limite && !entregado) {
                    Thread.sleep(3_000)
                    servicios.engine.processRetryTick(peer)
                    entregado = servicios.engine.state.value.messages(peer)
                        .any { it.outgoing && it.body == texto && it.state.name == "ACKED" }
                }
                assertTrue("[$papel] no se entrego el turno ${i + 1}: $texto", entregado)
                println("[$papel] -> $texto")
            } else {
                entrantesEsperados++
                var llegaron = 0
                while (System.currentTimeMillis() < limite && llegaron < entrantesEsperados) {
                    Thread.sleep(3_000)
                    llegaron = servicios.engine.state.value.messages(peer).count { !it.outgoing }
                }
                assertTrue("[$papel] no llego el turno ${i + 1}", llegaron >= entrantesEsperados)
                println("[$papel] <- $texto")
            }
        }
    }
}
