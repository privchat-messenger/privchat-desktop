@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_grupo_apariencia
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_titulo
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_ambar
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_azul
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_rosa
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_verde
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_color_violeta
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono_hint_pc
import es.secureaudit.privchat.escritorio.app.recursos.apariencia_icono_pendiente
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_aceptar
import es.secureaudit.privchat.escritorio.app.recursos.contacts_my_identity
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir
import es.secureaudit.privchat.escritorio.app.recursos.entrada_abrir_titulo
import es.secureaudit.privchat.escritorio.app.recursos.entrada_estrenar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.identity_wipe
import es.secureaudit.privchat.escritorio.app.recursos.identity_wipe_confirm
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO

/**
 * El color del icono en el PC (Ajustes → Apariencia → «Color del icono»,
 * docs/implementacion.md §4.147), comprobado el 21-11-2026 con **la raíz de
 * verdad** ([Raiz]: la pantalla de entrada, la frase tecleada, el almacén
 * cifrado y los servicios reales, sin Tor porque aquí no se carga la nativa) y
 * **la pantalla de verdad** de Ajustes, sin ventana:
 *
 * 1. Tocar cada color cambia `colorIconoVentana` (lo que `Principal.kt` pinta
 *    en la ventana y la barra de tareas), marca ese color como elegido y queda
 *    guardado en el almacén (se lee de una copia de la carpeta, abierta aparte).
 * 2. Tocar el ya elegido no cambia nada, y la nota del iPhone («iOS no ha
 *    dejado cambiar el icono…», `iconoPendiente`) no sale en el PC.
 * 3. Cerrar y volver a entrar: en la entrada el icono es el verde (el color
 *    no se guarda fuera del almacén) y al abrir vuelve el elegido.
 * 4. Las puertas de prueba tras el cambio del 21-11 en `Raiz.kt`: `--demo` con
 *    y sin `--apariencia`, y `--estrenar` a secas (que ahora lee la guardada).
 *
 * Lo que pasa con el icono tras «Borrar todo» no se exige: se ANOTA en
 * build/icono-ventana/observado.txt (no hay nada escrito sobre qué debe hacer
 * el PC; ver el informe del 21-11).
 */
class IconoVentanaRealTest {

    private val frase = "abeja rio nube ancla musgo"
    private val salida = File("build/icono-ventana").apply { mkdirs() }
    private val observado = File(salida, "observado.txt").also { if (limpiar) { it.delete(); limpiar = false } }

    private companion object {
        /** Las anotaciones se vacían una vez por ejecución, no por prueba. */
        var limpiar = true
    }

    /**
     * Las carpetas de prueba (almacenes cifrados de usar y tirar): se borran al
     * acabar cada prueba. Las que la raíz dejó abiertas no se dejan borrar en
     * Windows hasta que muere la JVM: esas las barre la ejecución siguiente.
     */
    private val temporales = mutableListOf<File>()

    private fun temporal(prefijo: String): File = Files.createTempDirectory(prefijo).toFile().also { temporales += it }

    @org.junit.Before
    fun barrerLasDeOtrasEjecuciones() {
        val viejas = System.currentTimeMillis() - 10 * 60_000L
        File(System.getProperty("java.io.tmpdir")).listFiles { f ->
            f.isDirectory && f.name.startsWith("privchat-icono") && f.lastModified() < viejas
        }?.forEach { it.deleteRecursively() }
    }

    @org.junit.After
    fun borrarTemporales() {
        temporales.forEach { it.deleteRecursively() }
        temporales.clear()
    }

    private fun t(r: StringResource) = runBlocking { getString(r) }
    private fun anotar(linea: String) { println("ICONO: $linea"); observado.appendText(linea + "\n") }

    private fun nombre(c: Acento): String = t(
        when (c) {
            Acento.VERDE -> Res.string.apariencia_color_verde
            Acento.AZUL -> Res.string.apariencia_color_azul
            Acento.VIOLETA -> Res.string.apariencia_color_violeta
            Acento.ROSA -> Res.string.apariencia_color_rosa
            Acento.AMBAR -> Res.string.apariencia_color_ambar
        },
    )

