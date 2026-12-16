package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import es.secureaudit.privchat.llamada.FuentePantalla
import es.secureaudit.privchat.llamada.MediosVideoSala
import java.awt.image.BufferedImage
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.imageio.ImageIO
import kotlin.concurrent.thread

/**
 * Cámara y pantallas **con el H.264 del sistema y sin webcam**, para las
 * pruebas con un aparato de verdad (`SalaConAparatoRealTest`): la «cámara» es
 * un dibujo que se mueve (barras y un cuadrado, con el color de [tono]),
 * codificado con el mismo codificador que usa la app ([H264Nativo]: Media
 * Foundation en Windows); cada pantalla descodifica con el descodificador de
 * la app y cuenta las imágenes que salen. Así lo que el teléfono recibe es
 * H.264 de verdad —lo tiene que abrir su `MediaCodec`— y lo que manda su
 * cámara se descodifica aquí, y se puede guardar para verlo ([guardar]).
 */
internal class VideoSintetico(val tono: Int) : MediosVideoSala {
    companion object {
        const val ANCHO = 320
        const val ALTO = 240

        /** Si este PC codifica y descodifica H.264 (si no, el escritorio de la prueba va sin vídeo). */
        val disponible: Boolean by lazy { runCatching { H264Nativo.puedeCodificar && H264Nativo.puedeVer }.getOrDefault(false) }
    }

    class Pantalla {
        var dec = 0L
        val imagenes = AtomicLong()
        @Volatile var ancho = 0
        @Volatile var alto = 0
        @Volatile var ultima: ByteArray? = null
        @Volatile var giro = 0
    }

    @Volatile private var camaraViva = false
    @Volatile private var forzarClave = false
    private val vuelta = AtomicInteger()
    val emitidos = AtomicLong()

