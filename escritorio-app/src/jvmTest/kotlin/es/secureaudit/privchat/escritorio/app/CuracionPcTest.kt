@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.curacion_banda
import es.secureaudit.privchat.escritorio.app.recursos.curacion_banda_no_me_lee
import es.secureaudit.privchat.escritorio.app.recursos.curacion_sin_paquete
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.CuracionUi
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

/**
 * La interfaz de la recuperación invisible en el escritorio y el iPhone
 * (2.24.0, docs/diseno-recuperacion-invisible.md §6). Dos partes:
 *
 * 1. Cuándo sale cada cosa (T2, T3, T4, «nada que arreglar»), con estados de
 *    curación falsos: es la misma regla que la app.
 * 2. La conversación de verdad (servicios de verdad, almacén estrenado, la
 *    demo sembrada) pintada sin ventana con cada estado: T2 con T3, T4 con
 *    T1 y nada mientras se cura. Deja las capturas en build/capturas-curacion
 *    y comprueba que la banda cambia los píxeles de la cabecera de avisos.
 */
class CuracionPcTest {

    private val salida = File("build/capturas-curacion").apply { mkdirs() }
    private val ahora = System.currentTimeMillis() / 1000.0

    private fun contacto(c: CuracionUi?, puedoRehacer: Boolean = true, pending: Boolean = false) = ContactUi(
        peerId = "a".repeat(32), name = "Olga", address = null, verified = true,
        fingerprint = "", lastMessage = null, pending = pending, ephemeralTtl = null,
        viaInvitation = null, usedTheirInvitation = false, curacion = c, puedoRehacerSesion = puedoRehacer,
    )

    @Test
    fun cuandoSaleCadaCosa() {
        val sinCura = CuracionUi(CuracionUi.ESTADO_SIN_CURA, desde = ahora - 90_000, apretones = 2)
        assertTrue(muestraBandaSinCuraPc(contacto(sinCura)))
        assertTrue("sin paquete suyo, T3", muestraLineaSinPaquetePc(contacto(sinCura, puedoRehacer = false)))
        assertFalse(
            "con paquete y sin ningún apretón gastado, sin T3",
            muestraLineaSinPaquetePc(contacto(sinCura.copy(apretones = 0), puedoRehacer = true)),
        )
        // 2.24.1: con paquete «con margen» por fecha, pero el intento ya gastó un
        // apretón con él y sigue sin cura (su generación ya no existe al otro lado).
        assertTrue("con paquete y un apretón gastado sin cura, T3", muestraLineaSinPaquetePc(contacto(sinCura.copy(apretones = 1), puedoRehacer = true)))
        assertTrue(muestraLineaSinPaquetePc(contacto(sinCura, puedoRehacer = true)))
        assertFalse("T3 solo con T2", muestraLineaSinPaquetePc(contacto(CuracionUi(CuracionUi.ESTADO_RESTABLECIENDO, desde = ahora - 60, apretones = 1), puedoRehacer = true)))
        val curando = CuracionUi(CuracionUi.ESTADO_RESTABLECIENDO, desde = ahora - 60, apretones = 1)
        assertFalse("mientras se cura, nada", muestraBandaSinCuraPc(contacto(curando)))
        assertTrue(curando.intentoEnCurso)
        val restablecida = CuracionUi(CuracionUi.ESTADO_RESTABLECIENDO, desde = ahora - 100, apretones = 0, restablecidaEn = ahora - 100, vecesEstaSemana = 3)
        assertFalse("una restauración pasada no es un intento en curso", restablecida.intentoEnCurso)
        assertTrue(muestraBandaTresVecesPc(contacto(restablecida)))
        assertFalse(muestraBandaTresVecesPc(contacto(restablecida.copy(vecesEstaSemana = 2))))
        assertTrue("todo bien: nada que arreglar", nadaQueArreglarPc(contacto(null)))
        assertFalse("con mensajes sin confirmar, se intenta", nadaQueArreglarPc(contacto(null, pending = true)))
        assertFalse("con un intento abierto, se intenta", nadaQueArreglarPc(contacto(curando)))
        // 29-10, pasada por Tor real: `pending` es una foto del último refresco; en una
        // conversación muda se queda en falso aunque pasen los diez minutos de calma.
        // La decisión se toma con los mensajes y la hora de ahora, como el aviso.
        val sinConfirmar = MessageUi(
            id = "b".repeat(32), outgoing = true, body = "hola", attachment = null,
            state = MessageState.SENT_UNCONFIRMED, attemptCount = 1, createdAt = ahora - 11 * 60, time = "00:00",
        )
        assertFalse(
            "foto vieja (pending = false) y un mensaje con 11 min sin confirmar: se intenta",
            nadaQueArreglarPc(contacto(null, pending = false), listOf(sinConfirmar), ahora),
        )
        assertTrue(
            "el mismo mensaje dentro de la calma: nada que arreglar todavía",
            nadaQueArreglarPc(contacto(null), listOf(sinConfirmar.copy(createdAt = ahora - 60)), ahora),
        )
    }

