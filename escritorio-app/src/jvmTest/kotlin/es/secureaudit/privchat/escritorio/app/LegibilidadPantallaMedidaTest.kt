package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * **Medida, no prueba** (docs/diseno-vista-llamada.md §3.2, «Legibilidad»): ¿con qué resolución y tasa del codificador se
 * lee un texto de 11–12 pt de un escritorio de 1920×1080, cuánto ocupa el fotograma clave y cada P típico, y cuánto tarda
 * en llegar con el flujo de pantalla de hoy (2 200 B cada 100 ms, ~21,9 KB/s útiles), con el doble y con cuatro veces?
 *
 * **Fuera de línea y sin tocar nada**: el codificador y el descodificador de la app ([H264Nativo], Media Foundation en
 * Windows) con los parámetros que ya recibe (ancho, alto, fotogramas por segundo, tasa); ni el cable ni la nativa cambian.
 * Las pantallas son **dibujadas** (documento, hoja de cálculo, código, web), nada del usuario.
 *
 * **Verificable sin OCR**: la hoja lleva cifras de 15 px (11 pt a 96 ppp) en letra de ancho fijo, en posiciones
 * conocidas; cada cifra descodificada (devuelta a 1920×1080) se compara con las diez plantillas limpias y se da por
 * leída si la más parecida es la buena. Control: la imagen original da el 100 %; la misma, emborronada, mucho menos.
 *
 * ```
 * PRIVCHAT_LEGIBILIDAD=<carpeta> [PRIVCHAT_LEGIBILIDAD_TODO=1] gradlew :escritorio-app:jvmTest --tests "*LegibilidadPantallaMedidaTest*"
 * ```
 * Sin `_TODO`, una ronda: la hoja de cálculo. Con él, los cuatro escritorios.
 */
class LegibilidadPantallaMedidaTest {

    private companion object {
        const val W = 1920
        const val H = 1080
        /** Lo útil del flujo de vídeo de la sala hoy: 2 200 B cada 100 ms, menos lo del encuadre. */
        const val FLUJO_HOY = 21_900.0
        const val CIFRA_PX = 15
        const val CELDA_W = 120
        const val CELDA_H = 22
    }

    // ---------------- Los escritorios, dibujados ----------------

