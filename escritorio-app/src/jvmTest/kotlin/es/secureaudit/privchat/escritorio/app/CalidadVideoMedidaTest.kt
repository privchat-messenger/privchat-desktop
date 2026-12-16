package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.DirectoCanal
import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.log10
import kotlin.math.sin

/**
 * **Medida, no prueba** (prueba real, 28-11-2026; decisión O267): la misma escena pasada por el H.264 de la app
 * como lo hace una videollamada 1:1 y como lo hace el directo de canal, y a 640×480, para decir con números en qué
 * difieren y qué costaría subir la resolución. No afirma nada: deja `medida.txt` y unas imágenes en la carpeta que diga
 * `PRIVCHAT_CALIDAD_VIDEO`.
 *
 * La escena es **sintética** (un fondo con textura, letras y una figura que se mueve, con ruido de sensor): la webcam
 * de la máquina de pruebas estaba ocupada. El codificador y el descodificador sí son los de verdad
 * ([H264Nativo]: Media Foundation en Windows, GStreamer en Linux), con los mismos parámetros que usa la app
 * (`MediosVideoJvm`: 320×240, 15 fps, 140 kbit/s), y el reescalado de la webcam es el de la app, copiado tal cual.
 *
 * ```
 * PRIVCHAT_CALIDAD_VIDEO=<carpeta> gradlew :escritorio-app:jvmTest --tests "*CalidadVideoMedidaTest*"
 * ```
 */
class CalidadVideoMedidaTest {
    private companion object {
        const val FPS = 15
        const val FOTOGRAMAS = 300                 // 20 s: dos segmentos de directo
        const val FW = 1280
        const val FH = 720
    }

    /** La escena, a 1280×720 (lo que da una webcam corriente), fotograma [n]. RGB24. */
    private fun escena(n: Int, fondo: BufferedImage, ruido: java.util.Random): ByteArray {
        val img = BufferedImage(FW, FH, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.drawImage(fondo, 0, 0, null)
        // Una «persona» que se mueve despacio, como quien habla a la cámara.
        val cx = FW / 2 + (60 * sin(n / 22.0)).toInt()
        val cy = FH / 2 - 40 + (18 * sin(n / 9.0)).toInt()
        g.color = Color(70, 92, 130); g.fillRoundRect(cx - 230, cy + 130, 460, 400, 120, 120)
        g.color = Color(222, 184, 150); g.fillOval(cx - 120, cy - 150, 240, 300)
        g.color = Color(60, 40, 30); g.fillArc(cx - 125, cy - 165, 250, 190, 0, 180)
        g.color = Color(40, 40, 50); g.fillOval(cx - 60, cy - 30, 26, 16); g.fillOval(cx + 34, cy - 30, 26, 16)
        g.color = Color(150, 60, 60); g.fillRoundRect(cx - 40, cy + 70 + (4 * sin(n / 2.0)).toInt(), 80, 14 + (8 * (1 + sin(n / 2.0))).toInt(), 10, 10)
        // Letras: lo primero que se estropea con poca resolución.
        g.color = Color(245, 245, 235); g.font = Font(Font.SANS_SERIF, Font.BOLD, 34)
        g.drawString("PrivChat · directo de canal · 0123456789", 40, 60)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 22)
        g.drawString("El veloz murciélago hindú comía feliz cardillo y kiwi", 40, FH - 40)
        g.dispose()
        val rgb = ByteArray(FW * FH * 3)
        var i = 0
        for (y in 0 until FH) for (x in 0 until FW) {
            val p = img.getRGB(x, y)
            val r = ruido.nextInt(9) - 4                        // ruido de sensor, el mismo en los tres canales
            rgb[i++] = (((p shr 16) and 0xff) + r).coerceIn(0, 255).toByte()
            rgb[i++] = (((p shr 8) and 0xff) + r).coerceIn(0, 255).toByte()
            rgb[i++] = ((p and 0xff) + r).coerceIn(0, 255).toByte()
        }
        return rgb
    }

