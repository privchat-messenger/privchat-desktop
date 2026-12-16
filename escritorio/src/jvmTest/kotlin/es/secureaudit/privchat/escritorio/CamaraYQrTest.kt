package es.secureaudit.privchat.escritorio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import es.secureaudit.p2pmsg.transport.LoopbackTransport
import es.secureaudit.privchat.chat.ChatEngine
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * La camara y el QR **sin ninguna camara delante**: la frontera es una
 * interfaz justamente para esto, porque una prueba que necesite una webcam
 * enchufada no corre en ningun sitio y acaba desactivada.
 *
 * Lo que se afirma aqui es lo que puede romper de verdad: que un fallo de
 * apertura llegue a la pantalla **diciendo cual** —«Windows no te deja» no es
 * lo mismo que «no hay camara»—, que un cuadro que no llega no se confunda con
 * una camara rota, y que un QR pintado por nosotros lo leamos nosotros.
 */
class CamaraYQrTest {

    /** Una webcam de mentira, con el guion escrito desde la prueba. */
    private class Falsa(
        private val dispositivos: Array<String> = arrayOf("0\tWebcam de prueba"),
        private val alAbrir: Long = 1L,
        private val ancho: Int = 4,
        private val alto: Int = 2,
        private val guion: MutableList<Int> = mutableListOf(),
    ) : FronteraCamara {
        var cerrada = 0
            private set

        override fun listar() = dispositivos
        override fun abrir(indice: Int) = alAbrir
        override fun ancho(handle: Long) = ancho
        override fun alto(handle: Long) = alto
        override fun cuadro(handle: Long, destino: ByteArray): Int {
            val n = if (guion.isEmpty()) destino.size else guion.removeAt(0)
            if (n > 0) destino.fill(0x40)
            return n
        }

        override fun cerrar(handle: Long) {
            cerrada++
        }
    }

    @Test
    fun listarParteElIndiceYElNombre() {
        val lista = Camara.disponibles(Falsa(arrayOf("0\tIntegrada", "2\tUSB")))
        assertEquals(listOf(0, 2), lista.map { it.indice })
        assertEquals("USB", lista[1].nombre)
    }

    /** Una linea sin indice no puede colarse como camara 0. */
    @Test
    fun unaLineaRotaNoSeInventaUnaCamara() {
        assertTrue(Camara.disponibles(Falsa(arrayOf("basura", "\tsin indice"))).isEmpty())
    }

    /**
     * Cada codigo de la nativa tiene que llegar arriba **distinguible**: de eso
     * depende que la pantalla diga donde se cambia el permiso de Windows en vez
     * de «no se pudo».
     */
    @Test
    fun cadaFalloDeAperturaLlegaConSuMotivo() {
        val esperados = mapOf(
            -1L to Camara.Fallo.SIN_CAMARA,
            -2L to Camara.Fallo.NO_SE_ABRE,
            -3L to Camara.Fallo.SIN_FLUJO,
            0L to Camara.Fallo.NO_SE_ABRE,
        )
        for ((codigo, fallo) in esperados) {
            val r = Camara.abrir(0, Falsa(alAbrir = codigo))
            assertTrue("$codigo tenia que fallar", r.isFailure)
            assertEquals(fallo, (r.exceptionOrNull() as NoHayCamara).fallo)
        }
    }

    /** Un handle bueno pero sin resolucion es una camara que no sirve, y se cierra. */
    @Test
    fun sinResolucionNoSeDaPorAbierta() {
        val falsa = Falsa(ancho = 0)
        val r = Camara.abrir(0, falsa)
        assertTrue(r.isFailure)
        assertEquals(1, falsa.cerrada)
    }

    @Test
    fun unCeroEsTodaviaNoHayCuadroYNoRompeLaCamara() {
        val falsa = Falsa(guion = mutableListOf(0, 0, 4 * 2 * 3))
        val camara = Camara.abrir(0, falsa).getOrThrow()
        assertNull("0 es «aun no», no un fallo", camara.siguiente())
        assertNull(camara.siguiente())
        assertNotNull("y despues tiene que seguir dando cuadros", camara.siguiente())
        camara.close()
    }

    /** Un negativo es la camara que se fue: no se vuelve a preguntar. */
    @Test
    fun unNegativoCierraLaCamaraParaSiempre() {
        val falsa = Falsa(guion = mutableListOf(-3, 4 * 2 * 3))
        val camara = Camara.abrir(0, falsa).getOrThrow()
        assertNull(camara.siguiente())
        assertNull("ya no se le pide nada mas", camara.siguiente())
        camara.close()
    }

    @Test
    fun cerrarDosVecesCierraUna() {
        val falsa = Falsa()
        val camara = Camara.abrir(0, falsa).getOrThrow()
        camara.close()
        camara.close()
        assertEquals(1, falsa.cerrada)
    }

    /** Gris medio en RGB tiene que dar gris medio en luminancia. */
    @Test
    fun laLuminanciaSaleDeLosTresCanales() {
        val cuadro = Cuadro(ByteArray(2 * 1 * 3) { 0x80.toByte() }, 2, 1)
        val luma = cuadro.luminancia()
        assertEquals(2, luma.size)
        assertTrue(luma.all { (it.toInt() and 0xFF) in 0x7E..0x81 })
    }

