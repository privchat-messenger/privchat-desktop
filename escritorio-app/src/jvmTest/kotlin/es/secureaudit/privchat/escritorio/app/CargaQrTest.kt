package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.Invitation
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue

/**
 * [CargaQr]: el texto del QR desde sus bytes crudos, porque el de Apple se
 * corta en el primer byte 00 (15-11-2026).
 */
class CargaQrTest {

    private fun hex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }

    /**
     * La carga REAL que dio CoreImage en el Mac (`errorCorrectedPayload`) para el
     * QR de una invitación del emulador privchat_b, cuyo peer_id es
     * 9c28e2ebe24b7900…: Apple devolvió 27 caracteres, cortados en ese 00.
     */
    private val cargaApple = hex(
        "70147350434b01e1f54837e5fd2b54e6f5fe2a7ca4119d9c28e2ebe24b79006def5293cff72af3aae69fbb2e0211d4e1" +
            "4ea848f72077a13e366c66376f696f646c63697271677a62367a79346465716d377470743474696e7a676a687134377a" +
            "7576626369743632663573636a7561642e6f6e696f6e00ec11ec11ec11ec11ec11ec11ec11ec11ec",
    )
    private val textoCortadoDeApple = String(hex("50434b01e1f54837e5fd2b54e6f5fe2a7ca4119d9c28e2ebe24b79"), Charsets.ISO_8859_1)

    @Test
    fun laInvitacionConUnCeroSaleEntera() {
        val texto = CargaQr.texto(cargaApple, 6, textoCortadoDeApple)!!
        assertEquals(115, texto.length)
        val leida = Invitation.leer(texto) as Invitation.Leida.Compacta
        assertTrue(leida.compacta.peerId, leida.compacta.peerId.startsWith("9c28e2ebe24b7900"))
        assertTrue(leida.compacta.address.endsWith(".onion"))
        // La huella que enseña «Mi identidad» en el emulador.
        assertEquals("314245247483425785441885565686", Invitation.huellaDe(texto)!!.filter { it.isDigit() })
        // Y lo que cae en el campo de texto: base64, como en Android.
        assertTrue(Invitation.asPastableText(texto).startsWith("UENL"))
    }

    @Test
    fun elTextoDeAppleNoSirve() {
        // El control: lo que daba Apple no es una invitación entera.
        assertEquals(27, textoCortadoDeApple.length)
        assertNull(Invitation.huellaDe(textoCortadoDeApple))
    }

    /** Escritor de bits para armar cargas de prueba. */
    private class Bits {
        private val bits = ArrayList<Int>()
        fun pon(v: Int, n: Int) = apply { for (i in n - 1 downTo 0) bits.add((v ushr i) and 1) }
        fun bytes(): ByteArray {
            while (bits.size % 8 != 0) bits.add(0)
            return ByteArray(bits.size / 8) { i -> (0 until 8).fold(0) { a, j -> (a shl 1) or bits[8 * i + j] }.toByte() }
        }
    }

    @Test
    fun textoUtf8LimpioSaleComoTexto() {
        val utf8 = "https://privchat.wiki/es/i#UENL ñ".encodeToByteArray()
        val c = Bits().pon(0b0100, 4).pon(utf8.size, 8).also { b -> utf8.forEach { b.pon(it.toInt() and 0xff, 8) } }.pon(0, 4).bytes()
        assertEquals("https://privchat.wiki/es/i#UENL ñ", CargaQr.texto(c, 3, null))
    }

    @Test
    fun numericoYAlfanumerico() {
        // «AC-42» alfanumérico + «0123456» numérico, versión 1.
        val c = Bits()
            .pon(0b0010, 4).pon(5, 9).pon(10 * 45 + 12, 11).pon(41 * 45 + 4, 11).pon(2, 6)
            .pon(0b0001, 4).pon(7, 10).pon(12, 10).pon(345, 10).pon(6, 4)
            .pon(0, 4).bytes()
        assertEquals("AC-420123456", CargaQr.texto(c, 1, null))
    }

    @Test
    fun aPartirDeLaVersion10LaCuentaDeBytesVaEn16Bits() {
        val datos = ByteArray(300) { (it * 7).toByte() }
        val b = Bits().pon(0b0100, 4).pon(datos.size, 16)
        datos.forEach { b.pon(it.toInt() and 0xff, 8) }
        val texto = CargaQr.texto(b.pon(0, 4).bytes(), 12, null)!!
        assertEquals(datos.toList(), texto.toByteArray(Charsets.ISO_8859_1).toList())
    }

    @Test
    fun loQueNoSeEntiendeDevuelveLoDeApple() {
        assertEquals("apple", CargaQr.texto(null, 6, "apple"))
        // Kanji: no lo pintamos nosotros.
        assertEquals("apple", CargaQr.texto(Bits().pon(0b1000, 4).pon(1, 8).pon(0, 13).bytes(), 1, "apple"))
        // Una carga que se acaba a mitad del segmento.
        assertEquals("apple", CargaQr.texto(Bits().pon(0b0100, 4).pon(50, 8).pon(0x41, 8).bytes(), 1, "apple"))
        // Una versión imposible.
        assertEquals("apple", CargaQr.texto(cargaApple, 0, "apple"))
    }
}
