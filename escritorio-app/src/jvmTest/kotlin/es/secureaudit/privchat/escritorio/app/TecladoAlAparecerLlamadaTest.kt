package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Test

/**
 * O315 (29-11-2026): al aparecer la pantalla de una llamada en el teléfono, el teclado se cierra y el campo de texto
 * pierde el foco. En el escritorio no cambia nada. (El teléfono se simula con `enUnTelefono`; en el JVM [enTelefono]
 * es false.)
 */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
class TecladoAlAparecerLlamadaTest {

    private fun ronda(enUnTelefono: Boolean, focoAlFinal: Boolean) = runDesktopComposeUiTest {
        var llamada by mutableStateOf(false)
        setContent {
            Column {
                var texto by remember { mutableStateOf("") }
                TextField(texto, { texto = it }, Modifier.testTag("campo"))
                if (llamada) {
                    CerrarTecladoAlAparecer(Unit, enUnTelefono = enUnTelefono)
                    Text("llamada")
                }
            }
        }
        onNodeWithTag("campo").performClick()
        onNodeWithTag("campo").performTextInput("hola")
        onNodeWithTag("campo").assertIsFocused()
        // Entra la llamada con el teclado abierto.
        llamada = true
        waitForIdle()
        if (focoAlFinal) onNodeWithTag("campo").assertIsFocused() else onNodeWithTag("campo").assertIsNotFocused()
    }

    @Test
    fun enElTelefonoAlAparecerLaLlamadaElCampoPierdeElFoco() = ronda(enUnTelefono = true, focoAlFinal = false)

    @Test
    fun enElEscritorioNoCambiaNada() = ronda(enUnTelefono = false, focoAlFinal = true)
}
