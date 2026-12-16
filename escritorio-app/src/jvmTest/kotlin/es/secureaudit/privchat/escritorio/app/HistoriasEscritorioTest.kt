package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.chat.ChatState
import es.secureaudit.privchat.chat.ClipUi
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.HistoriasAutorUi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.HttpURLConnection
import java.net.URL

/**
 * Historias en el escritorio (fase 2 de docs/diseno-reels.md): lo que se
 * puede comprobar sin ventana. La traduccion del estado no pierde las
 * historias que trae el motor, y la secuencia vacia no abre nada.
 */
class HistoriasEscritorioTest {

    @Test
    fun la_traduccion_del_estado_conserva_las_historias() {
        val clip = ClipUi(
            id = "a".repeat(32), reelId = "b".repeat(32), indice = 0, publicadoEn = 1L, caducaEn = 2L,
            pie = "hola", visto = false, propio = false, autorPeerId = "p", hora = "12:00",
        )
        val contacto = ContactUi(
            peerId = "p", name = "Miembro 12345678", address = null, verified = false, fingerprint = "",
            lastMessage = null, pending = false, ephemeralTtl = null, viaInvitation = null, usedTheirInvitation = false,
        )
        val estado = ChatState(
            contacts = listOf(contacto),
            historias = listOf(HistoriasAutorUi("p", "Miembro 12345678", null, listOf(clip), sinVer = true)),
        )
        val t = Textos(miembro = "Member  ", recibiendo = "Receiving:  ", adjunto = "Attachment:  ", archivo = "file", unaVez = "One-time photo")
        val traducido = traducir(estado, t)
        assertEquals("las historias siguen", 1, traducido.historias.size)
        assertEquals("con su clip", "hola", traducido.historias[0].clips[0].pie)
        assertTrue(traducido.historias[0].sinVer)
    }

    @Test
    fun una_secuencia_vacia_no_abre_nada() {
        assertFalse(reproducirSecuencia(emptyList()))
    }

    @Test
    fun el_servidor_local_sirve_varios_clips_a_la_vez_y_los_olvida() {
        val a = ByteArray(3000) { 1 }
        val b = ByteArray(4000) { 2 }
        val (ca, ua) = ServidorLocal.publicar(a, "historia-1.mp4")
        val (cb, ub) = ServidorLocal.publicar(b, "historia-2.mp4")
        assertTrue(ua != ub)
        assertEquals(3000, (URL(ua).openConnection() as HttpURLConnection).inputStream.readBytes().size)
        assertEquals(4000, (URL(ub).openConnection() as HttpURLConnection).inputStream.readBytes().size)
        ServidorLocal.retirar(ca)
        ServidorLocal.retirar(cb)
        assertEquals(404, (URL(ua).openConnection() as HttpURLConnection).responseCode)
        assertEquals(404, (URL(ub).openConnection() as HttpURLConnection).responseCode)
    }
}
