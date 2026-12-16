package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.chat.clipProvisional
import es.secureaudit.privchat.chat.nuevoIdDeMensaje
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

/**
 * 2.24.1. Las fechas en el idioma de la interfaz (con chino y región España
 * la interfaz sale en chino y las fechas también; con un idioma que la app no
 * tiene, la interfaz sale en inglés y las fechas también). Y las historias
 * provisionales del escritorio/iPhone (la construcción del fallo 114).
 */
class FechasYProvisionalesPcTest {

    private val antes: Locale = Locale.getDefault()

    @After
    fun restaurar() {
        Locale.setDefault(antes)
        HistoriasProvisionalesPc.clips.clear()
    }

    // 29-10-2026 12:00 UTC: octubre en cualquier zona.
    private val instante = 1_793_275_200.0
    private val dia = DiaLocal(2026, 10, 29)

    @Test
    fun conChinoYRegionEspanaLasFechasSalenEnChino() {
        Locale.setDefault(Locale.forLanguageTag("zh-ES"))
        assertEquals("el orden del chino", "2026年10月29日", formatearDia(dia))
        assertTrue(horaDe(instante)!!, horaDe(instante)!!.startsWith("10月29日"))
    }

    @Test
    fun conUnIdiomaQueLaAppNoTieneLasFechasSalenEnIngles() {
        Locale.setDefault(Locale.FRANCE)
        assertEquals("29 Oct 2026", formatearDia(dia))
        assertTrue(horaDe(instante)!!, horaDe(instante)!!.contains("Oct"))
        Locale.setDefault(Locale.forLanguageTag("es-ES"))
        assertTrue(formatearDia(dia), formatearDia(dia).contains("oct"))
        Locale.setDefault(Locale.forLanguageTag("ru-RU"))
        assertTrue(formatearDia(dia), formatearDia(dia).contains("окт"))
    }

    @Test
    fun laHistoriaProvisionalSaleYSeVaAlLlegarLaGuardada() {
        val id = nuevoIdDeMensaje()
        val provisional = clipProvisional(id, "a".repeat(32), "hola", System.currentTimeMillis())
        HistoriasProvisionalesPc.clips.add(provisional)
        assertEquals("sin fila, la provisional", listOf(id), HistoriasProvisionalesPc.conLasMias(emptyList()).map { it.id })
        val guardada = provisional.copy(reelId = "r", pie = "hola guardada")
        val juntas = HistoriasProvisionalesPc.conLasMias(listOf(guardada))
        assertEquals("con la fila, una sola", 1, juntas.size)
        assertEquals("y es la guardada", "hola guardada", juntas.single().pie)
        HistoriasProvisionalesPc.quitar(id)
        assertTrue(HistoriasProvisionalesPc.clips.isEmpty())
        assertFalse(HistoriasProvisionalesPc.conLasMias(emptyList()).any { it.id == id })
    }
}