    /** 02-12 (girar en la sala de Android): los claves que ha sacado la cámara y las veces que se los han pedido. */
    val clavesEmitidas = AtomicLong()
    val clavesPedidasCamara = AtomicLong()
    val pantallas = ConcurrentHashMap<String, Pantalla>()

    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        check(H264Nativo.puedeCodificar) { "sin codificador H.264" }
        camaraViva = true
        val mia = vuelta.incrementAndGet()
        thread(name = "video-sintetico-camara", isDaemon = true) {
            val cod = H264Nativo.codificadorCrear(ANCHO, ALTO, 15, 140_000)
            if (cod == 0L) {
                camaraViva = false
                return@thread
            }
            val nv12 = ByteArray(ANCHO * ALTO * 3 / 2)
            val inicio = System.nanoTime()
            var n = 0L
            try {
                while (camaraViva && vuelta.get() == mia) {
                    dibujar(nv12, n)
                    val clave = forzarClave
                    forzarClave = false
                    H264Nativo.codificar(cod, nv12, clave)?.let { r ->
                        if (r.size > 1) {
                            alFotograma(r.copyOfRange(1, r.size), r[0].toInt() != 0, 0)
                            emitidos.incrementAndGet()
                            if (r[0].toInt() != 0) clavesEmitidas.incrementAndGet()
                        }
                    }
                    n++
                    val espera = (inicio + n * 66_666_667L - System.nanoTime()) / 1_000_000L
                    if (espera > 0) Thread.sleep(espera)
                }
            } finally {
                H264Nativo.cerrar(cod)
            }
        }
    }

    /** Barras en diagonal que avanzan y un cuadrado claro que cruza: se ve que se mueve, y de quién es por el color. */
    private fun dibujar(nv12: ByteArray, n: Long) {
        val paso = (n * 4).toInt()
        val cx = ((n * 6) % (ANCHO - 60)).toInt()
        for (y in 0 until ALTO) {
            for (x in 0 until ANCHO) {
                val enCuadrado = x in cx until cx + 60 && y in 90 until 150
                nv12[y * ANCHO + x] = (if (enCuadrado) 235 else if ((x + y + paso) % 64 < 32) 170 else 70).toByte()
            }
        }
        val uv0 = ANCHO * ALTO
        val u = (128 + 18 * ((tono % 5) - 2)).toByte()
        val v = (128 - 22 * ((tono % 3) - 1)).toByte()
        var i = uv0
        while (i < nv12.size) {
            nv12[i] = u
            nv12[i + 1] = v
            i += 2
        }
    }

    override fun pedirClave() {
        clavesPedidasCamara.incrementAndGet()
        forzarClave = true
    }

    override fun pedirClavePantalla() {
        miPantalla?.pedirClave()
    }

    /** Las pantallas compartidas de los demás (opción B: su segundo flujo), con su descodificador y su cuenta. */
    val compartidas = ConcurrentHashMap<String, Pantalla>()

    override fun pintarPantalla(peerId: String, f: EncuadreVideo.Fotograma): Boolean = pintarEn(compartidas, peerId, f)

    override fun soltarPantalla(peerId: String) {
        val p = compartidas.remove(peerId) ?: return
        synchronized(p) {
            if (p.dec != 0L) H264Nativo.cerrar(p.dec)
            p.dec = 0L
        }
    }

    fun dePantalla(peerId: String): Long = compartidas[peerId]?.imagenes?.get() ?: 0

    // ---- Bloque 6: una pantalla compartida DIBUJADA (nunca la de quien usa el PC), por el emisor de producción ----

    /** Lo que se enseña: el documento o, con esto, la hoja de cálculo (una pantalla nueva). */
    @Volatile var hojaEnPantalla = false
    @Volatile private var miPantalla: EmisorPantallaJvm? = null

    override fun empezarPantalla(fuente: FuentePantalla, listo: () -> Boolean, alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) {
        val e = EmisorPantallaJvm(ventanas = { emptyList() }, dibujada = { z -> pantallaDibujada(z.width, z.height, hojaEnPantalla) })
        miPantalla?.parar()
        miPantalla = e
        e.empezar(fuente, listo, {}, alFotograma)
    }

    override fun pararPantalla() {
        miPantalla?.parar()
        miPantalla = null
    }

    private fun pantallaDibujada(w: Int, h: Int, hoja: Boolean): BufferedImage {
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING, java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.color = java.awt.Color(243, 243, 243); g.fillRect(0, 0, w, h)
        g.color = java.awt.Color(225, 228, 232); g.fillRect(0, 0, w, 36)
        g.color = java.awt.Color(40, 40, 40); g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 14)
        g.drawString(if (hoja) "Presupuesto 2027.ods — pantalla de prueba de PrivChat" else "Acta 30-11.odt — pantalla de prueba de PrivChat", 16, 23)
        g.color = java.awt.Color.WHITE; g.fillRect(40, 44, w - 80, h - 52)
        g.color = java.awt.Color(30, 30, 30)
        if (hoja) {
            g.font = java.awt.Font(java.awt.Font.SANS_SERIF, java.awt.Font.PLAIN, 13)
            val r = java.util.Random(7)
            for (fila in 0 until (h - 70) / 22) for (col in 0 until (w - 80) / 120) {
                val x = 40 + col * 120; val y = 50 + fila * 22
                g.color = java.awt.Color(210, 214, 220); g.drawRect(x, y, 120, 22)
                g.color = java.awt.Color(30, 30, 30)
                g.drawString(if (fila == 0) "Columna ${'A' + col}" else if (col == 0) "Partida $fila" else "%,.2f €".format(r.nextInt(900_000) / 100.0), x + 6, y + 16)
            }
        } else {
            g.font = java.awt.Font(java.awt.Font.SERIF, java.awt.Font.BOLD, 22); g.drawString("Acta de la reunión", 80, 90)
            g.font = java.awt.Font(java.awt.Font.SERIF, java.awt.Font.PLAIN, 15)
            val texto = "Se acuerda mover la entrega del segundo lote al día 12 y revisar el presupuesto de transporte, que sube un 7,5 %."
            var y = 130
            var n = 1
            while (y < h - 20) { g.drawString("$n. $texto", 80, y); y += 24; n++ }
        }
        g.dispose()
        return img
    }

    override fun pararCamara() {
        camaraViva = false
        vuelta.incrementAndGet()
    }

    override fun pintar(peerId: String, f: EncuadreVideo.Fotograma): Boolean = pintarEn(pantallas, peerId, f)

    private fun pintarEn(donde: ConcurrentHashMap<String, Pantalla>, peerId: String, f: EncuadreVideo.Fotograma): Boolean {
        val p = donde.getOrPut(peerId) { Pantalla() }
        synchronized(p) {
            if (p.dec == 0L) {
                if (!f.clave) return true
                p.dec = H264Nativo.decodificadorCrear()
                if (p.dec == 0L) return false
            }
            val r = H264Nativo.decodificar(p.dec, f.datos) ?: return true
            if (r.size < 8) return true
            val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
            val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
            if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return true
            p.ancho = w
            p.alto = h
            p.giro = f.giro
            p.ultima = r
            p.imagenes.incrementAndGet()
        }
        return true
    }

    override fun soltar(peerId: String) {
        val p = pantallas.remove(peerId) ?: return
        synchronized(p) {
            if (p.dec != 0L) H264Nativo.cerrar(p.dec)
            p.dec = 0L
        }
    }

    override fun parar() {
        pararCamara()
        pararPantalla()
        for (k in pantallas.keys.toList()) soltar(k)
        for (k in compartidas.keys.toList()) soltarPantalla(k)
    }

    fun de(peerId: String): Long = pantallas[peerId]?.imagenes?.get() ?: 0

    /** La última imagen descodificada de [peerId], a un PNG (tal como llega, sin enderezar). False si no hay. */
    fun guardar(peerId: String, archivo: File): Boolean = guardarDe(pantallas, peerId, archivo)

    /** O333: la última imagen de la **pantalla compartida** de [peerId] (su segundo flujo), a un PNG. False si no hay. */
    fun guardarPantalla(peerId: String, archivo: File): Boolean = guardarDe(compartidas, peerId, archivo)

    private fun guardarDe(donde: Map<String, Pantalla>, peerId: String, archivo: File): Boolean {
        val p = donde[peerId] ?: return false
        val r = p.ultima ?: return false
        val w = p.ancho
        val h = p.alto
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) {
            val i = 8 + (y * w + x) * 4
            img.setRGB(x, y, ((r[i].toInt() and 0xff) shl 16) or ((r[i + 1].toInt() and 0xff) shl 8) or (r[i + 2].toInt() and 0xff))
        }
        return ImageIO.write(img, "png", archivo)
    }
}