    private fun lienzo(titulo: String, fondo: Color = Color(243, 243, 243), cuerpo: (java.awt.Graphics2D) -> Unit): BufferedImage {
        val img = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = fondo; g.fillRect(0, 0, W, H)
        g.color = Color(225, 228, 232); g.fillRect(0, 0, W, 36)
        g.color = Color(40, 40, 40); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 14); g.drawString(titulo, 16, 23)
        // La barra de tareas de abajo, como en un escritorio.
        g.color = Color(32, 36, 44); g.fillRect(0, H - 40, W, 40)
        cuerpo(g)
        g.dispose()
        return img
    }

    private val primeraFila = 60
    private val filas = (H - 40 - primeraFila) / CELDA_H
    private val columnas = W / CELDA_W
    private val fuenteCifras = Font(Font.MONOSPACED, Font.PLAIN, CIFRA_PX)

    /** Las cifras de la hoja: siete por celda, de una semilla fija. */
    private fun cifras(desplazada: Int = 0): Array<IntArray> {
        val r = java.util.Random(30_11)
        return Array((filas + 10) * columnas) { IntArray(7) { r.nextInt(10) } }.let { todas ->
            Array(filas * columnas) { i -> todas[i + desplazada * columnas] }
        }
    }

    private fun anchoCifra(): Int {
        val g = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
        return g.getFontMetrics(fuenteCifras).charWidth('0').also { g.dispose() }
    }

    /** La hoja de cálculo: rejilla con siete cifras por celda; [desplazada] filas hacia arriba (desplazarse); [cursor] dónde está el ratón. */
    internal fun hoja(desplazada: Int = 0, cursor: Pair<Int, Int>? = null) = lienzo("Presupuesto 2027.ods — Hoja de cálculo", Color.WHITE) { g ->
        val c = cifras(desplazada)
        g.font = fuenteCifras
        for (f in 0 until filas) for (k in 0 until columnas) {
            val x = k * CELDA_W
            val y = primeraFila + f * CELDA_H
            g.color = Color(214, 218, 224); g.drawRect(x, y, CELDA_W, CELDA_H)
            g.color = Color(25, 25, 25)
            g.drawString(c[f * columnas + k].joinToString(""), x + 8, y + 16)
        }
        if (cursor != null) flecha(g, cursor.first, cursor.second)
    }

    private fun flecha(g: java.awt.Graphics2D, x: Int, y: Int) {
        val p = java.awt.Polygon(intArrayOf(x, x, x + 5, x + 9, x + 11, x + 7, x + 13), intArrayOf(y, y + 19, y + 14, y + 22, y + 21, y + 13, y + 13), 7)
        g.color = Color.WHITE; g.fillPolygon(p); g.color = Color.BLACK; g.drawPolygon(p)
    }

    private val parrafo = "Se acuerda mover la entrega del segundo lote al día 12 y revisar el presupuesto de transporte, que sube un 7,5 %."

    internal fun documento() = lienzo("Acta 30-11.odt — Editor de textos") { g ->
        g.color = Color.WHITE; g.fillRect(360, 50, 1200, H - 100)
        g.color = Color(30, 30, 30)
        g.font = Font(Font.SERIF, Font.BOLD, 21); g.drawString("Acta de la reunión del 30 de noviembre", 420, 100)
        g.font = Font(Font.SERIF, Font.PLAIN, 16)
        var y = 140
        var n = 1
        while (y < H - 70) { g.drawString("$n. $parrafo", 420, y); y += 24; n++ }
    }

    private val fuenteCodigo = Font(Font.MONOSPACED, Font.PLAIN, 16)
    private val lineasCodigo = listOf(
            "private fun camarasAhora(sala: Sala): Int =" to Color(204, 120, 50),
            "    (if (sala.camara) 1 else 0) + (if (sala.pantalla) 1 else 0) +" to Color(169, 183, 198),
            "        sala.enlaces.values.filter { !it.cerrado && autorizado(sala, it) }" to Color(169, 183, 198),
            "            .sumOf { (if (it.camara) 1 else 0) + (if (it.pantalla) 1 else 0) }" to Color(169, 183, 198),
            "// Un fotograma a la pantalla de [peerId]: el tope cuenta las dos." to Color(128, 128, 128),
            "val datos = v.canal.cifrar(if (v.pantalla) VIDEO_PANTALLA else VIDEO, v.emisor.siguiente())" to Color(106, 171, 115),
        )

    private fun codigo() = lienzo("GestorSala.kt — Editor de código", Color(30, 31, 34)) { g ->
        g.font = fuenteCodigo
        var y = 70
        var n = 1
        while (y < H - 50) {
            val (t, c) = lineasCodigo[n % lineasCodigo.size]
            g.color = Color(110, 110, 110); g.drawString("%4d".format(n), 10, y)
            g.color = c; g.drawString(t, 70, y)
            y += 21; n++
        }
    }

    private fun web() = lienzo("Previsión del tiempo — Navegador") { g ->
        g.color = Color(26, 115, 232); g.fillRect(0, 36, W, 60)
        g.color = Color.WHITE; g.font = Font(Font.SANS_SERIF, Font.BOLD, 24); g.drawString("El tiempo en tu ciudad", 360, 76)
        g.color = Color.WHITE; g.fillRect(360, 110, 1200, H - 170)
        for (k in 0 until 4) {
            g.color = Color(120 + k * 30, 170, 220 - k * 30); g.fillRect(380 + k * 290, 130, 270, 150)
        }
        g.color = Color(32, 33, 36); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 16)
        var y = 320
        var n = 0
        while (y < H - 80) { g.drawString("Martes ${n + 1}: viento del norte a 25 km/h, máxima de 14 °C y mínima de 6 °C; lluvia por la tarde (60 %).", 380, y); y += 24; n++ }
    }

    // ---------------- Codificar, descodificar, leer ----------------

    private class Resultado(val primerClave: Int, val clave: Int, val pCursor: Int, val pDesplazar: Int, val imagen: BufferedImage?, val salida: String)

    internal fun nv12De(img: BufferedImage, w: Int, h: Int): ByteArray {
        val argb = img.getRGB(0, 0, img.width, img.height, null, 0, img.width)
        val red = CuentasPantalla.reducir(argb, img.width, img.height, w, h)
        return ByteArray(w * h * 3 / 2).also { CuentasPantalla.nv12(red, w, h, it) }
    }

    internal fun aImagen(r: ByteArray): BufferedImage? {
        val w = ((r[0].toInt() and 0xff) shl 24) or ((r[1].toInt() and 0xff) shl 16) or ((r[2].toInt() and 0xff) shl 8) or (r[3].toInt() and 0xff)
        val h = ((r[4].toInt() and 0xff) shl 24) or ((r[5].toInt() and 0xff) shl 16) or ((r[6].toInt() and 0xff) shl 8) or (r[7].toInt() and 0xff)
        if (w <= 0 || h <= 0 || r.size < 8 + w * h * 4) return null
        val img = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        var o = 8
        for (y in 0 until h) for (x in 0 until w) {
            img.setRGB(x, y, ((r[o].toInt() and 0xff) shl 16) or ((r[o + 1].toInt() and 0xff) shl 8) or (r[o + 2].toInt() and 0xff)); o += 4
        }
        return img
    }

    /**
     * Un clave de [base] a [w]×[h] y [tasa] (tras uno de calentamiento: Media Foundation no aplica la tasa al primero de
     * un codificador nuevo, medido en F0), y los P de mover el ratón y de bajar tres filas. Lo que sale del descodificador
     * en primer lugar es el clave.
     */
    private fun codificar(base: BufferedImage, conCursor: BufferedImage, desplazada: BufferedImage, w: Int, h: Int, tasa: Int, fps: Int): Resultado {
        val cod = H264Nativo.codificadorCrear(w, h, fps, tasa)
        check(cod != 0L) { "sin codificador a ${w}x$h" }
        val dec = H264Nativo.decodificadorCrear()
        try {
            val n0 = nv12De(base, w, h)
            H264Nativo.codificar(cod, n0, true)
            // El clave de un codificador recién creado (lo que manda hoy el emisor tras su calentamiento)...
            val primerClave = H264Nativo.codificar(cod, n0, true) ?: error("sin clave")
            // ...y el de uno ya en marcha (diez P iguales antes), que es el de los claves de después.
            repeat(10) { H264Nativo.codificar(cod, n0, false) }
            val clave = H264Nativo.codificar(cod, n0, true) ?: error("sin clave")
            val p1 = H264Nativo.codificar(cod, nv12De(conCursor, w, h), false) ?: ByteArray(1)
            val p2 = H264Nativo.codificar(cod, nv12De(desplazada, w, h), false) ?: ByteArray(1)
            var primera: BufferedImage? = null
            for (d in listOf(clave, p1, p2, p2, p2)) {
                val r = H264Nativo.decodificar(dec, d.copyOfRange(1, d.size)) ?: continue
                if (primera == null) primera = aImagen(r)
            }
            val salida = primera?.let { "${it.width}x${it.height}" } ?: "nada"
            // El descodificador puede dar el alto redondeado a 16 (1088, 912): se recorta a lo codificado.
            val recortada = primera?.let { if (it.width >= w && it.height >= h) it.getSubimage(0, 0, w, h) else it }
            return Resultado(primerClave.size - 1, clave.size - 1, p1.size - 1, p2.size - 1, recortada, salida)
        } finally {
            H264Nativo.cerrar(cod)
            H264Nativo.cerrar(dec)
        }
    }

    /** [img] devuelta a 1920×1080 (bilineal), como la ve quien mira a pantalla completa. */
    internal fun aTamanoOriginal(img: BufferedImage): BufferedImage {
        if (img.width == W && img.height == H) return img
        val out = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(img, 0, 0, W, H, null)
        g.dispose()
        return out
    }

    private fun gris(c: Int) = 0.299 * (c shr 16 and 255) + 0.587 * (c shr 8 and 255) + 0.114 * (c and 255)

    /** Las diez plantillas limpias de una cifra, en su hueco de [anchoCifra]×[CELDA_H]. */
    private val plantillas: List<DoubleArray> by lazy {
        val a = anchoCifra()
        (0..9).map { d ->
            val img = BufferedImage(a, CELDA_H, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color.WHITE; g.fillRect(0, 0, a, CELDA_H)
            g.color = Color(25, 25, 25); g.font = fuenteCifras; g.drawString(d.toString(), 0, 16)
            g.dispose()
            normalizar(DoubleArray(a * CELDA_H) { i -> gris(img.getRGB(i % a, i / a)) })
        }
    }

    private fun normalizar(v: DoubleArray): DoubleArray {
        val m = v.average()
        val s = sqrt(v.sumOf { (it - m) * (it - m) }).coerceAtLeast(1e-6)
        return DoubleArray(v.size) { (v[it] - m) / s }
    }

    /** Por ciento de cifras de la hoja que se leen bien en [img] (a 1920×1080). */
    internal fun cifrasLeidas(img: BufferedImage, desplazada: Int = 0): Double {
        val a = anchoCifra()
        val c = cifras(desplazada)
        var bien = 0
        var total = 0
        for (f in 0 until filas) for (k in 0 until columnas) {
            val celda = c[f * columnas + k]
            for (i in 0 until 7) {
                val x0 = k * CELDA_W + 8 + i * a
                val y0 = primeraFila + f * CELDA_H
                if (x0 + a > W - 1 || y0 + CELDA_H > H) continue
                val v = normalizar(DoubleArray(a * CELDA_H) { j -> gris(img.getRGB(x0 + j % a, y0 + j / a)) })
                val mejor = plantillas.indices.maxBy { d -> plantillas[d].indices.sumOf { j -> plantillas[d][j] * v[j] } }
                if (mejor == celda[i]) bien++
                total++
            }
        }
        return bien * 100.0 / total
    }

    private fun anchoCodigo(): Int {
        val g0 = BufferedImage(1, 1, BufferedImage.TYPE_INT_RGB).createGraphics()
        return g0.getFontMetrics(fuenteCodigo).charWidth('m').also { g0.dispose() }
    }

    /** Las plantillas de cada letra del código (claras sobre el fondo oscuro del editor), en su hueco de ancho fijo × 21. */
    private val plantillasCodigo: Map<Char, DoubleArray> by lazy {
        val a = anchoCodigo()
        lineasCodigo.flatMap { it.first.toList() }.filter { it != ' ' }.distinct().associateWith { ch ->
            val img = BufferedImage(a, 21, BufferedImage.TYPE_INT_RGB)
            val g = img.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
            g.color = Color(30, 31, 34); g.fillRect(0, 0, a, 21)
            g.color = Color(200, 200, 200); g.font = fuenteCodigo; g.drawString(ch.toString(), 0, 16)
            g.dispose()
            normalizar(DoubleArray(a * 21) { i -> gris(img.getRGB(i % a, i / a)) })
        }
    }

    /** Por ciento de letras del código (16 px, 12 pt) que se leen bien en [img]: la plantilla más parecida es la buena. */
    private fun codigoLeido(img: BufferedImage): Double {
        val a = anchoCodigo()
        val candidatas = plantillasCodigo.entries.toList()
        var bien = 0
        var total = 0
        var y = 70
        var n = 1
        while (y < H - 50) {
            val texto = lineasCodigo[n % lineasCodigo.size].first
            for ((i, ch) in texto.withIndex()) {
                if (ch == ' ') continue
                val x0 = 70 + i * a
                if (x0 + a > W) break
                val v = normalizar(DoubleArray(a * 21) { j -> gris(img.getRGB(x0 + j % a, y - 16 + j / a)) })
                val mejor = candidatas.maxBy { (_, pl) -> pl.indices.sumOf { j -> pl[j] * v[j] } }.key
                if (mejor == ch) bien++
                total++
            }
            y += 21; n++
        }
        return bien * 100.0 / total
    }

    private fun psnr(a: BufferedImage, b: BufferedImage): Double {
        var se = 0.0
        var n = 0
        for (y in 40 until H - 40 step 2) for (x in 0 until W step 2) {
            val d = gris(a.getRGB(x, y)) - gris(b.getRGB(x, y)); se += d * d; n++
        }
        val mse = se / n
        return if (mse <= 0.0) 99.0 else 10 * log10(255.0 * 255.0 / mse)
    }

    private fun recorte(img: BufferedImage, nombre: String, carpeta: File) {
        ImageIO.write(img.getSubimage(0, 36, 720, 300), "png", File(carpeta, "$nombre.png"))
    }

    private fun segundos(bytes: Int, veces: Int) = bytes / (FLUJO_HOY * veces)

    @Test
    fun conQueResolucionYTasaSeLeeUnaPantallaDeTextoYCuantoTardaEnLlegar() {
        val ruta = System.getenv("PRIVCHAT_LEGIBILIDAD")
        assumeTrue("solo a petición: PRIVCHAT_LEGIBILIDAD=<carpeta>", ruta != null)
        assumeTrue("sin H.264", CamaraNativa.cargar() && H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val carpeta = File(ruta!!).apply { mkdirs() }
        val todo = System.getenv("PRIVCHAT_LEGIBILIDAD_TODO") == "1"
        val lineas = ArrayList<String>()
        val t0 = System.currentTimeMillis()
        val sistema = if (System.getProperty("os.name").orEmpty().lowercase().contains("mac")) "VideoToolbox (macOS)" else "Media Foundation (Windows)"
        lineas += "inicio: ${java.time.LocalTime.now().withNano(0)} · $sistema · flujo de hoy ${FLUJO_HOY.toInt()} B/s útiles"

        // El control de la lectura: el original se lee entero; emborronado, no.
        val hojaLimpia = hoja()
        val leidasOriginal = cifrasLeidas(hojaLimpia)
        val borrosa = aTamanoOriginal(BufferedImage(W / 3, H / 3, BufferedImage.TYPE_INT_RGB).also {
            val g = it.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
            g.drawImage(hojaLimpia, 0, 0, W / 3, H / 3, null); g.dispose()
        })
        val leidasBorrosa = cifrasLeidas(borrosa)
        lineas += "control de la lectura: original %.1f %% de cifras leídas · reducida a un tercio y vuelta %.1f %%".format(leidasOriginal, leidasBorrosa)
        assertTrue("el lector lee el original: $leidasOriginal", leidasOriginal > 99.5)
        assertTrue("y no lee lo emborronado: $leidasBorrosa", leidasBorrosa < 80.0)

        val codigoOriginal = codigoLeido(codigo())
        lineas += "control del lector de código: original %.1f %% de letras leídas".format(codigoOriginal)
        assertTrue("el lector de código lee el original: $codigoOriginal", codigoOriginal > 99.0)
        val lectorHoja: (BufferedImage) -> Double = ::cifrasLeidas
        val lectorCodigo: (BufferedImage) -> Double = ::codigoLeido
        val escritorios = listOf<Triple<String, () -> BufferedImage, ((BufferedImage) -> Double)?>>(
            Triple("hoja", { hojaLimpia }, lectorHoja),
        ) + if (todo) listOf(
            Triple("codigo", ::codigo, lectorCodigo), Triple("documento", ::documento, null), Triple("web", ::web, null),
        ) else emptyList()
        val resoluciones = if (todo) listOf(1280 to 720, 1920 to 1080) else listOf(1280 to 720, 1600 to 900, 1920 to 1080)
        val tasasPedidas = System.getenv("PRIVCHAT_LEGIBILIDAD_TASAS")?.split(',')?.map { it.trim().toInt() * 1000 }
        val tasas = if (tasasPedidas != null) tasasPedidas else if (todo) listOf(450_000, 1_000_000, 1_200_000, 1_400_000, 1_600_000, 1_800_000, 2_000_000, 2_500_000)
        else listOf(140_000, 450_000, 1_000_000, 2_000_000, 4_000_000, 8_000_000)
        lineas += "escritorio | codificado | tasa declarada (15 fps) | primer clave B | clave en marcha B | P ratón B | P desplazar B | cifras leídas | PSNR dB | clave en marcha: s con el flujo ×1 / ×2 / ×4 | lo que da el descodificador"
        for ((nombre, dibujar, lector) in escritorios) {
            val base = dibujar()
            val conCursor = if (nombre == "hoja") hoja(cursor = 900 to 500) else base.also { b -> val g = b.createGraphics(); flecha(g, 900, 500); g.dispose() }
            val baja = if (nombre == "hoja") hoja(desplazada = 3) else BufferedImage(W, H, BufferedImage.TYPE_INT_RGB).also { b ->
                val g = b.createGraphics(); g.drawImage(base, 0, -63, null); g.dispose()
            }
            for ((w, h) in resoluciones) {
                // La referencia sin códec: reducir y volver (lo que se pierde solo por el tamaño).
                val sinCodec = aTamanoOriginal(BufferedImage(w, h, BufferedImage.TYPE_INT_RGB).also {
                    val red = CuentasPantalla.reducir(base.getRGB(0, 0, W, H, null, 0, W), W, H, w, h)
                    it.setRGB(0, 0, w, h, red, 0, w)
                })
                lineas += "$nombre | ${w}x$h | sin códec (solo reducir y volver) | — | — | — | — | " +
                    (if (lector != null) "%.1f %%".format(lector(sinCodec)) else "—") + " | %.1f | — | —".format(psnr(base, sinCodec))
                println(lineas.last())
            }
            for ((w, h) in resoluciones) for (tasa in tasas) {
                val r = codificar(base, conCursor, baja, w, h, tasa, 15)
                val vuelta = r.imagen?.let(::aTamanoOriginal)
                val leidas = if (lector != null && vuelta != null) "%.1f %%".format(lector(vuelta)) else "—"
                val p = vuelta?.let { "%.1f".format(psnr(base, it)) } ?: "sin imagen"
                lineas += "$nombre | ${w}x$h | ${tasa / 1000} kbit/s | ${r.primerClave} | ${r.clave} | ${r.pCursor} | ${r.pDesplazar} | $leidas | $p | " +
                    "%.1f / %.1f / %.1f".format(segundos(r.clave, 1), segundos(r.clave, 2), segundos(r.clave, 4)) + " | ${r.salida}"
                if (vuelta != null) recorte(vuelta, "$nombre-${w}x$h-${tasa / 1000}k", carpeta)
                println(lineas.last())
            }
            recorte(base, "$nombre-original", carpeta)
        }
        if (todo) {
            // El fallo del bloque 6: el primer clave de un codificador nuevo no respeta la tasa. ¿Cuántos fotogramas hacen
            // falta antes para que el clave salga como el de uno en marcha? (Para el arreglo de F-B.)
            lineas += "calentamiento | escritorio | codificado | tasa | fotogramas antes del clave → tamaño del clave B"
            val tasasCalentar = System.getenv("PRIVCHAT_LEGIBILIDAD_CALENTAR")?.split(',')?.map { it.trim().toInt() * 1000 } ?: listOf(1_400_000, 1_600_000)
            for ((nombre, dibujar, _) in escritorios) for ((w, h) in listOf(1280 to 720, 1920 to 1080)) for (tasa in tasasCalentar) {
                val n0 = nv12De(dibujar(), w, h)
                val tams = listOf(1, 2, 3, 5, 10).map { k ->
                    val cod = H264Nativo.codificadorCrear(w, h, 15, tasa)
                    try {
                        H264Nativo.codificar(cod, n0, true)
                        repeat(k - 1) { H264Nativo.codificar(cod, n0, false) }
                        "$k → ${(H264Nativo.codificar(cod, n0, true)?.size ?: 1) - 1}"
                    } finally {
                        H264Nativo.cerrar(cod)
                    }
                }
                lineas += "calentamiento | $nombre | ${w}x$h | ${tasa / 1000} kbit/s | ${tams.joinToString(" · ")}"
                println(lineas.last())
            }
        }
        // F-B: el codificador de pantalla con el búfer acotado (codificadorCrearPantalla). Clave del recién creado, en
        // marcha, tras la pantalla quieta (diez P iguales), P de desplazarse, lectura, y si la tasa cambia en marcha.
        System.getenv("PRIVCHAT_LEGIBILIDAD_QP")?.split(',')?.map { it.trim().split('-').let { (a, b) -> a.toInt() to b.toInt() } }?.let { buferes ->
            val tasasB = System.getenv("PRIVCHAT_LEGIBILIDAD_TASAS")?.split(',')?.map { it.trim().toInt() * 1000 } ?: listOf(1_100_000)
            lineas += "qp | escritorio | codificado | tasa | QP mín-máx | primer clave B | clave en marcha B | clave tras 10 quietos B | P desplazar B | leídas | tasa en marcha"
            for ((nombre, dibujar, lector) in escritorios) for (tasa in tasasB) for (bufer in buferes) {
                val (w, h) = 1280 to 720
                val base = dibujar()
                val baja = if (nombre == "hoja") hoja(desplazada = 3) else BufferedImage(W, H, BufferedImage.TYPE_INT_RGB).also { b ->
                    val g = b.createGraphics(); g.drawImage(base, 0, -63, null); g.dispose()
                }
                val n0 = nv12De(base, w, h)
                val cod = H264Nativo.crearPantalla(w, h, 15, tasa, bufer.first, bufer.second)
                val dec = H264Nativo.decodificadorCrear()
                try {
                    val primero = H264Nativo.codificar(cod, n0, true) ?: ByteArray(1)
                    repeat(2) { H264Nativo.codificar(cod, n0, false) }
                    val enMarcha = H264Nativo.codificar(cod, n0, true) ?: ByteArray(1)
                    repeat(10) { H264Nativo.codificar(cod, n0, false) }
                    val trasQuietos = H264Nativo.codificar(cod, n0, true) ?: ByteArray(1)
                    val pBaja = H264Nativo.codificar(cod, nv12De(baja, w, h), false) ?: ByteArray(1)
                    val cambia = H264Nativo.cambiarTasa(cod, tasa / 2)
                    var img: BufferedImage? = null
                    for (d in listOf(enMarcha, pBaja, pBaja, pBaja)) {
                        val r = H264Nativo.decodificar(dec, d.copyOfRange(1, d.size)) ?: continue
                        if (img == null) img = aImagen(r)?.let { if (it.width >= w && it.height >= h) it.getSubimage(0, 0, w, h) else it }
                    }
                    val leidas = if (lector != null && img != null) "%.1f %%".format(lector(aTamanoOriginal(img))) else "—"
                    lineas += "qp | $nombre | ${w}x$h | ${tasa / 1000} kbit/s | ${bufer.first}-${bufer.second} | ${primero.size - 1} | ${enMarcha.size - 1} | ${trasQuietos.size - 1} | ${pBaja.size - 1} | $leidas | $cambia"
                    img?.let { recorte(aTamanoOriginal(it), "qp-$nombre-${tasa / 1000}k-${bufer.first}-${bufer.second}", carpeta) }
                    println(lineas.last())
                } finally {
                    H264Nativo.cerrar(cod)
                    H264Nativo.cerrar(dec)
                }
            }
        }
        lineas += "fin: ${java.time.LocalTime.now().withNano(0)} · ${(System.currentTimeMillis() - t0) / 1000} s"
        File(carpeta, if (todo) "legibilidad-todo.txt" else "legibilidad-ronda1.txt").writeText(lineas.joinToString("\n") + "\n")
        println(lineas.joinToString("\n"))
    }
}