    private fun fondo(): BufferedImage {
        val img = BufferedImage(FW, FH, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        val r = java.util.Random(7)
        for (y in 0 until FH) for (x in 0 until FW) {
            val v = 96 + (40 * sin(x / 37.0) * sin(y / 29.0)).toInt() + (y * 40 / FH)
            img.setRGB(x, y, Color((v * 0.55).toInt().coerceIn(0, 255), (v * 0.8).toInt().coerceIn(0, 255), (v * 0.7).toInt().coerceIn(0, 255)).rgb)
        }
        // Una estantería: rayas finas y cajas, detalle de verdad.
        for (k in 0 until 60) {
            g.color = Color(60 + r.nextInt(150), 60 + r.nextInt(150), 60 + r.nextInt(150))
            val x = r.nextInt(FW - 40)
            g.fillRect(x, 90 + r.nextInt(3) * 190, 10 + r.nextInt(26), 150)
        }
        g.color = Color(40, 30, 25)
        for (k in 0 until 4) g.fillRect(0, 86 + k * 190, FW, 6)
        g.dispose()
        return img
    }

    /** El reescalado de la webcam de la app (`MediosVideoJvm.aNv12`), tal cual: recorte a 4:3 y UN punto de cada tantos. */
    private fun aNv12PorPuntos(rgb: ByteArray, w: Int, h: Int, ow: Int, oh: Int): ByteArray {
        val nv12 = ByteArray(ow * oh * 3 / 2)
        val (cw, ch) = if (w * 3 > h * 4) Pair(h * 4 / 3, h) else Pair(w, w * 3 / 4)
        val x0 = (w - cw) / 2
        val y0 = (h - ch) / 2
        val uv0 = ow * oh
        for (y in 0 until oh) {
            val sy = y0 + y * ch / oh
            for (x in 0 until ow) {
                val sx = x0 + x * cw / ow
                val i = (sy * w + sx) * 3
                poner(nv12, ow, uv0, x, y, rgb[i].toInt() and 0xff, rgb[i + 1].toInt() and 0xff, rgb[i + 2].toInt() and 0xff)
            }
        }
        return nv12
    }

    /** Lo mismo promediando el área de cada punto de destino (lo que hace una cámara al dar una resolución menor). */
    private fun aNv12Promediando(rgb: ByteArray, w: Int, h: Int, ow: Int, oh: Int): ByteArray {
        val nv12 = ByteArray(ow * oh * 3 / 2)
        val (cw, ch) = if (w * 3 > h * 4) Pair(h * 4 / 3, h) else Pair(w, w * 3 / 4)
        val x0 = (w - cw) / 2
        val y0 = (h - ch) / 2
        val uv0 = ow * oh
        for (y in 0 until oh) {
            val ya = y0 + y * ch / oh
            val yb = (y0 + (y + 1) * ch / oh).coerceAtLeast(ya + 1)
            for (x in 0 until ow) {
                val xa = x0 + x * cw / ow
                val xb = (x0 + (x + 1) * cw / ow).coerceAtLeast(xa + 1)
                var r = 0; var g = 0; var b = 0; var n = 0
                for (sy in ya until yb) for (sx in xa until xb) {
                    val i = (sy * w + sx) * 3
                    r += rgb[i].toInt() and 0xff; g += rgb[i + 1].toInt() and 0xff; b += rgb[i + 2].toInt() and 0xff; n++
                }
                poner(nv12, ow, uv0, x, y, r / n, g / n, b / n)
            }
        }
        return nv12
    }

    private fun poner(nv12: ByteArray, ow: Int, uv0: Int, x: Int, y: Int, r: Int, g: Int, b: Int) {
        nv12[y * ow + x] = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255).toByte()
        if (y % 2 == 0 && x % 2 == 0) {
            val o = uv0 + (y / 2) * ow + x
            nv12[o] = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
            nv12[o + 1] = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255).toByte()
        }
    }

    /** La referencia: la escena a 640×480 promediada, en RGB (lo mejor que cabría ver «en grande»). */
    private fun referencia(rgb: ByteArray): BufferedImage {
        val ow = 640; val oh = 480
        val img = BufferedImage(ow, oh, BufferedImage.TYPE_INT_RGB)
        val cw = FH * 4 / 3
        val x0 = (FW - cw) / 2
        for (y in 0 until oh) {
            val ya = y * FH / oh; val yb = ((y + 1) * FH / oh).coerceAtLeast(ya + 1)
            for (x in 0 until ow) {
                val xa = x0 + x * cw / ow; val xb = (x0 + (x + 1) * cw / ow).coerceAtLeast(xa + 1)
                var r = 0; var g = 0; var b = 0; var n = 0
                for (sy in ya until yb) for (sx in xa until xb) {
                    val i = (sy * FW + sx) * 3
                    r += rgb[i].toInt() and 0xff; g += rgb[i + 1].toInt() and 0xff; b += rgb[i + 2].toInt() and 0xff; n++
                }
                img.setRGB(x, y, Color(r / n, g / n, b / n).rgb)
            }
        }
        return img
    }

    private fun escalar(img: BufferedImage, w: Int, h: Int): BufferedImage {
        if (img.width == w && img.height == h) return img
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)   // como pinta Compose una imagen ampliada
        g.drawImage(img, 0, 0, w, h, null)
        g.dispose()
        return out
    }

    private fun psnr(a: BufferedImage, b: BufferedImage): Double {
        var suma = 0.0
        for (y in 0 until a.height) for (x in 0 until a.width) {
            val p = a.getRGB(x, y); val q = b.getRGB(x, y)
            val ya = 0.299 * ((p shr 16) and 0xff) + 0.587 * ((p shr 8) and 0xff) + 0.114 * (p and 0xff)
            val yb = 0.299 * ((q shr 16) and 0xff) + 0.587 * ((q shr 8) and 0xff) + 0.114 * (q and 0xff)
            suma += (ya - yb) * (ya - yb)
        }
        val mse = suma / (a.width * a.height)
        return if (mse <= 0.0) 99.0 else 10 * log10(255.0 * 255.0 / mse)
    }

    private fun deRgba(r: ByteArray): BufferedImage? {
        val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
        val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
        if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return null
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        var i = 8
        for (y in 0 until h) for (x in 0 until w) {
            img.setRGB(x, y, ((r[i].toInt() and 0xff) shl 16) or ((r[i + 1].toInt() and 0xff) shl 8) or (r[i + 2].toInt() and 0xff))
            i += 4
        }
        return img
    }

    private class Variante(
        val nombre: String, val ancho: Int, val alto: Int, val tasa: Int, val promediando: Boolean,
        /** Cada cuántos fotogramas se le PIDE un clave además de los suyos (0 = solo al empezar, como la 1:1). */
        val claveCada: Int,
        /** A partir de qué fotograma se cuenta [claveCada]: con 7, se piden en el 7, el 157… (donde al codificador no le toca uno suyo). */
        val desde: Int = 0,
    )

    @Test
    fun laMismaEscenaComoLlamadaComoDirectoYA640x480() {
        val carpeta = System.getenv("PRIVCHAT_CALIDAD_VIDEO")
        assumeTrue("medida a petición: PRIVCHAT_CALIDAD_VIDEO=<carpeta>", !carpeta.isNullOrBlank())
        assumeTrue("esta máquina no tiene el H.264 del sistema", CamaraNativa.cargar() && H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val dir = File(carpeta!!).apply { mkdirs() }
        val variantes = listOf(
            Variante("A · como la videollamada 1:1 (320x240, 140 kbit/s, reescalado de la app)", 320, 240, 140_000, false, 0),
            Variante("B · como el directo de canal (lo mismo + clave pedido cada 10 s)", 320, 240, 140_000, false, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("C · 320x240 a 140 kbit/s, promediando al reducir", 320, 240, 140_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("D · 640x480 a 420 kbit/s (el triple), promediando", 640, 480, 420_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("E · 640x480 a 560 kbit/s (el cuádruple), promediando", 640, 480, 560_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("F · 640x480 a 280 kbit/s (el doble), promediando", 640, 480, 280_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("G · como B, pidiendo el clave donde al codificador NO le toca (fotogramas 7 y 157)", 320, 240, 140_000, false, FPS * DirectoCanal.SEGUNDOS_VIDEO, desde = 7),
            Variante("H · 640x480 a 190 kbit/s (lo que cabe HOY en un segmento), promediando", 640, 480, 190_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("I · 640x480 a 140 kbit/s (la tasa de hoy), promediando", 640, 480, 140_000, true, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            // Bloque 5 (30-11-2026): 640x480 SIN promediar (un punto de cada tantos, como reduce hoy el escritorio), para
            // separar lo que da el tamaño de lo que da promediar (O267, O293).
            Variante("J · 640x480 a 140 kbit/s (la tasa de hoy), SIN promediar", 640, 480, 140_000, false, FPS * DirectoCanal.SEGUNDOS_VIDEO),
            Variante("K · 640x480 a 190 kbit/s (lo que cabe HOY en un segmento), SIN promediar", 640, 480, 190_000, false, FPS * DirectoCanal.SEGUNDOS_VIDEO),
        ).let { todas ->
            // Con `PRIVCHAT_CALIDAD_VARIANTES` (sus letras, p. ej. «ACIJ»), solo esas.
            val letras = System.getenv("PRIVCHAT_CALIDAD_VARIANTES")?.takeIf { it.isNotBlank() }
            if (letras == null) todas else todas.filter { it.nombre.first() in letras }
        }
        val fondo = fondo()
        val salida = StringBuilder()
        salida.append("java ${System.getProperty("java.version")} · ${System.getProperty("os.name")} · escena sintética de ${FW}x$FH, $FOTOGRAMAS fotogramas a $FPS por segundo (${FOTOGRAMAS / FPS} s)\n")
        salida.append("PSNR: de la luminancia, contra la escena a 640x480 (lo que se vería «en grande»); lo de 320x240 se amplía a 640x480 como lo amplía la pantalla.\n\n")
        val muestras = intArrayOf(40, 100, 151, 220)
        for ((k, v) in variantes.withIndex()) {
            val tCrear = System.nanoTime()
            val cod = H264Nativo.codificadorCrear(v.ancho, v.alto, FPS, v.tasa)
            val msCod = (System.nanoTime() - tCrear) / 1_000_000
            val tDec = System.nanoTime()
            val dec = H264Nativo.decodificadorCrear()
            val msDec = (System.nanoTime() - tDec) / 1_000_000
            var dados = 0
            var dadosHastaLaPrimera = -1
            var msHastaLaPrimera = -1L
            var tPrimerDado = 0L
            val pedidos = ArrayList<Int>()
            if (cod == 0L || dec == 0L) {
                salida.append("${v.nombre}: el sistema no da codificador o descodificador para esto\n")
                if (cod != 0L) H264Nativo.cerrar(cod)
                if (dec != 0L) H264Nativo.cerrar(dec)
                continue
            }
            val ruido = java.util.Random(11)
            val tamanos = ArrayList<Int>()
            val claves = ArrayList<Int>()
            val porSegmento = IntArray(FOTOGRAMAS / (FPS * DirectoCanal.SEGUNDOS_VIDEO))
            var sumaPsnr = 0.0
            var conImagen = 0
            var peor = 99.0
            val t0 = System.nanoTime()
            for (n in 0 until FOTOGRAMAS) {
                val rgb = escena(n, fondo, ruido)
                val nv12 = if (v.promediando) aNv12Promediando(rgb, FW, FH, v.ancho, v.alto) else aNv12PorPuntos(rgb, FW, FH, v.ancho, v.alto)
                val pedir = n == 0 || (v.claveCada > 0 && n >= v.desde && (n - v.desde) % v.claveCada == 0)
                if (pedir) pedidos.add(n)
                val r = H264Nativo.codificar(cod, nv12, pedir) ?: continue
                if (r.size <= 1) continue
                val datos = r.copyOfRange(1, r.size)
                if (r[0].toInt() != 0) claves.add(n)
                tamanos.add(datos.size)
                porSegmento[(n / (FPS * DirectoCanal.SEGUNDOS_VIDEO)).coerceAtMost(porSegmento.size - 1)] += datos.size
                if (dados == 0) tPrimerDado = System.nanoTime()
                dados++
                val img = H264Nativo.decodificar(dec, datos)?.let { deRgba(it) } ?: continue
                if (dadosHastaLaPrimera < 0) {
                    dadosHastaLaPrimera = dados
                    msHastaLaPrimera = (System.nanoTime() - tPrimerDado) / 1_000_000
                }
                val grande = escalar(img, 640, 480)
                val ref = referencia(rgb)
                val p = psnr(grande, ref)
                sumaPsnr += p; conImagen++; if (p < peor) peor = p
                if (n in muestras) {
                    ImageIO.write(escalar(grande, 744, 558), "png", File(dir, "%s-fotograma-%03d-a-744x558.png".format(v.nombre.first(), n)))
                    if (k == 0) ImageIO.write(escalar(ref, 744, 558), "png", File(dir, "referencia-fotograma-%03d-a-744x558.png".format(n)))
                }
            }
            val ms = (System.nanoTime() - t0) / 1_000_000
            H264Nativo.cerrar(cod); H264Nativo.cerrar(dec)
            val total = tamanos.sum()
            val delClave = claves.mapNotNull { n -> tamanos.getOrNull(n) }
            val segundos = FOTOGRAMAS.toDouble() / FPS
            salida.append("${v.nombre}\n")
            salida.append("   fotogramas que salen: ${tamanos.size} de $FOTOGRAMAS · con imagen al descodificar: $conImagen\n")
            salida.append("   tasa real: %.0f kbit/s (pedida %d) · %.1f KiB por segundo · %.0f KiB por segmento de 10 s (%s)\n".format(
                total * 8 / segundos / 1000, v.tasa / 1000, total / segundos / 1024, porSegmento.average() / 1024,
                porSegmento.joinToString(" y ") { "%.0f".format(it / 1024.0) }))
            salida.append("   fotogramas clave: ${claves.size}, en ${claves.take(14)}${if (claves.size > 14) "…" else ""} · tamaño medio de un clave: ${if (delClave.isEmpty()) 0 else delClave.average().toInt()} B · de los demás: ${if (tamanos.size > claves.size) (total - delClave.sum()) / (tamanos.size - claves.size) else 0} B\n")
            salida.append("   clave pedido en ${pedidos} → sale en ${pedidos.map { q -> claves.firstOrNull { it >= q } ?: -1 }}\n")
            salida.append("   crear el codificador: $msCod ms · crear el descodificador: $msDec ms · primera imagen: al dar el fotograma nº $dadosHastaLaPrimera, a los $msHastaLaPrimera ms de dar el primero\n")
            salida.append("   PSNR medio: %.2f dB · el peor fotograma: %.2f dB · codificar y descodificar los %d: %d ms\n\n".format(if (conImagen > 0) sumaPsnr / conImagen else 0.0, peor, FOTOGRAMAS, ms))
        }
        salida.append("Lo que cabe de vídeo en un segmento de directo de 10 s hoy (cuanto de %d B): %d B = %.0f kbit/s.\n".format(
            DirectoCanal.CUANTO_VIDEO, DirectoCanal.cabeDeVideo(DirectoCanal.tramasDe(DirectoCanal.SEGUNDOS_VIDEO)),
            DirectoCanal.cabeDeVideo(DirectoCanal.tramasDe(DirectoCanal.SEGUNDOS_VIDEO)) * 8 / 10.0 / 1000))
        File(dir, "medida.txt").writeText(salida.toString())
        println(salida)
    }
}
