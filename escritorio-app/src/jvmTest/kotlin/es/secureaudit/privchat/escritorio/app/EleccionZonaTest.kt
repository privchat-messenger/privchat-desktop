package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.llamada.FuentePantalla
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit
import javax.swing.SwingUtilities

/**
 * Bloque 6, «Una ventana» con la opción A (condiciones de la sesión que coordina, 30-11): elegir la zona arrastrando,
 * el mínimo, cancelar con un clic o al colgar, una sola capa aunque se pulse «Compartir» cuatro veces, y el borde rojo
 * por fuera de la zona (que no entra en lo capturado). Sin abrir ninguna ventana.
 */
class EleccionZonaTest {

    private val pantalla = Rectangle(0, 0, 1920, 1080)

    @Test
    fun unClicSinArrastrarOUnaZonaPequenaCancelanYLaMinimaVale() {
        val e = EleccionZona(pantalla)
        // Un clic: sin arrastre, nada.
        e.presionar(500, 400)
        assertNull("un clic sin arrastrar cancela", e.soltar(500, 400))
        // Por debajo del mínimo (200×150): nada.
        e.presionar(100, 100); e.arrastrar(200, 200)
        assertNull("199×150 no llega", e.soltar(299, 250))
        e.presionar(100, 100)
        assertNull("200×149 no llega", e.soltar(300, 249))
        // Justo el mínimo, y arrastrando hacia arriba a la izquierda.
        e.presionar(300, 250)
        assertEquals(Rectangle(100, 100, CuentasPantalla.ZONA_MIN_ANCHO, CuentasPantalla.ZONA_MIN_ALTO), e.soltar(100, 100))
    }

    @Test
    fun arrastrarVariasVecesSeguidasSoloCuentaLaUltimaYSeRecortaALaPantalla() {
        val e = EleccionZona(pantalla)
        // La persona impaciente arrastra, suelta en nada, vuelve a arrastrar: cada vez empieza de cero.
        e.presionar(10, 10); e.arrastrar(50, 50)
        assertNull(e.soltar(50, 50))
        e.presionar(400, 300); e.arrastrar(900, 700); e.arrastrar(1200, 800)
        assertEquals(Rectangle(400, 300, 800, 500), e.soltar(1200, 800))
        // Soltar sin haber presionado (un evento suelto): nada.
        assertNull(e.soltar(700, 700))
        // Hasta fuera de la pantalla: se recorta.
        e.presionar(1700, 900)
        assertEquals(Rectangle(1700, 900, 220, 180), e.soltar(2500, 1500))
        // En la segunda pantalla (a la derecha): las coordenadas de AWT llevan su origen.
        val otra = EleccionZona(Rectangle(1920, 0, 1280, 1024))
        otra.presionar(100, 100)
        assertEquals(Rectangle(2020, 100, 400, 300), otra.soltar(500, 400))
    }

    @Test
    fun elBordeVaPorFueraYNoEntraEnLoCapturadoNiSeTapa() {
        val zona = Rectangle(300, 200, 800, 500)
        val tiras = BordeZona.tiras(zona)
        assertEquals(4, tiras.size)
        assertTrue("ninguna tira pisa la zona: $tiras", tiras.all { it.intersection(zona).isEmpty })
        // Rodean la zona: la de arriba y la de abajo, de un lado a otro; las de los lados, de arriba abajo.
        assertEquals(zona.y - BordeZona.GROSOR, tiras[0].y)
        assertEquals(zona.y + zona.height, tiras[1].y)
        assertEquals(zona.x - BordeZona.GROSOR, tiras[2].x)
        assertEquals(zona.x + zona.width, tiras[3].x)
        assertEquals(zona.width + 2 * BordeZona.GROSOR, tiras[0].width)
        // Son ventanas de PrivChat, pero como no pisan la zona el tapado no pinta nada por ellas.
        val img = BufferedImage(1000, 625, BufferedImage.TYPE_INT_RGB)
        assertEquals(0, CuentasPantalla.tapar(img, zona, 1.25, 1.25, tiras))
    }

    @Test
    fun compartirCuatroVecesAbreUnaCapaYColgarMientrasSeEligeNoComparteNada() {
        val abiertas = CopyOnWriteArrayList<CapaElegirZona>()
        val antes = PantallaCompartidaPc.abrirCapa
        PantallaCompartidaPc.abrirCapa = { abiertas += it }
        try {
            val elegidas = CopyOnWriteArrayList<FuentePantalla?>()
            // «Compartir» cuatro veces seguidas: una sola capa.
            repeat(4) { PantallaCompartidaPc.elegirZona("arrastra") { elegidas += it } }
            esperarEdt()
            assertEquals(1, abiertas.size)
            assertTrue(PantallaCompartidaPc.hayEleccion)
            // Se cuelga mientras se elige: la capa se va, y lo que llega es «nada» (no se comparte).
            PantallaCompartidaPc.cancelarEleccion()
            esperarEdt()
            assertEquals(listOf<FuentePantalla?>(null), elegidas.toList())
            assertFalse(PantallaCompartidaPc.hayEleccion)
            // Soltar después en esa capa ya cerrada no hace nada.
            SwingUtilities.invokeAndWait { abiertas[0].soltarParaPrueba(Rectangle(0, 0, 800, 600)) }
            assertEquals(1, elegidas.size)
            // Y se puede volver a elegir: una capa nueva, que esta vez da su zona.
            PantallaCompartidaPc.elegirZona("arrastra") { elegidas += it }
            esperarEdt()
            assertEquals(2, abiertas.size)
            SwingUtilities.invokeAndWait { abiertas[1].soltarParaPrueba(Rectangle(10, 20, 800, 600)) }
            assertEquals(Rectangle(10, 20, 800, 600), (elegidas.last() as ZonaPantallaJvm).rect)
            assertFalse((elegidas.last() as ZonaPantallaJvm).todaLaPantalla)
            assertFalse(PantallaCompartidaPc.hayEleccion)
        } finally {
            PantallaCompartidaPc.abrirCapa = antes
        }
    }

    private fun esperarEdt() {
        val l = java.util.concurrent.CountDownLatch(1)
        SwingUtilities.invokeLater { l.countDown() }
        l.await(5, TimeUnit.SECONDS)
        SwingUtilities.invokeAndWait {}
    }
}
