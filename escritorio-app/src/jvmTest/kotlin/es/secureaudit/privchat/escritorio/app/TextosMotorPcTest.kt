package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.chat.TextosMotor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import androidx.compose.ui.ImageComposeScene
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Los textos que pide el motor (§4.125) tienen su cadena en los **cuatro**
 * idiomas del PC y el iPhone, con tantos `%n$s` como argumentos lleva la
 * clave. Se leen los `strings.xml` de los recursos y no `getString`, porque
 * `getString` cae en el inglés cuando falta una traducción y la prueba
 * pasaría sin verla.
 *
 * Si el núcleo añade una clave, primero no compila [recursoMotor] (un `when`
 * sin `else`) y después, si la cadena no está en algún idioma, falla esto.
 */
class TextosMotorPcTest {

    private val idiomas = listOf("values", "values-es", "values-ru", "values-zh")

    private fun cadenas(carpeta: String): Map<String, String> {
        val f = File("src/commonMain/composeResources/$carpeta/strings.xml")
        assertTrue("no está ${f.absolutePath}", f.isFile)
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(f)
        val nodos = doc.getElementsByTagName("string")
        return (0 until nodos.length).associate { i ->
            val n = nodos.item(i)
            n.attributes.getNamedItem("name").nodeValue to n.textContent
        }
    }

    /** Los huecos `%1$s`, `%2$d`… distintos de una cadena. */
    private fun huecos(texto: String): Set<Int> =
        Regex("%(\\d+)\\$[sd]").findAll(texto).map { it.groupValues[1].toInt() }.toSet()

    @Test
    fun cadaClaveTieneSuCadenaEnLosCuatroIdiomasYConSusArgumentos() {
        val porIdioma = idiomas.associateWith { cadenas(it) }
        for (clave in TextosMotor.Clave.entries) {
            val nombre = recursoMotor(clave).key
            assertEquals("la cadena de $clave sigue la norma de nombres", "motor_" + clave.name.lowercase(), nombre)
            for ((idioma, tabla) in porIdioma) {
                val texto = tabla[nombre]
                assertNotNull("falta «$nombre» ($clave) en $idioma", texto)
                assertTrue("«$nombre» vacía en $idioma", texto!!.isNotBlank())
                assertEquals(
                    "«$nombre» en $idioma: $clave lleva ${clave.argumentos} argumentos y la cadena tiene ${huecos(texto)}",
                    (1..clave.argumentos).toSet(),
                    huecos(texto),
                )
            }
        }
    }

    @Test
    fun elTraductorRellenaLosArgumentosEnSuSitio() {
        // Las plantillas se resuelven con huecos de uso privado y se rellenan después.
        val plantilla = "成员 " + huecoMotor(0)
        assertEquals("成员 ab12cd34", rellenarMotor(plantilla, listOf("ab12cd34"), 1))
        assertEquals("Mi Buzón", rellenarMotor("Mi Buzón", emptyList(), 0))
        // Un argumento que no llega queda vacío, nunca el hueco a la vista.
        assertEquals("Adjunto: ", rellenarMotor("Adjunto: " + huecoMotor(0), emptyList(), 1))
        // Un argumento con forma de hueco no se vuelve a rellenar.
        assertEquals("a" + huecoMotor(1) + "b", rellenarMotor(huecoMotor(0) + "b", listOf("a" + huecoMotor(1)), 1))
    }

    @Test
    fun conElTraductorPuestoElMotorPintaEnElIdiomaDeLaVentana() {
        val antes = TextosMotor.traductor
        try {
            val ingles = mapOf(
                TextosMotor.Clave.MIEMBRO to "Member " + huecoMotor(0),
                TextosMotor.Clave.MI_BUZON to "My Mailbox",
            )
            TextosMotor.traductor = { clave, argumentos ->
                rellenarMotor(ingles[clave] ?: error("sin $clave"), argumentos, clave.argumentos)
            }
            assertEquals("Member ab12cd34", TextosMotor.nombreParaPintar(TextosMotor.marcaMiembro("ab12cd34ffff"), "ab12cd34ffff"))
            assertEquals("My Mailbox", TextosMotor.etiquetaParaPintar(TextosMotor.MARCA_BUZON))
            // Lo que escribió una persona no se toca.
            assertEquals("Miembro de la peña", TextosMotor.nombreParaPintar("Miembro de la peña", "ab12cd34ffff"))
        } finally {
            TextosMotor.traductor = antes
        }
    }

    /**
     * El camino de verdad: [InstalarTextosMotor] compuesto (como en `Raiz`)
     * con la máquina en cada idioma, y el motor pidiendo sus textos después,
     * fuera de la composición, como lo hace desde el hilo de red.
     */
    @Test
    fun alComponerSeInstalaElTraductorEnElIdiomaDeLaMaquina() {
        val antesLocale = Locale.getDefault()
        val antes = TextosMotor.traductor
        val esperado = mapOf(
            "es" to listOf("Miembro ab12cd34", "Mi Buzón", "Monero recibido: 0.5 XMR"),
            "en" to listOf("Member ab12cd34", "My Mailbox", "Monero received: 0.5 XMR"),
            "ru" to listOf("Участник ab12cd34", "Мой ящик", "Monero получено: 0.5 XMR"),
            "zh" to listOf("成员 ab12cd34", "我的信箱", "已收到 Monero：0.5 XMR"),
        )
        try {
            for ((idioma, textos) in esperado) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale.forLanguageTag(idioma))
                TextosMotor.traductor = null
                val escena = ImageComposeScene(width = 10, height = 10) { InstalarTextosMotor() }
                try {
                    escena.render()
                } finally {
                    escena.close()
                }
                assertNotNull("sin traductor tras componer en $idioma", TextosMotor.traductor)
                assertEquals(textos[0], TextosMotor.texto(TextosMotor.Clave.MIEMBRO, "ab12cd34"))
                assertEquals(textos[1], TextosMotor.texto(TextosMotor.Clave.MI_BUZON))
                assertEquals(textos[2], TextosMotor.texto(TextosMotor.Clave.PREVIA_PAGO_RECIBIDO, "0.5"))
            }
        } finally {
            Locale.setDefault(antesLocale)
            TextosMotor.traductor = antes
        }
    }
}
