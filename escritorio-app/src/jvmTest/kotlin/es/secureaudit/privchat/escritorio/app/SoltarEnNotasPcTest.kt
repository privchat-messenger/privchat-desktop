package es.secureaudit.privchat.escritorio.app

import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.datatransfer.Transferable
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Lo que se aprovecha de un arrastre sobre «Mis notas» (docs/diseno-diario-notas.md §5.5). */
class SoltarEnNotasPcTest {
    private class Arrastre(private val ficheros: List<File>?, private val texto: String?) : Transferable {
        override fun getTransferDataFlavors() =
            listOfNotNull(DataFlavor.javaFileListFlavor.takeIf { ficheros != null }, DataFlavor.stringFlavor.takeIf { texto != null }).toTypedArray()
        override fun isDataFlavorSupported(x: DataFlavor) = x in transferDataFlavors
        override fun getTransferData(x: DataFlavor): Any = if (x == DataFlavor.javaFileListFlavor) ficheros!! else texto!!
    }

    @Test
    fun losArchivosCuentanYLasCarpetasNo() {
        val carpeta = createTempDirectory("soltar").toFile()
        try {
            val a = File(carpeta, "a.pdf").apply { writeText("a") }
            val b = File(carpeta, "b.txt").apply { writeText("b") }
            val sub = File(carpeta, "sub").apply { mkdir() }
            val llegado = soltadoDe(Arrastre(listOf(a, sub, b), "a.pdf\nb.txt"))!!
            assertEquals(listOf(a, b), llegado.ficheros)
            // Con archivos, el texto que los acompaña (sus rutas) no se guarda.
            assertNull(llegado.texto)
        } finally {
            carpeta.deleteRecursively()
        }
    }

    @Test
    fun sinArchivosElTextoEsLaNota() {
        val llegado = soltadoDe(StringSelection("  https://ejemplo.org/a  "))!!
        assertEquals(emptyList<File>(), llegado.ficheros)
        assertEquals("https://ejemplo.org/a", llegado.texto)
    }

    @Test
    fun unaCarpetaSolaOUnTextoVacioNoSonNada() {
        val carpeta = createTempDirectory("soltar").toFile()
        try {
            assertNull(soltadoDe(Arrastre(listOf(carpeta), null)))
            assertNull(soltadoDe(StringSelection("   ")))
        } finally {
            carpeta.deleteRecursively()
        }
    }
}
