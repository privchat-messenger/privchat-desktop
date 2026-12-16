package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.agenda.Entrada
import es.secureaudit.privchat.agenda.Momento
import es.secureaudit.privchat.agenda.Regla
import es.secureaudit.privchat.agenda.VistaAgenda
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * La agenda de Mis notas en la ventana (docs/diseno-calendario-notas.md §8):
 * la lista por dias y la hoja de fecha se componen y se dibujan sin romperse,
 * en los cuatro idiomas. Deja las imagenes en build/capturas-agenda para
 * mirarlas a ojo.
 */
class AgendaPcCapturaTest {

    private val hoy = FormatoAgenda.hoy()

    private fun nota(id: String, texto: String, entrada: Entrada?, pendiente: Boolean = false) = MessageUi(
        id = id, outgoing = true, body = texto, attachment = null, state = MessageState.ACKED,
        attemptCount = 0, createdAt = 0.0, time = "10:00", pendiente = pendiente,
        agenda = entrada?.copy(msgId = id),
    )

    private val notas = listOf(
        nota("a", "Dentista", Entrada("", cuando = Momento(hoy, 23 * 60 + 30), etiqueta = 4, avisos = listOf(60, 1440))),
        nota("b", "Pastilla", Entrada("", tipo = Entrada.Tipo.TAREA, cuando = Momento(hoy.masDias(-30), 9 * 60), regla = Regla.deTexto("D;1"))),
        nota("c", "Entregar el informe", Entrada("", tipo = Entrada.Tipo.TAREA, cuando = Momento(hoy.masDias(1), 12 * 60), etiqueta = 2)),
        nota("d", "Cena con Berta", Entrada("", cuando = Momento(hoy.masDias(4), 21 * 60), zona = "Europe/Madrid")),
        nota("e", "Cumpleaños", Entrada("", diaEntero = true, cuando = Momento(hoy.masDias(40), 0), regla = Regla.deTexto("A;1"))),
        nota("f", "Llamar al seguro", Entrada("", tipo = Entrada.Tipo.TAREA, cuando = Momento(hoy.masDias(-2), 10 * 60))),
        nota("g", "Mirar lo del coche", Entrada("", tipo = Entrada.Tipo.TAREA)),
        nota("h", "Una nota de antes", null, pendiente = true),
        nota("i", "Sin fecha ni nada", null),
    )

    private val sueltos = listOf(
        VistaAgenda.Suelto("r", "alicia", "mirar esto", FormatoAgenda.ahora().comoSiFueraUtc().toDouble() + 86_400 * 2, VistaAgenda.Clase.RECORDATORIO),
    )

    private val nada = AccionesAgenda(
        onNueva = { _, _ -> }, onFecha = { _, _ -> }, onQuitarFecha = {}, onHecha = { _, _, _ -> },
        onSaltar = { _, _ -> }, onPosponer = { _, _ -> }, onQuitarPendiente = {}, onQuitarRecordatorio = {},
        onBorrar = {}, onIrA = { _, _ -> },
    )

    private fun dibujar(nombre: String, alto: Int = 1000, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        val salida = File("build/capturas-agenda").apply { mkdirs() }
        val escena = ImageComposeScene(width = 900, height = alto, density = Density(1f)) {
            TemaPrivChat { Surface { contenido() } }
        }
        var reloj = 0L
        repeat(10) { reloj += 100_000_000L; escena.render(reloj) }
        val png = escena.render(reloj).encodeToData(EncodedImageFormat.PNG)!!.bytes
        File(salida, "$nombre.png").writeBytes(png)
        escena.close()
        assertTrue("$nombre sale casi vacia", png.size > 10_000)
    }

    @Test
    fun laAgendaSeDibujaEnLosCuatroIdiomas() {
        val antes = Locale.getDefault()
        try {
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                dibujar("lista-$idioma") {
                    PantallaAgenda(
                        notas = notas, sueltos = sueltos, etiquetas = listOf("", "Curro", "", ""),
                        nombreDeChat = { "Alicia" }, conPin = false,
                        notaDeCabecera = "En este equipo los avisos suenan con PrivChat abierto.",
                        acciones = nada,
                    )
                }
                dibujar("hoja-$idioma", alto = 1400) {
                    HojaFecha(
                        inicial = notas[1].agenda, etiquetas = emptyList(),
                        onGuardar = { _, _ -> }, onQuitar = {}, onDismiss = {},
                    )
                }
                dibujar("momento-$idioma") {
                    MomentoDialog(titulo = "Recordármelo", onElegir = {}, onDismiss = {})
                }
            }
        } finally {
            Locale.setDefault(antes)
        }
    }
}
