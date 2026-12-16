@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.anadir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.contacts_paste_invitation
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_titulo
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_unirse_canal
import es.secureaudit.privchat.escritorio.app.recursos.fab_nuevo
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.Locale

/**
 * La lista de chats vacía (2.22.1): la pantalla principal **de verdad**
 * (`PantallaPrincipal` sobre un almacén cifrado recién estrenado, sin Tor),
 * en modo PC (1100 px) y en modo teléfono (390 px, por debajo de los 700 dp
 * en que se pasa al teléfono), claro y oscuro, en los cuatro idiomas, y en
 * el teléfono también con la letra al 130 %. Deja las imágenes en
 * build/capturas-bienvenida para mirarlas a ojo: lo que se comprueba aquí es
 * que se componen sin romperse, no cómo quedan.
 */
class BienvenidaCapturaTest {

    private val salida = File("build/capturas-bienvenida").apply { mkdirs() }

    private fun servicios(): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-bienvenida").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para la bienvenida".toCharArray())
        return ServiciosEscritorio(almacen).also { it.preferencias.condicionesAceptadas = true }
    }

    private fun dibujar(s: ServiciosEscritorio, nombre: String, ancho: Int, alto: Int, oscuro: Boolean, letra: Float) {
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f, letra)) {
            TemaPrivChat(oscuro) {
                Surface(Modifier.fillMaxSize()) {
                    // Con `pantallaDePrueba` no se enganchan los avisos de la bandeja.
                    PantallaPrincipal(
                        servicios = s,
                        hayNativa = true,
                        tema = if (oscuro) Preferencias.Tema.OSCURO else Preferencias.Tema.CLARO,
                        alCambiarTema = {},
                        alBorrarTodo = {},
                        pantallaDePrueba = "vacio",
                    )
                }
            }
        }
        try {
            var reloj = 0L
            var png = ByteArray(0)
            repeat(12) {
                reloj += 100_000_000L
                png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
                Thread.sleep(30)
            }
            File(salida, "$nombre.png").writeBytes(png)
            assertTrue("$nombre sale casi vacía", png.size > 10_000)
        } finally {
            escena.close()
        }
    }

    @Test
    fun laListaVaciaSeDibujaEnPcYEnTelefono() {
        val antes = Locale.getDefault()
        val s = servicios()
        try {
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                for (oscuro in listOf(false, true)) {
                    val tono = if (oscuro) "oscuro" else "claro"
                    dibujar(s, "pc-$idioma-$tono", 1100, 760, oscuro, 1f)
                    dibujar(s, "telefono-$idioma-$tono", 390, 844, oscuro, 1f)
                }
                dibujar(s, "telefono-$idioma-claro-letra130", 390, 844, false, 1.3f)
            }
        } finally {
            Locale.setDefault(antes)
            s.close()
        }
    }

    /**
     * En el teléfono (390 px), sin conversaciones: la bienvenida está, el
     * último botón se alcanza con el scroll, el flotante «Nuevo…» no sale
     * (sobra: la bienvenida ya trae sus botones) y «Pegar una invitación»
     * abre el mismo diálogo de añadir de siempre.
     */
    @Test
    fun enElTelefonoLaBienvenidaSeRecorreYAbreLoDeSiempre() = runDesktopComposeUiTest(width = 390, height = 700) {
        val s = servicios()
        try {
            setContent {
                TemaPrivChat(false) {
                    Surface(Modifier.fillMaxSize()) {
                        PantallaPrincipal(s, hayNativa = true, tema = Preferencias.Tema.CLARO, alCambiarTema = {}, alBorrarTodo = {}, pantallaDePrueba = "vacio")
                    }
                }
            }
            val texto = { r: org.jetbrains.compose.resources.StringResource -> runBlocking { getString(r) } }
            onNodeWithText(texto(Res.string.lista_vacia_titulo)).assertIsDisplayed()
            onNodeWithText(texto(Res.string.fab_nuevo)).assertDoesNotExist()
            onNodeWithText(texto(Res.string.lista_vacia_unirse_canal)).performScrollTo().assertIsDisplayed()
            onNodeWithText(texto(Res.string.contacts_paste_invitation)).performScrollTo().performClick()
            waitForIdle()
            onNodeWithText(texto(Res.string.anadir_titulo)).assertIsDisplayed()
        } finally {
            s.close()
        }
    }
}