    /** Una copia de la carpeta (sin el cerrojo, que está cogido) para abrirla aparte. */
    private fun copiar(origen: File, prefijo: String): File {
        val copia = temporal(prefijo)
        origen.walkTopDown().filter { it.isFile && it.name != AlmacenEscritorio.CERROJO }.forEach { f ->
            val destino = File(copia, f.relativeTo(origen).path)
            destino.parentFile.mkdirs()
            f.copyTo(destino, overwrite = true)
        }
        return copia
    }

    /** El color del icono que hay GUARDADO en el almacén de [raiz], leído de una copia abierta con la frase. */
    private fun guardado(raiz: File): Acento {
        val copia = copiar(raiz, "privchat-icono-lee")
        try {
            return AlmacenEscritorio.abrir(Fichero(copia.absolutePath), frase.toCharArray()).use { a ->
                Preferencias(a.storage).apariencia.icono
            }
        } finally {
            copia.deleteRecursively()
        }
    }

    private fun ComposeUiTest.hay(texto: String) = onAllNodesWithText(texto).fetchSemanticsNodes().isNotEmpty()

    private fun ComposeUiTest.captura(nombre: String) {
        runCatching {
            val raices = onAllNodes(isRoot())
            val n = raices.fetchSemanticsNodes().size
            ImageIO.write(raices[n - 1].captureToImage().toAwtImage(), "png", File(salida, "$nombre.png"))
        }.onFailure { anotar("captura $nombre: no se pudo (${it.javaClass.simpleName})") }
    }