    /**
     * 2.24.1: el texto de T2 según quién no puede leer. Si durante el intento
     * he leído algo suyo (`noMeLee`), el que no puede leer es él, y la banda lo
     * dice con su nombre; si no, la de siempre. Con la regla nueva de T3.
     */
    @Test
    fun laBandaT2DiceQuienNoPuedeLeer() {
        val dir = Files.createTempDirectory("privchat-curacion-t2").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la banda t2".toCharArray()))
        try {
            runDesktopComposeUiTest(width = 700, height = 400) {
                val sinCura = CuracionUi(CuracionUi.ESTADO_SIN_CURA, desde = ahora - 90_000, apretones = 1)
                var c by mutableStateOf(contacto(sinCura, puedoRehacer = true))
                setContent {
                    TemaPrivChat { Column { BandasCuracionPc(s, c, rememberCoroutineScope()) } }
                }
                val noLeLlega = runBlocking { getString(Res.string.curacion_banda, "Olga") }
                val noMeLee = runBlocking { getString(Res.string.curacion_banda_no_me_lee, "Olga") }
                val t3 = runBlocking { getString(Res.string.curacion_sin_paquete) }
                assertFalse("los dos textos tienen que ser distintos", noLeLlega == noMeLee)
                onNodeWithText(noLeLlega).assertIsDisplayed()
                onNodeWithText(noMeLee).assertDoesNotExist()
                onNodeWithText(t3).assertIsDisplayed()
                c = contacto(sinCura.copy(noMeLee = true), puedoRehacer = true)
                waitForIdle()
                onNodeWithText(noMeLee).assertIsDisplayed()
                onNodeWithText(noLeLlega).assertDoesNotExist()
                c = contacto(sinCura.copy(apretones = 0), puedoRehacer = true)
                waitForIdle()
                onNodeWithText(t3).assertDoesNotExist()
            }
        } finally {
            s.close()
            dir.deleteRecursively()
        }
    }

    private fun pintar(nombre: String, contenido: @androidx.compose.runtime.Composable () -> Unit): java.awt.image.BufferedImage {
        val escena = ImageComposeScene(width = 900, height = 700, density = Density(1f)) {
            TemaPrivChat { Box(Modifier.fillMaxSize()) { contenido() } }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(20) {
                reloj += 50_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(30)
            }
            File(salida, "$nombre.png").writeBytes(png)
            return javax.imageio.ImageIO.read(ByteArrayInputStream(png))
        } finally {
            escena.close()
        }
    }

    @Test
    fun laConversacionDeVerdadPintaLasBandas() {
        val dir = Files.createTempDirectory("privchat-curacion").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la curacion".toCharArray()))
        s.preferencias.condicionesAceptadas = true
        try {
            sembrarDemo(s, "es")
            val real = s.engine.state.value.contacts.first()
            val mensajes = s.engine.state.value.messages(real.peerId)
            val medio = mensajes.getOrNull(mensajes.size / 2)?.createdAt ?: ahora
            val nada = pintar("pc-nada") {
                Conversacion(s, real.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes,
                    contacto = real.copy(curacion = CuracionUi(CuracionUi.ESTADO_RESTABLECIENDO, desde = ahora - 60, apretones = 1)))
            }
            val t2 = pintar("pc-t2-t3") {
                Conversacion(s, real.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes,
                    contacto = real.copy(puedoRehacerSesion = false, curacion = CuracionUi(CuracionUi.ESTADO_SIN_CURA, desde = ahora - 90_000, apretones = 2)))
            }
            pintar("pc-t4-t1") {
                Conversacion(s, real.peerId, esGrupo = false, soloLectura = false, mensajes = mensajes,
                    contacto = real.copy(curacion = CuracionUi(CuracionUi.ESTADO_RESTABLECIENDO, desde = medio, apretones = 0, restablecidaEn = medio, vecesEstaSemana = 3)))
            }
            // La banda T2 está arriba, bajo la cabecera: esa franja tiene que cambiar.
            var distintos = 0
            for (y in 60 until 260 step 2) for (x in 20 until 880 step 2) if (nada.getRGB(x, y) != t2.getRGB(x, y)) distintos++
            assertTrue("con T2 la franja de avisos tiene que cambiar ($distintos píxeles distintos)", distintos > 2_000)
        } finally {
            s.close()
            dir.deleteRecursively()
        }
    }
}
