@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.canales
import es.secureaudit.privchat.escritorio.app.recursos.pestana_archivados
import kotlinx.coroutines.runBlocking
import org.jetbrains.compose.resources.getString
import org.junit.Test

/**
 * Fallo 93 (03-10-2026): en el PC la fila de pestanas era la misma fila
 * desplazable del telefono, pero sin dedo que la arrastre ni barra que lo
 * diga; en la columna de 400 px «Canales», «Archivados» y el «+» de las
 * carpetas quedaban fuera de la vista y no habia forma de llegar. En el PC
 * los chips que no caben pasan a la linea siguiente.
 *
 * La prueba monta la fila en 400 px (con archivados y dos carpetas, el caso
 * largo) y exige que el ultimo chip, el «+», este a la vista. Con la fila
 * desplazable el nodo existia pero recortado, y `assertIsDisplayed` caia.
 */
class PestanasPcTest {

    @Test
    fun enElPcTodosLosChipsQuedanALaVistaEnLaColumnaDe400px() = runDesktopComposeUiTest(width = 400, height = 300) {
        setContent {
            TemaPrivChat {
                Box(Modifier.width(400.dp)) {
                    Pestanas(
                        actual = Pestana.TODO,
                        hayArchivados = true,
                        personalizadas = listOf(
                            SecureStorage.Pestana("a", "Familia", 0),
                            SecureStorage.Pestana("b", "Trabajo", 1),
                        ),
                        personalActiva = null,
                        alElegir = {},
                        alElegirPersonal = {},
                        alNueva = {},
                        alEditar = {},
                    )
                }
            }
        }
        // La etiqueta sale en el idioma de la maquina: se pide al mismo recurso.
        val canales = runBlocking { getString(Res.string.canales) }
        val archivados = runBlocking { getString(Res.string.pestana_archivados) }
        onNodeWithText(canales).assertIsDisplayed()
        onNodeWithText(archivados).assertIsDisplayed()
        onNodeWithText("Trabajo").assertIsDisplayed()
        onNodeWithText("+").assertIsDisplayed()
    }
}
