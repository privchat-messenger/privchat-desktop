package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.Surface
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.privchat.agenda.Entrada
import es.secureaudit.privchat.agenda.Momento
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.diario.AjustesDiario
import es.secureaudit.privchat.diario.DiaDiario
import org.jetbrains.skia.EncodedImageFormat
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * El diario de Mis notas en la ventana (docs/diseno-diario-notas.md §3): lo
 * que rodea a las burbujas de la pagina del dia, el calendario del año y el
 * mapa de actividad se componen y
 * se dibujan sin romperse, en los cuatro idiomas. Deja las imagenes en
 * build/capturas-diario para mirarlas a ojo.
 */
class DiarioPcCapturaTest {

    private val hoy = FormatoAgenda.hoy()
    private val ahora = ahoraMs() / 1000.0

    private fun nota(id: String, texto: String, haceDias: Int, entrada: Entrada? = null) = MessageUi(
        id = id, outgoing = true, body = texto, attachment = null, state = MessageState.ACKED,
        attemptCount = 0, createdAt = ahora - haceDias * 86_400.0, time = "10:00",
        agenda = entrada?.copy(msgId = id),
    )

    // Un año de notas, mas juntas unos dias que otros, para que el mapa tenga los cinco niveles.
    private val notas = listOf(
        nota("hoy-1", "Comprar el regalo de Berta", 0),
        nota("hoy-2", "Idea para el viaje: ir en tren", 0),
        nota("respuesta", "Llamar al dentista", 0),
        nota("cita", "Dentista", 0, Entrada("", cuando = Momento(hoy, 18 * 60))),
    ) + (1..360).flatMap { dia ->
        (0 until (dia * 7 % 11).let { if (it > 8) 0 else it % 9 / 2 + if (dia % 17 == 0) 6 else 0 }).map { nota("d$dia-$it", "Nota $dia", dia) }
    } + nota("hace-un-año", "Hace un año estaba escribiendo esto", 365)

    private val diario = DiarioDeNotas(
        ajustes = AjustesDiario(animo = true, pregunta = true),
        dias = mapOf(hoy to DiaDiario(hoy, animo = 4, respuesta = "respuesta")) +
            (1..120).associate { hoy.masDias(-it.toLong()).let { f -> f to DiaDiario(f, animo = it % 5 + 1) } },
        onAjustes = {}, onAnimo = { _, _ -> }, onResponder = { _, _ -> }, onOcultarRecuerdo = {},
        onMostrarRecuerdos = {}, onNota = {},
    )

    private fun dibujar(nombre: String, ancho: Int, alto: Int, contenido: @androidx.compose.runtime.Composable () -> Unit) {
        val salida = File("build/capturas-diario").apply { mkdirs() }
        val escena = ImageComposeScene(width = ancho, height = alto, density = Density(1f)) {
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
    fun elDiarioSeDibujaEnLosCuatroIdiomas() {
        val antes = Locale.getDefault()
        try {
            for (idioma in listOf("es", "en", "ru", "zh")) {
                Locale.setDefault(if (idioma == "zh") Locale.SIMPLIFIED_CHINESE else Locale(idioma))
                for ((vista, nombre) in listOf(0 to "dia", 1 to "anio", 2 to "actividad")) {
                    dibujar("$nombre-$idioma", ancho = 1100, alto = 800) {
                        val estado = rememberEstadoDiario()
                        estado.vista = vista
                        androidx.compose.foundation.layout.Column {
                            BarraDelDiario(estado, diario)
                            if (vista == 0) {
                                // Lo que va alrededor de las burbujas; las burbujas son las del chat.
                                CabeceraDelDia(estado, notas, emptyList(), diario, hayNotas = true, onIrA = {})
                                RecuerdosDelDia(estado, notas, diario, onIrA = {})
                            } else {
                                VistasDelDiario(estado, notas, emptyList(), diario, onMesDeAgenda = {})
                            }
                        }
                    }
                }
            }
        } finally {
            Locale.setDefault(antes)
        }
    }
}
