package es.secureaudit.privchat.escritorio.app

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * Los recursos de Compose **no** quitan las barras de `\'` y `\"` como hace
 * Android: se pintan tal cual. Se vieron el 08-11-2026 en la Kali («I don\'t
 * have the passphrase», «means \"seen\"»): venían de copiar cadenas del
 * `strings.xml` de Android, donde el apóstrofo sí hay que escaparlo. En los
 * del escritorio se escribe el apóstrofo y la comilla sin más.
 */
class TextosSinEscapesTest {

    @Test
    fun ningunaCadenaLlevaComillasConBarra() {
        val raiz = File("src/commonMain/composeResources")
        val malas = raiz.listFiles().orEmpty()
            .filter { it.isDirectory && it.name.startsWith("values") }
            .mapNotNull { File(it, "strings.xml").takeIf(File::isFile) }
            .flatMap { f ->
                Regex("<string name=\"([^\"]+)\">(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
                    .findAll(f.readText())
                    .filter { "\\'" in it.groupValues[2] || "\\\"" in it.groupValues[2] }
                    .map { "${f.parentFile.name}/${it.groupValues[1]}" }
                    .toList()
            }
        assertEquals(emptyList<String>(), malas)
    }
}