    /** Rojo puro pesa poco, verde pesa mucho: si estuvieran cambiados, se ve aqui. */
    @Test
    fun elVerdePesaMasQueElRojo() {
        val rojo = Cuadro(byteArrayOf(0xFF.toByte(), 0, 0), 1, 1).luminancia()[0].toInt() and 0xFF
        val verde = Cuadro(byteArrayOf(0, 0xFF.toByte(), 0), 1, 1).luminancia()[0].toInt() and 0xFF
        val azul = Cuadro(byteArrayOf(0, 0, 0xFF.toByte()), 1, 1).luminancia()[0].toInt() and 0xFF
        assertTrue("verde > rojo > azul", verde > rojo && rojo > azul)
    }

    // --- QR -----------------------------------------------------------------

    @Test
    fun loQuePintamosLoLeemos() {
        val texto = "privchat://prueba/una-invitacion-corta"
        val img = Qr.pintar(texto, 320)
        assertNotNull(img)
        assertEquals(texto, Qr.leer(img!!))
    }

    /** El camino de la webcam: luminancia cruda, sin pasar por `BufferedImage`. */
    @Test
    fun elMismoQrSeLeeDesdeLaLuminancia() {
        val texto = "hola desde la camara"
        val img = Qr.pintar(texto, 240)!!
        val luma = ByteArray(img.width * img.height)
        var i = 0
        for (y in 0 until img.height) {
            for (x in 0 until img.width) {
                luma[i++] = if (img.getRGB(x, y) and 0xFF == 0) 0 else 0xFF.toByte()
            }
        }
        assertEquals(texto, Qr.leer(luma, img.width, img.height))
    }

    /**
     * **La prueba que de verdad protege la interoperabilidad**: la invitacion
     * compacta no es texto, son 115 bytes que viajan como ISO-8859-1. Si al
     * pintar o al leer se colara UTF-8, volverian bytes distintos de los que
     * se codificaron y el contacto anadido desde el movil seria basura --sin
     * que nada pareciera fallar--.
     */
    @Test
    fun unQrBinarioVuelveByteAByte() {
        val bytes = ByteArray(115) { (it * 7 + 128).toByte() }
        val original = String(bytes, Charsets.ISO_8859_1)
        val img = Qr.pintar(original, 400)
        assertNotNull(img)
        val leido = Qr.leer(img!!)
        assertEquals(original, leido)
        assertTrue(
            "los bytes tienen que ser los mismos",
            bytes.contentEquals(leido!!.toByteArray(Charsets.ISO_8859_1)),
        )
    }


    /**
     * **La prueba de verdad del QR**: una invitacion **real**, salida del
     * motor con su material de claves, pintada y vuelta a leer.
     *
     * La de arriba usa bytes inventados; esta usa los 115 bytes que de verdad
     * viajan. Si algun dia la invitacion compacta crece y deja de caber en un
     * QR --o si alguien cambia el juego de caracteres-- salta aqui, y no en la
     * mano de alguien intentando anadir a un contacto.
     */
    @Test
    fun elQrDeUnaInvitacionDeVerdadSeLeeEntero() {
        val dir = Files.createTempDirectory("privchat-qr").toFile()
        try {
            val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para el qr".toCharArray())
            try {
                val motor = ChatEngine(
                    identity = almacen.identity,
                    prekeys = almacen.prekeys,
                    storage = almacen.storage,
                    transport = LoopbackTransport("loopback://${almacen.identity.peerId}"),
                    displayName = "",
                    attachmentsDir = File(dir, "attachments"),
                    contentKey = almacen.contentKey,
                )
                motor.createInvitation("Movil de prueba")
                val id = motor.state.value.invitations.single().inviteId
                val payload = motor.invitationQrPayload(id)
                assertTrue("la invitacion compacta no puede venir vacia", payload.isNotEmpty())

                val img = Qr.pintar(payload, 600)
                assertNotNull("una invitacion compacta TIENE que caber en un QR", img)
                assertEquals(payload, Qr.leer(img!!))
                motor.close()
            } finally {
                almacen.close()
            }
        } finally {
            dir.deleteRecursively()
        }
    }

    /** Los modulos salen enteros: un QR reescalado a medias no lo lee nadie. */
    @Test
    fun elQrSeAmpliaPorUnEntero() {
        val img = Qr.pintar("modulos enteros", 300)!!
        assertEquals("tiene que ser cuadrado", img.width, img.height)
        assertTrue("y no pasarse del lado pedido", img.width in 1..300)
    }

    /** Una imagen sin QR no es un error: es lo que pasa mientras se apunta. */
    @Test
    fun unaImagenSinQrDevuelveNulo() {
        val luma = ByteArray(64 * 64) { 0xFF.toByte() }
        assertNull(Qr.leer(luma, 64, 64))
    }

    /** Lo que no cabe en un QR se dice, no se pinta a medias. */
    @Test
    fun loQueNoCabeDevuelveNulo() {
        assertNull(Qr.pintar("x".repeat(10_000), 320))
        assertNull(Qr.pintar("", 320))
    }

    /** Sin nativa no se inventa ninguna camara ni se lanza nada. */
    @Test
    fun sinNativaNoHayCamaras() {
        val antes = System.getProperty(Nativo.PROPIEDAD)
        System.setProperty(Nativo.PROPIEDAD, "C:/no-existe-esta-carpeta")
        try {
            val r = Camara.abrir(0)
            // O no hay nativa (lo normal en la maquina de pruebas), o la hay y
            // entonces el fallo sera otro; lo que no puede es lanzar.
            assertFalse("abrir nunca lanza", r.isSuccess && r.getOrNull() == null)
        } finally {
            if (antes == null) System.clearProperty(Nativo.PROPIEDAD) else System.setProperty(Nativo.PROPIEDAD, antes)
        }
    }
}