    /** Entra como una persona: teclea la frase, «Abrir» y, si salen, acepta las condiciones. */
    private fun ComposeUiTest.entrar() {
        waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.entrada_abrir_titulo)) }
        onNode(hasSetTextAction()).performTextInput(frase)
        onNodeWithText(t(Res.string.entrada_abrir)).performClick()
        waitUntil(timeoutMillis = 90_000) { hay(t(Res.string.condiciones_aceptar)) || hay(t(Res.string.ajustes_titulo)) }
        if (hay(t(Res.string.condiciones_aceptar))) {
            onNodeWithText(t(Res.string.condiciones_aceptar)).performClick()
            waitUntil(timeoutMillis = 30_000) { !hay(t(Res.string.condiciones_aceptar)) && hay(t(Res.string.ajustes_titulo)) }
        }
    }

    /** Ajustes → Apariencia, con la tarjeta «Color del icono» entera a la vista. */
    private fun ComposeUiTest.abrirApariencia() {
        onAllNodesWithText(t(Res.string.ajustes_titulo))[0].performClick()
        waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.ajustes_grupo_apariencia)) }
        onAllNodesWithText(t(Res.string.ajustes_grupo_apariencia))[0].performClick()
        waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.apariencia_icono)) }
        onNodeWithText(t(Res.string.apariencia_icono_hint_pc)).performScrollTo()
        onNodeWithText(t(Res.string.apariencia_icono)).assertIsDisplayed()
    }

    /**
     * La muestra de [color] de la tarjeta «Color del icono». El mismo nombre lo
     * llevan las muestras de «Color de la app» (encima): se coge la primera
     * que queda por debajo del título de la tarjeta.
     */
    private fun ComposeUiTest.muestra(color: Acento): SemanticsNodeInteraction {
        val titulo = onNodeWithText(t(Res.string.apariencia_icono)).fetchSemanticsNode().positionInRoot.y
        val todas = onAllNodes(
            hasContentDescription(nombre(color)) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton),
        )
        val i = todas.fetchSemanticsNodes().withIndex()
            .filter { it.value.positionInRoot.y > titulo }
            .minByOrNull { it.value.positionInRoot.y }
            ?: error("no hay muestra «${nombre(color)}» bajo «${t(Res.string.apariencia_icono)}»")
        return todas[i.index]
    }

    private fun ComposeUiTest.exigir(raiz: File, color: Acento, paso: String) {
        waitUntil(timeoutMillis = 10_000) { colorIconoVentana.value == color }
        waitForIdle()
        assertEquals("$paso: el icono de la ventana", color, colorIconoVentana.value)
        for (c in Acento.entries) {
            if (c == color) muestra(c).assertIsSelected() else muestra(c).assertIsNotSelected()
        }
        assertFalse("$paso: la nota del iPhone no es del PC", iconoPendiente.value)
        onAllNodesWithText(t(Res.string.apariencia_icono_pendiente)).assertCountEquals(0)
        assertEquals("$paso: guardado en el almacén", color, guardado(raiz))
        anotar("$paso: colorIconoVentana=${colorIconoVentana.value} elegido=${nombre(color)} guardado=$color nota-iPhone=no")
    }

    @Test
    fun cadaColorCambiaElIconoSeGuardaYVuelveAlEntrar() {
        colorIconoVentana.value = Acento.VERDE
        val raiz = temporal("privchat-icono")
        AlmacenEscritorio.estrenar(Fichero(raiz.absolutePath), frase.toCharArray()).close()

        // 1 y 2: la app entera, entrando con la frase y tocando cada color.
        runDesktopComposeUiTest(width = 1180, height = 800) {
            setContent { Raiz(Fichero(raiz.absolutePath), hayNativa = false) }
            waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.entrada_abrir_titulo)) }
            assertEquals("en la entrada, verde", Acento.VERDE, colorIconoVentana.value)
            entrar()
            assertEquals("recién abierta y sin elegir, verde", Acento.VERDE, colorIconoVentana.value)
            abrirApariencia()
            captura("1-apariencia-verde")
            muestra(Acento.VERDE).assertIsSelected()
            for (c in listOf(Acento.AZUL, Acento.VIOLETA, Acento.ROSA, Acento.AMBAR)) {
                muestra(c).performClick()
                exigir(raiz, c, "tocar ${c.texto}")
                captura("1-apariencia-${c.texto}")
            }
            // El ya elegido: nada cambia y la nota del iPhone no sale.
            muestra(Acento.AMBAR).performClick()
            exigir(raiz, Acento.AMBAR, "tocar ambar otra vez")
            // Vuelta al verde, y se deja el rosa para la segunda parte.
            muestra(Acento.VERDE).performClick()
            exigir(raiz, Acento.VERDE, "vuelta a verde")
            muestra(Acento.ROSA).performClick()
            exigir(raiz, Acento.ROSA, "se deja rosa")
        }

        // 3: «cerrar y volver a abrir». El proceso nuevo empieza en verde; la
        // carpeta es una copia porque la sesión de arriba sigue con el cerrojo.
        val segunda = copiar(raiz, "privchat-icono-2")
        colorIconoVentana.value = Acento.VERDE
        runDesktopComposeUiTest(width = 1180, height = 800) {
            setContent { Raiz(Fichero(segunda.absolutePath), hayNativa = false) }
            waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.entrada_abrir_titulo)) }
            assertEquals("al volver, en la entrada sigue verde", Acento.VERDE, colorIconoVentana.value)
            anotar("reabrir: en la entrada colorIconoVentana=${colorIconoVentana.value}")
            entrar()
            waitUntil(timeoutMillis = 10_000) { colorIconoVentana.value == Acento.ROSA }
            anotar("reabrir: con el almacén abierto colorIconoVentana=${colorIconoVentana.value}")
            abrirApariencia()
            muestra(Acento.ROSA).assertIsSelected()
            captura("2-reabierta-rosa")

            // «Borrar todo» (Mi perfil): qué icono queda en la entrada. Se anota, no se exige.
            onAllNodesWithText(t(Res.string.cerrar)).let { it[it.fetchSemanticsNodes().size - 1].performClick() }
            waitUntil(timeoutMillis = 10_000) { !hay(t(Res.string.apariencia_icono)) }
            onAllNodesWithText(t(Res.string.contacts_my_identity))[0].performClick()
            waitUntil(timeoutMillis = 30_000) { hay(t(Res.string.identity_wipe)) }
            onNodeWithText(t(Res.string.identity_wipe)).performScrollTo().performClick()
            waitUntil(timeoutMillis = 10_000) { hay(t(Res.string.identity_wipe_confirm)) }
            onNodeWithText(t(Res.string.identity_wipe_confirm)).performClick()
            waitUntil(timeoutMillis = 90_000) { hay(t(Res.string.entrada_estrenar_titulo)) }
            waitForIdle()
            assertFalse("borrado de verdad", AlmacenEscritorio.existe(Fichero(segunda.absolutePath)))
            captura("3-tras-borrar-todo")
            anotar("tras «Borrar todo», en la entrada: colorIconoVentana=${colorIconoVentana.value} (el elegido era ROSA)")
        }
        segunda.deleteRecursively()
    }

    @Test
    fun lasPuertasDePruebaSiguenBien() {
        colorIconoVentana.value = Acento.VERDE
        val raiz = temporal("privchat-icono-puertas")
        AlmacenEscritorio.estrenar(Fichero(raiz.absolutePath), frase.toCharArray()).use { a ->
            val p = Preferencias(a.storage)
            p.apariencia = p.apariencia.copy(icono = Acento.VIOLETA)
        }
        assertEquals(Acento.VIOLETA, guardado(raiz))

        // `--demo es --apariencia "v1;icono=azul"`: la pedida, aplicada y guardada.
        val a = copiar(raiz, "privchat-icono-pa")
        colorIconoVentana.value = Acento.VERDE
        runDesktopComposeUiTest(width = 1180, height = 800) {
            setContent {
                Raiz(
                    Fichero(a.absolutePath), hayNativa = false, estrenarDePrueba = true, demoDePrueba = "es",
                    pantallaDePrueba = "ajustes-apariencia", aparienciaDePrueba = "v1;icono=azul",
                )
            }
            waitUntil(timeoutMillis = 90_000) { hay(t(Res.string.apariencia_icono)) }
            waitUntil(timeoutMillis = 10_000) { colorIconoVentana.value == Acento.AZUL }
            onNodeWithText(t(Res.string.apariencia_icono_hint_pc)).performScrollTo()
            muestra(Acento.AZUL).assertIsSelected()
            onAllNodesWithText(t(Res.string.apariencia_icono_pendiente)).assertCountEquals(0)
            captura("4-demo-con-apariencia-azul")
        }
        assertEquals("--apariencia se guarda", Acento.AZUL, guardado(a))

        // `--demo es` a secas: no relee la guardada (así era antes del 21-11): verde.
        val b = copiar(raiz, "privchat-icono-pb")
        colorIconoVentana.value = Acento.VERDE
        runDesktopComposeUiTest(width = 1180, height = 800) {
            setContent {
                Raiz(Fichero(b.absolutePath), hayNativa = false, estrenarDePrueba = true, demoDePrueba = "es", pantallaDePrueba = "ajustes-apariencia")
            }
            waitUntil(timeoutMillis = 90_000) { hay(t(Res.string.apariencia_icono)) }
            waitForIdle()
            onNodeWithText(t(Res.string.apariencia_icono_hint_pc)).performScrollTo()
            anotar("--demo sin --apariencia (guardado violeta): colorIconoVentana=${colorIconoVentana.value}")
            assertEquals("--demo sin --apariencia no relee la guardada", Acento.VERDE, colorIconoVentana.value)
            muestra(Acento.VERDE).assertIsSelected()
            captura("4-demo-sin-apariencia")
        }
        assertEquals("y no la pisa", Acento.VIOLETA, guardado(b))

        // `--estrenar` a secas (la puerta del simulador; lo nuevo del 21-11): la guardada.
        val c = copiar(raiz, "privchat-icono-pc")
        colorIconoVentana.value = Acento.VERDE
        runDesktopComposeUiTest(width = 1180, height = 800) {
            setContent {
                Raiz(Fichero(c.absolutePath), hayNativa = false, estrenarDePrueba = true, pantallaDePrueba = "ajustes-apariencia")
            }
            waitUntil(timeoutMillis = 90_000) { hay(t(Res.string.apariencia_icono)) }
            waitUntil(timeoutMillis = 10_000) { colorIconoVentana.value == Acento.VIOLETA }
            onNodeWithText(t(Res.string.apariencia_icono_hint_pc)).performScrollTo()
            muestra(Acento.VIOLETA).assertIsSelected()
            anotar("--estrenar a secas (guardado violeta): colorIconoVentana=${colorIconoVentana.value}")
            captura("4-estrenar-a-secas-violeta")
        }
        assertTrue(true)
    }
}
