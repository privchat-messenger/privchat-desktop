@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.GestorMalla
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.malla_fallo_no_abre
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

/**
 * El motivo de que el nodo no conecte se dice en el idioma de la ventana
 * (§4.125). Antes `GestorMalla` guardaba la frase («no se pudo abrir …») y
 * la sección de la malla la pintaba tal cual, en español con la ventana en
 * ruso o en chino; ahora guarda un tipo y la frase sale de los recursos.
 *
 * Con un nodo TCP que no existe (127.0.0.1:1, conexión rechazada al momento)
 * y la sección de verdad.
 */
class MallaFalloPcTest {

    @Test
    fun unNodoQueNoSeAbreSeDiceConLaCadenaDeLosRecursos() = runDesktopComposeUiTest(width = 700, height = 900) {
        val dir = Files.createTempDirectory("privchat-malla-fallo").toFile()
        val s = ServiciosEscritorio(AlmacenEscritorio.estrenar(dir, "una frase de prueba para la malla".toCharArray()))
        try {
            val direccion = "127.0.0.1:1"
            s.malla.emparejar(GestorMalla.NodoVisto(direccion, direccion))
            assertEquals(GestorMalla.Fallo.NO_SE_ABRE, s.malla.estado.value.fallo)
            setContent {
                TemaPrivChat {
                    Column(Modifier.verticalScroll(rememberScrollState())) { ContenidoMalla(s) }
                }
            }
            val esperado = runBlocking { getString(Res.string.malla_fallo_no_abre, direccion) }
            // La sección reintenta al abrirse: se espera a que el motivo vuelva a estar.
            waitUntil(timeoutMillis = 10_000) { onAllNodes(hasText(esperado)).fetchSemanticsNodes().isNotEmpty() }
        } finally {
            runCatching { s.malla.parar() }
            s.close()
            dir.deleteRecursively()
        }
    }
}
