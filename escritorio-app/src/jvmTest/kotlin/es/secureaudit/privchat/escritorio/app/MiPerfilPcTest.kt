@file:OptIn(androidx.compose.ui.test.ExperimentalTestApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.DesktopComposeUiTest
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runDesktopComposeUiTest
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Preferencias
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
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
 * §19 de docs/diseno-apariencia.md (aprobado el 16-11) con los servicios de
 * verdad y las pantallas de verdad:
 *
 * - O109-O111: «Mi perfil» con la portada, la foto, el nombre y la frase; la
 *   frase y la portada se guardan en el motor desde sus diálogos.
 * - Perfil del contacto con su portada y su frase.
 * - O113/O114: perfiles del grupo y del canal; el ⋮ se queda con lo de diario.
 * - O115/O118: la lista mezclada por actividad y la búsqueda con «Mensajes».
 * - O116: la búsqueda en un canal, sin tildes y con «1 de N».
 * - O117: la píldora de las listas de elegir.
 *
 * Deja capturas en build/capturas-mi-perfil.
 */
class MiPerfilPcTest {

    private fun t(r: StringResource) = runBlocking { getString(r) }

    private fun servicios(nombre: String): ServiciosEscritorio {
        val dir = Files.createTempDirectory("privchat-$nombre").toFile()
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase de prueba para mi perfil y la busqueda".toCharArray())
        val s = ServiciosEscritorio(almacen)
        s.preferencias.condicionesAceptadas = true
        return s
    }

    private fun DesktopComposeUiTest.capturar(nombre: String) {
        val salida = File("build/capturas-mi-perfil").apply { mkdirs() }
        waitForIdle()
        Thread.sleep(400)
        waitForIdle()
        val raices = onAllNodes(isRoot())
        val img = raices[raices.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage()
        ImageIO.write(img, "png", File(salida, "$nombre.png"))
    }

    private fun DesktopComposeUiTest.esperarTexto(texto: String, substring: Boolean = false) =
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(texto, substring = substring).fetchSemanticsNodes().isNotEmpty() }

    @Composable
    private fun Tema(oscuro: Boolean, contenido: @Composable () -> Unit) {
        TemaPrivChat(oscuro) { Surface { Box(Modifier.fillMaxSize()) { contenido() } } }
    }

    /**
     * 17-11: el ID de peer y la huella, cada uno en su tarjeta, y «Mi QR» de
     * Mi perfil enseña el código sin preguntar a quién se invita.
     */
    @Test
    fun miQrSinPreguntarYTarjetasDeIdYHuella() = runDesktopComposeUiTest(width = 1000, height = 1000) {
        val s = servicios("miqr")
        try {
            setContent { Tema(true) { DialogoIdentidad(s, alBorrarTodo = {}, alCerrar = {}, alMiQr = {}) } }
            // EtiquetaSeccion pinta el título en mayúsculas.
            esperarTexto(t(Res.string.identity_peer_id).uppercase())
            onNodeWithText(t(Res.string.identity_fingerprint).uppercase()).assertExists()
            capturar("17-tarjetas-id-y-huella")
        } finally {
            s.close()
        }
    }

    /** 17-11: en el PC «Copiar enlace» copia y avisa, sin abrir el QR ni preguntar a quién. */
    @Test
    fun copiarEnlaceNoAbreElQr() = runDesktopComposeUiTest(width = 1000, height = 1000) {
        val s = servicios("enlace")
        try {
            setContent { Tema(true) { DialogoIdentidad(s, alBorrarTodo = {}, alCerrar = {}, alMiQr = {}) } }
            esperarTexto(t(Res.string.invitacion_copiar_enlace))
            onNodeWithText(t(Res.string.invitacion_copiar_enlace)).performClick()
            esperarTexto(t(Res.string.miperfil_enlace_copiado))
            assertTrue(onAllNodesWithText(t(Res.string.qr_mi_codigo)).fetchSemanticsNodes().isEmpty())
            assertEquals("Mi enlace", s.engine.state.value.invitations.single().label)
            capturar("19-enlace-copiado")
        } finally {
            s.close()
        }
    }

    @Test
    fun miQrEnsenaElCodigoSinPedirNombre() = runDesktopComposeUiTest(width = 1000, height = 1100) {
        val s = servicios("miqr2")
        try {
            setContent { Tema(true) { DialogoInvitacion(s, dePerfil = true) {} } }
            esperarTexto(t(Res.string.qr_mi_codigo))
            // Sin el campo de «¿a quién invitas?».
            assertTrue(onAllNodesWithText(t(Res.string.invitacion_nombre)).fetchSemanticsNodes().isEmpty())
            assertEquals("Mi QR", s.engine.state.value.invitations.single().label)
            capturar("18-mi-qr-sin-nombre")
        } finally {
            s.close()
        }
    }

    @Test
    fun laFraseCuentaCaracteresDeVerdadYCabeEnElCable() {
        assertEquals(25, contarCaracteres("De viaje hasta el lunes 🌍"))
        assertTrue(cabeFrase("a".repeat(70)))
        assertFalse(cabeFrase("a".repeat(71)))
        // 70 caracteres de 3 bytes = 210 bytes: no caben en los 140 del cable.
        assertFalse(cabeFrase("€".repeat(70)))
        assertTrue(cabeFrase("€".repeat(46)))
        assertEquals("una dos", fraseEnUnaLinea("una\ndos"))
        // La portada: un nombre que esta versión no conoce es «sin portada».
        assertEquals("ocaso", portadaConocida("ocaso"))
        assertEquals(null, portadaConocida("volcan"))
        assertEquals(14, listOf<String?>(null).size + FondosChat.TOKENS.size)
    }

    @Test
    fun miPerfilFraseYPortada() = runDesktopComposeUiTest(width = 1000, height = 1000) {
        val s = servicios("miperfil")
        try {
            s.engine.ponerMiNombre("Daniel")
            setContent { Tema(true) { DialogoIdentidad(s, alBorrarTodo = {}, alCerrar = {}, alMiQr = {}) } }
            esperarTexto("Daniel")
            onNodeWithText(t(Res.string.miperfil_asi_te_ven)).assertExists()
            onNodeWithText(t(Res.string.miperfil_mi_qr)).assertExists()
            onNodeWithText(t(Res.string.invitacion_copiar_enlace)).assertExists()
            // En un PC no se graba: «Mis historias» apagado y «No disponible».
            onNodeWithText(t(Res.string.no_disponible)).assertExists()
            capturar("01-mi-perfil-pc-oscuro")

            // O110: la frase, con su contador, y se guarda en el motor.
            onNodeWithText(t(Res.string.miperfil_sin_frase)).performClick()
            esperarTexto(t(Res.string.miperfil_frase_titulo))
            val frase = "De viaje hasta el lunes 🌍"
            onAllNodes(hasSetTextAction()).let { it[it.fetchSemanticsNodes().size - 1].performTextInput(frase) }
            esperarTexto("25/70")
            capturar("02-dialogo-frase")
            onNodeWithText(t(Res.string.chat_save)).performClick()
            waitUntil(timeoutMillis = 10_000) { s.engine.miEstado() == frase }
            esperarTexto(frase)

            // O111: la portada, por su nombre.
            onNodeWithText(t(Res.string.miperfil_portada)).performClick()
            esperarTexto(t(Res.string.miperfil_portada_explicacion))
            capturar("03-dialogo-portada")
            onNodeWithContentDescription("portada-lavanda").performClick()
            onNodeWithText(t(Res.string.chat_save)).performClick()
            waitUntil(timeoutMillis = 10_000) { s.engine.miPortada() == "lavanda" }
            capturar("04-mi-perfil-con-portada")

            // Nada de lo que había se pierde: identidad, invitaciones, borrar.
            onNodeWithText(t(Res.string.identity_see_invitations)).assertExists()
            onNodeWithText(t(Res.string.identity_copy_id)).assertExists()
            onNodeWithText(t(Res.string.identity_wipe)).assertExists()
            onNodeWithText(t(Res.string.identity_fingerprint_explanation)).assertExists()

            // La foto: ver, cambiar, quitar, con su explicación.
            onNodeWithContentDescription("mi-foto").performClick()
            esperarTexto(t(Res.string.miperfil_foto_explicacion))
            capturar("05-dialogo-foto")
        } finally {
            s.close()
        }
    }

    @Test
    fun miPerfilClaroYComoTelefono() = runDesktopComposeUiTest(width = 390, height = 844) {
        val s = servicios("miperfil-claro")
        try {
            s.engine.ponerMiNombre("Ana de la Peña Fernández-Villaverde")
            s.engine.ponerMiEstado("Una frase bastante larga para ver cómo se corta en dos líneas o no")
            s.engine.ponerMiPortada("garabatos")
            setContent { Tema(false) { DialogoIdentidad(s, alBorrarTodo = {}, alCerrar = {}, comoPagina = true, alMiQr = {}) } }
            esperarTexto("Ana de la Peña", substring = true)
            capturar("06-mi-perfil-telefono-claro")
        } finally {
            s.close()
        }
    }

    @Test
    fun perfilDelContactoConPortadaYFrase() = runDesktopComposeUiTest(width = 1150, height = 900) {
        val s = servicios("contacto")
        try {
            sembrarDemo(s, "es")
            val base = s.engine.state.value.contacts.first { it.name == "Marta" }
            val contacto = base.copy(portada = "ocaso", estado = "De viaje hasta el lunes 🌍")
            setContent {
                Tema(true) {
                    Conversacion(s, contacto.peerId, esGrupo = false, soloLectura = false,
                        mensajes = s.engine.state.value.messages(contacto.peerId), contacto = contacto)
                }
            }
            esperarTexto("Marta")
            // La frase no sale en la cabecera del chat (§19.2)…
            assertTrue(onAllNodesWithText(contacto.estado!!).fetchSemanticsNodes().isEmpty())
            onAllNodesWithText("Marta")[0].performClick()
            // …y sí en su perfil, bajo el nombre, con la portada detrás de la foto.
            esperarTexto(contacto.estado!!)
            onNodeWithContentDescription("portada").assertExists()
            capturar("07-perfil-contacto-portada-frase")
        } finally {
            s.close()
        }
    }

    @Test
    fun perfilDelGrupoYSuMenu() = runDesktopComposeUiTest(width = 1150, height = 900) {
        val s = servicios("grupo")
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Montaña ⚓", "Olga", "quien se apunta", "Qué tal ?", "como estáis?")
            s.engine.refresh()
            val grupo = s.engine.state.value.grupos.first()
            setContent {
                Tema(true) {
                    val estado by s.engine.state.collectAsState()
                    Conversacion(s, grupo.groupId, esGrupo = true, soloLectura = false,
                        mensajes = estado.messages(grupo.groupId), grupo = estado.grupos.first { it.groupId == grupo.groupId },
                        contactos = estado.contacts)
                }
            }
            esperarTexto("Montaña ⚓")
            // El ⋮ se queda con lo de diario.
            onNodeWithText(t(Res.string.opciones)).performClick()
            esperarTexto(t(Res.string.perfil_ver_grupo))
            for (r in listOf(Res.string.chat_ephemeral_menu, Res.string.fondo_menu, Res.string.chat_clear, Res.string.chat_galeria)) onNodeWithText(t(r)).assertExists()
            for (r in listOf(Res.string.denunciar, Res.string.group_menu_members, Res.string.nota_menu, Res.string.encuesta_nueva)) {
                assertTrue("«${t(r)}» sigue en el menú", onAllNodesWithText(t(r)).fetchSemanticsNodes().isEmpty())
            }
            capturar("08-menu-grupo")
            onNodeWithText(t(Res.string.perfil_ver_grupo)).performClick()
            esperarTexto(t(Res.string.perfil_este_grupo).uppercase())
            onNodeWithText(t(Res.string.denunciar)).assertExists()
            onNodeWithText(t(Res.string.nota_menu)).assertExists()
            onNodeWithText(t(Res.string.group_you)).assertExists()
            capturar("09-perfil-grupo")
        } finally {
            s.close()
        }
    }

    @Test
    fun perfilDelCanalYBusquedaSinTildes() = runDesktopComposeUiTest(width = 1150, height = 900) {
        val s = servicios("canal")
        try {
            val id = s.canales.crearCanal("Noticias del barrio", "Lo que pasa en la calle")
            s.canales.publicar(id, "Primera publicación del canal")
            s.canales.publicar(id, "La canción del sábado suena a las diez")
            s.canales.publicar(id, "Otra CANCION, sin tilde")
            setContent {
                Tema(true) {
                    val estado by s.canales.state.collectAsState()
                    estado.propio(id)?.let { PanelCanalPropio(s, it) }
                }
            }
            esperarTexto("Noticias del barrio")
            onAllNodesWithText("Noticias del barrio")[0].performClick()
            esperarTexto(t(Res.string.perfil_este_canal).uppercase())
            esperarTexto("Lo que pasa en la calle")
            onNodeWithText(t(Res.string.canal_corte)).assertExists()
            onNodeWithText(t(Res.string.canal_recortar)).assertExists()
            capturar("10-perfil-canal")
            // Buscar desde el perfil: la píldora, sin tildes.
            onAllNodesWithText(t(Res.string.buscar))[0].performClick()
            esperarTexto(t(Res.string.buscar_placeholder))
            onAllNodes(hasSetTextAction())[0].performTextInput("cancion")
            esperarTexto(runBlocking { getString(Res.string.buscar_n_de_m, 2, 2) })
            capturar("11-canal-busqueda")
        } finally {
            s.close()
        }
    }

    @Test
    fun listaMezcladaPorActividadYBusquedaConMensajes() = runDesktopComposeUiTest(width = 1150, height = 820) {
        val s = servicios("lista")
        try {
            sembrarDemo(s, "es")
            s.engine.seedDemoGrupo("Montaña ⚓", "Olga", "quien se apunta", "Qué tal ?", "como estáis?")
            Thread.sleep(1100)
            val canal = s.canales.crearCanal("Noticias del barrio", "Lo que pasa en la calle")
            s.canales.publicar(canal, "Este sábado, mercadillo en la plaza")
            s.engine.refresh()
            setContent {
                Tema(true) {
                    PantallaPrincipal(s, hayNativa = true, tema = Preferencias.Tema.OSCURO, alCambiarTema = {}, alBorrarTodo = {}, pantallaDePrueba = "lista")
                }
            }
            esperarTexto("Noticias del barrio")
            capturar("12-lista-todo-por-actividad")
            // O118: por la última actividad. El grupo de demostración se siembra con
            // mensajes de hace unos minutos; los contactos y el canal, de ahora (las
            // publicaciones de un canal van al minuto, así que entre ellos puede empatar).
            fun y(texto: String) = onAllNodesWithText(texto)[0].getUnclippedBoundsInRoot().top.value
            assertTrue("el canal recién publicado va por debajo del grupo viejo", y("Noticias del barrio") < y("Montaña ⚓"))
            assertTrue("Marta, de ahora, va por debajo del grupo viejo", y("Marta") < y("Montaña ⚓"))
            assertTrue("Mis notas, sin actividad, no va abajo", y(t(Res.string.notas_titulo)) > y("Andrés"))

            // O115: la píldora; chats por nombre y, debajo, «Mensajes».
            onNodeWithContentDescription(t(Res.string.contacts_search)).performClick()
            esperarTexto(t(Res.string.buscar_placeholder))
            onAllNodes(hasSetTextAction())[0].performTextInput("sabado")
            esperarTexto(t(Res.string.busqueda_mensajes).uppercase())
            assertEquals(2, onAllNodesWithText("sábado", substring = true).fetchSemanticsNodes().size)
            capturar("13-lista-busqueda-mensajes")
            // Tocar el mensaje de Andrés abre su chat con la búsqueda puesta en él.
            onAllNodesWithText("Nos vemos el sábado.", substring = true)[0].performClick()
            esperarTexto(runBlocking { getString(Res.string.buscar_n_de_m, 1, 1) })
            capturar("14-lista-abre-chat-en-el-mensaje")
        } finally {
            s.close()
        }
    }

    @Test
    fun listaComoTelefonoBuscando() = runDesktopComposeUiTest(width = 390, height = 844) {
        val s = servicios("lista-tel")
        try {
            sembrarDemo(s, "es")
            setContent {
                Tema(false) {
                    PantallaPrincipal(s, hayNativa = true, tema = Preferencias.Tema.CLARO, alCambiarTema = {}, alBorrarTodo = {}, pantallaDePrueba = "lista")
                }
            }
            esperarTexto("Marta")
            onNodeWithContentDescription(t(Res.string.chat_search)).performClick()
            esperarTexto(t(Res.string.buscar_placeholder))
            onAllNodes(hasSetTextAction())[0].performTextInput("aqui")
            esperarTexto(t(Res.string.busqueda_mensajes).uppercase())
            capturar("15-lista-telefono-busqueda-claro")
        } finally {
            s.close()
        }
    }

    @Test
    fun reenviarConPildoraSinTildes() = runDesktopComposeUiTest(width = 900, height = 800) {
        val s = servicios("reenviar")
        try {
            sembrarDemo(s, "es")
            val contactos = s.engine.state.value.contacts.map { it.copy(tieneSesion = true) }
            val m = MessageUi(id = "x", outgoing = true, body = "hola", attachment = null, state = MessageState.ACKED,
                attemptCount = 0, createdAt = 1.0, time = "")
            setContent { Tema(true) { DialogoReenviar(s, listOf(m), contactos) {} } }
            esperarTexto("Marta")
            onAllNodes(hasSetTextAction())[0].performTextInput("lucia")
            waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("Marta").fetchSemanticsNodes().isEmpty() }
            onNodeWithText("Lucía").assertExists()
            capturar("16-reenviar-pildora")
        } finally {
            s.close()
        }
    }
}
