package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Rectangle
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import javax.imageio.ImageIO

/**
 * F-B de docs/diseno-vista-llamada.md (§3.2): lo compartido **se lee con el flujo de hoy**. El emisor de pantalla de
 * verdad (con una hoja de cálculo dibujada de 1920×1080 y cifras de 11 pt, sin `Robot`), el cable de verdad
 * ([EncuadreVideo]: 2 200 B cada 100 ms) y el descodificador del sistema, en tiempo real:
 *
 * 1. quieta: el primer clave cabe en el cable y llega en pocos segundos, y lo descodificado **se lee** (≥ 95 % de las
 *    cifras con el lector por plantillas de `LegibilidadPantallaMedidaTest`, cuyo control da 100 % / 40 %);
 * 2. desplazándose (la hoja cambia cada 300 ms durante 2,4 s): **no se manda una ráfaga de P** (como mucho uno), quien
 *    mira se queda con el último fotograma bueno;
 * 3. quieta otra vez: llega un clave nítido de lo nuevo, y se lee.
 *
 * Unos 18 s. Capturas de lo descodificado en build/capturas-sala/legible-*.png.
 */
class EmisorPantallaLegibleTest {

    @Test
    fun loCompartidoSeLeeConElFlujoDeHoyYAlDesplazarseNoHayRafaga() {
        assumeTrue("sin H.264", CamaraNativa.cargar() && H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val m = LegibilidadPantallaMedidaTest()
        val actual = java.util.concurrent.atomic.AtomicReference(m.hoja())
        var desplazada = 0
        val emisor = EncuadreVideo.Emisor()
        val receptor = EncuadreVideo.Receptor()
        val salidos = CopyOnWriteArrayList<Triple<Long, Int, Boolean>>()
        val pantalla = EmisorPantallaJvm(ventanas = { emptyList() }, dibujada = { actual.get() })
        var dec = 0L
        var ultima: BufferedImage? = null
        var ultimaMs = -1L
        val lineas = ArrayList<String>()
        val salida = File("build/capturas-sala").apply { mkdirs() }
        val t0 = System.currentTimeMillis()
        fun ms() = System.currentTimeMillis() - t0
        var primeraMs = -1L
        var leidas1 = 0.0
        try {
            pantalla.empezar(ZonaPantallaJvm(Rectangle(0, 0, 1920, 1080), todaLaPantalla = true), { emisor.pendiente == 0 }, {}) { datos, clave, _ ->
                salidos += Triple(ms(), datos.size, clave)
                emisor.meter(datos, clave, 0)
            }
            var proximo = System.currentTimeMillis()
            var siguienteCambio = 8_000L
            while (ms() < 18_000) {
                proximo += EncuadreVideo.PERIODO_MS
                val espera = proximo - System.currentTimeMillis()
                if (espera > 0) Thread.sleep(espera)
                // Fase 2: desplazarse de 8 s a 10,4 s, una fila cada 300 ms.
                if (ms() >= siguienteCambio && ms() < 10_400) {
                    desplazada++
                    actual.set(m.hoja(desplazada = desplazada))
                    siguienteCambio += 300
                }
                if (ms() in 7_900..8_000 && leidas1 == 0.0) {
                    ultima?.let { leidas1 = m.cifrasLeidas(m.aTamanoOriginal(it)); ImageIO.write(m.aTamanoOriginal(it).getSubimage(0, 36, 720, 300), "png", File(salida, "legible-quieta.png")) }
                }
                for (f in receptor.meter(emisor.siguiente())) {
                    if (dec == 0L) {
                        if (!f.clave) continue
                        dec = H264Nativo.decodificadorCrear()
                    }
                    val r = H264Nativo.decodificar(dec, f.datos) ?: continue
                    val img = m.aImagen(r) ?: continue
                    ultima = if (img.width >= 1280 && img.height >= 720) img.getSubimage(0, 0, 1280, 720) else img
                    ultimaMs = ms()
                    if (primeraMs < 0) primeraMs = ultimaMs
                }
            }
        } finally {
            pantalla.parar()
            if (dec != 0L) H264Nativo.cerrar(dec)
        }
        val fin = ultima!!.let { m.aTamanoOriginal(it) }
        ImageIO.write(fin.getSubimage(0, 36, 720, 300), "png", File(salida, "legible-tras-desplazarse.png"))
        val leidas3 = m.cifrasLeidas(fin, desplazada)
        val durante = salidos.filter { it.first in 8_200..10_400 }
        val claves = salidos.filter { it.third }
        lineas += "primera imagen a los $primeraMs ms · claves: ${claves.map { "${it.second} B a los ${it.first} ms" }}"
        lineas += "quieta: %.1f %% de cifras leídas · desplazándose (8,2–10,4 s): ${durante.size} fotogramas (${durante.map { it.second }}) · tras quedarse quieta: %.1f %% (última imagen a los $ultimaMs ms)".format(leidas1, leidas3)
        lineas += "el mayor: ${salidos.maxOf { it.second }} B · todos: ${salidos.size}"
        println(lineas.joinToString("\n"))
        System.getenv("PRIVCHAT_LEGIBLE_SALIDA")?.let { File(it).appendText(lineas.joinToString("\n") + "\n") }
        assertTrue("nada por encima del tope del cable: ${salidos.maxOf { it.second }}", salidos.all { it.second <= EncuadreVideo.MAX_FOTOGRAMA })
        assertTrue("la primera imagen llega en menos de 8 s: $primeraMs", primeraMs in 0..8_000)
        assertTrue("quieta, se lee (≥ 95 %): $leidas1", leidas1 >= 95.0)
        assertTrue("desplazándose, sin ráfaga de P (como mucho uno): ${durante.size}", durante.size <= 1)
        assertTrue("tras quedarse quieta llega lo nuevo: última imagen a los $ultimaMs ms", ultimaMs > 10_400)
        assertTrue("y se lee (≥ 95 %): $leidas3", leidas3 >= 95.0)
    }
}
