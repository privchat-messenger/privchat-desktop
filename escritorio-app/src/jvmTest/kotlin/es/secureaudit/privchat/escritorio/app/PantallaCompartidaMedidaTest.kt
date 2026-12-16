package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.CamaraNativa
import es.secureaudit.privchat.escritorio.H264Nativo
import es.secureaudit.privchat.llamada.EncuadreVideo
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.awt.Color
import java.awt.Font
import java.awt.RenderingHints
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.math.log10

/**
 * **Medida, no prueba** (bloque 6, F0 de compartir pantalla; `docs/diseno-compartir-pantalla.md` §2.4 y §5): ¿se lee una
 * pantalla compartida por el cable de vídeo de hoy, y cuánto tarda en llegar una pantalla nueva? **No toca producción**:
 * el codificador y el descodificador son los de la app ([H264Nativo]) con sus parámetros de creación de siempre (ancho,
 * alto, fotogramas por segundo, tasa), y el cable es el de verdad ([EncuadreVideo.Emisor] y [EncuadreVideo.Receptor]:
 * 2 200 B cada 100 ms, ~22 KB/s, cola de 2 s), con el reloj simulado de 100 en 100 ms. Sin pérdidas (lo de Tor, aparte).
 *
 * Las pantallas son **dibujadas** (un documento de texto, una hoja de cálculo, el documento desplazándose), no la de esta
 * máquina: lo que hay en la pantalla de verdad no se captura nunca.
 *
 * Variantes: la fuente (una **ventana** de 1280×720 o la **pantalla entera** de 1920×1080), lo que se codifica (1280×720 o
 * 960×540), y la configuración del codificador: **como hoy** (los fotogramas por segundo de verdad: un clave cada 2 s,
 * que es lo que fija la nativa) o **«claves escasos»** (se le declaran 15 fotogramas por segundo y una tasa 15/fps veces
 * mayor, y se le dan solo los de verdad: la misma tasa real por fotograma, y un clave cada 30 fotogramas). Las dos con
 * parámetros que la nativa ya recibe: ni un cambio en `camara-jni`.
 *
 * ```
 * PRIVCHAT_PANTALLA_F0=<carpeta> gradlew :escritorio-app:jvmTest --tests "*PantallaCompartidaMedidaTest*"
 * ```
 */
class PantallaCompartidaMedidaTest {

    private companion object {
        /** El guion de la pantalla: 0–10 s el documento quieto; a los 10 s, la hoja de cálculo (pantalla nueva); 20–23 s el documento desplazándose; hasta 30 s, quieto. */
        const val SEGUNDOS = 30.0
        const val TASA_REAL = 140_000
    }

    private class Variante(val nombre: String, val fuenteW: Int, val fuenteH: Int, val w: Int, val h: Int, val fps: Int, val clavesEscasos: Boolean, val alVaciarse: Boolean = false, val tasaDeclarada: Int = 0, val claveAlCambiar: Boolean = false)

    // ---------------- Las pantallas, dibujadas ----------------

    private val parrafos = listOf(
        "Acta de la reunión del 30 de noviembre. Asistentes: Ana, Bruno, Carla y Dani. Orden del día: presupuesto,",
        "calendario de entregas y revisión de la propuesta. Se acuerda mover la entrega del segundo lote al día 12 y",
        "revisar el presupuesto de transporte, que sube un 7,5 % respecto a lo previsto. Bruno presentará las cifras",
        "corregidas el martes. Carla pregunta por la factura 2026/0417, que sigue sin pagar; se encarga Dani.",
        "Se revisa la propuesta punto por punto: el apartado 3.2 se reescribe para dejar claro el alcance; el 4.1",
        "queda como está. Próxima reunión: jueves a las 10:30. Lo pendiente queda en la tabla del final del documento.",
    )

    private fun lienzo(fw: Int, fh: Int, titulo: String, cuerpo: (java.awt.Graphics2D, Int, Int) -> Unit): BufferedImage {
        val img = BufferedImage(fw, fh, BufferedImage.TYPE_INT_RGB)
        val g = img.createGraphics()
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.color = Color(243, 243, 243); g.fillRect(0, 0, fw, fh)
        g.color = Color(225, 228, 232); g.fillRect(0, 0, fw, 36)
        g.color = Color(40, 40, 40); g.font = Font(Font.SANS_SERIF, Font.PLAIN, 14); g.drawString(titulo, 16, 23)
        cuerpo(g, fw, fh)
        g.dispose()
        return img
    }

    /** El documento, desplazado [baja] puntos hacia abajo. Letra de 15 puntos, como un editor a su tamaño de siempre. */
    private fun documento(fw: Int, fh: Int, baja: Int) = lienzo(fw, fh, "Acta 30-11.odt — Editor") { g, w, hh ->
        g.color = Color.WHITE; g.fillRect(60, 50, w - 120, hh - 60)
        g.color = Color(30, 30, 30)
        g.font = Font(Font.SERIF, Font.BOLD, 22); g.drawString("Acta de la reunión", 100, 100 - baja)
        g.font = Font(Font.SERIF, Font.PLAIN, 15)
        var y = 140 - baja
        repeat(6) { bloque -> for (p in parrafos) { if (y in 60..hh) g.drawString("${bloque + 1}. $p", 100, y); y += 24 }; y += 14 }
    }

    /** Una hoja de cálculo: rejilla con cifras, letra de 13 puntos. */
    private fun hoja(fw: Int, fh: Int) = lienzo(fw, fh, "Presupuesto 2027.ods — Hoja de cálculo") { g, w, hh ->
        g.color = Color.WHITE; g.fillRect(0, 40, w, hh - 40)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, 13)
        val r = java.util.Random(7)
        val colW = 120; val filaH = 22
        for (fila in 0 until (hh - 60) / filaH) for (col in 0 until w / colW) {
            val x = col * colW; val y = 60 + fila * filaH
            g.color = Color(210, 214, 220); g.drawRect(x, y, colW, filaH)
            g.color = Color(30, 30, 30)
            val texto = when {
                fila == 0 -> "Columna ${'A' + col}"
                col == 0 -> "Partida ${fila}"
                else -> "%,.2f €".format(r.nextInt(900_000) / 100.0)
            }
            g.drawString(texto, x + 6, y + 16)
        }
    }

    /** La pantalla que se ve en el instante [t] (segundos). */
    private fun pantalla(v: Variante, t: Double): BufferedImage = when {
        t < 10.0 -> documento(v.fuenteW, v.fuenteH, 0)
        t < 20.0 -> hoja(v.fuenteW, v.fuenteH)
        t < 23.0 -> documento(v.fuenteW, v.fuenteH, ((t - 20.0) / 3.0 * 300).toInt())
        else -> documento(v.fuenteW, v.fuenteH, 300)
    }

    // ---------------- Reducir, pasar a NV12 y medir ----------------

    /** [img] reducida a [w]×[h] promediando (como haría una captura bien hecha), en RGB. */
    private fun reducida(img: BufferedImage, w: Int, h: Int): BufferedImage {
        if (img.width == w && img.height == h) return img
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_RGB)
        for (y in 0 until h) for (x in 0 until w) {
            val x0 = x * img.width / w; val x1 = maxOf(x0 + 1, (x + 1) * img.width / w)
            val y0 = y * img.height / h; val y1 = maxOf(y0 + 1, (y + 1) * img.height / h)
            var r = 0; var g = 0; var b = 0; var n = 0
            for (yy in y0 until y1) for (xx in x0 until x1) { val c = img.getRGB(xx, yy); r += c shr 16 and 0xff; g += c shr 8 and 0xff; b += c and 0xff; n++ }
            out.setRGB(x, y, ((r / n) shl 16) or ((g / n) shl 8) or (b / n))
        }
        return out
    }

    private fun nv12(img: BufferedImage): ByteArray {
        val w = img.width; val h = img.height
        val out = ByteArray(w * h * 3 / 2)
        for (y in 0 until h) for (x in 0 until w) {
            val c = img.getRGB(x, y); val r = c shr 16 and 0xff; val g = c shr 8 and 0xff; val b = c and 0xff
            out[y * w + x] = (16 + (65.738 * r + 129.057 * g + 25.064 * b) / 256).toInt().coerceIn(0, 255).toByte()
            if (y % 2 == 0 && x % 2 == 0) {
                val o = w * h + (y / 2) * w + x
                out[o] = (128 + (-37.945 * r - 74.494 * g + 112.439 * b) / 256).toInt().coerceIn(0, 255).toByte()
                out[o + 1] = (128 + (112.439 * r - 94.154 * g - 18.285 * b) / 256).toInt().coerceIn(0, 255).toByte()
            }
        }
        return out
    }

    private fun deRgba(r: ByteArray): BufferedImage? {
        if (r.size < 8) return null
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

    /** Si de un fotograma al siguiente ha cambiado más del 10 % de los puntos (uno de cada 4×4, luminancia ±24). */
    private fun cambioGrande(a: BufferedImage, b: BufferedImage): Boolean {
        var total = 0; var distintos = 0
        var y = 0
        while (y < minOf(a.height, b.height)) {
            var x = 0
            while (x < minOf(a.width, b.width)) {
                val ca = a.getRGB(x, y); val cb = b.getRGB(x, y)
                val la = (ca shr 16 and 0xff) * 3 + (ca shr 8 and 0xff) * 6 + (ca and 0xff)
                val lb = (cb shr 16 and 0xff) * 3 + (cb shr 8 and 0xff) * 6 + (cb and 0xff)
                total++; if (kotlin.math.abs(la - lb) > 240) distintos++
                x += 4
            }
            y += 4
        }
        return distintos * 10 > total
    }

    private fun psnr(a: BufferedImage, b: BufferedImage): Double {
        val w = minOf(a.width, b.width); val h = minOf(a.height, b.height)
        var se = 0.0
        for (y in 0 until h) for (x in 0 until w) {
            val ca = a.getRGB(x, y); val cb = b.getRGB(x, y)
            val la = 0.299 * (ca shr 16 and 0xff) + 0.587 * (ca shr 8 and 0xff) + 0.114 * (ca and 0xff)
            val lb = 0.299 * (cb shr 16 and 0xff) + 0.587 * (cb shr 8 and 0xff) + 0.114 * (cb and 0xff)
            se += (la - lb) * (la - lb)
        }
        val mse = se / (w * h)
        return if (mse <= 0) 99.0 else 10 * log10(255.0 * 255.0 / mse)
    }

    @Test
    fun unaPantallaPorElCableDeVideoDeHoy() {
        val carpeta = System.getenv("PRIVCHAT_PANTALLA_F0")
        assumeTrue("medida a petición: PRIVCHAT_PANTALLA_F0=<carpeta>", !carpeta.isNullOrBlank())
        assumeTrue("esta máquina no tiene el H.264 del sistema", CamaraNativa.cargar() && H264Nativo.puedeCodificar && H264Nativo.puedeVer)
        val dir = File(carpeta!!).apply { mkdirs() }
        val variantes = listOf(
            Variante("V1 · ventana 1280x720 → 1280x720, 2 fps, como hoy (clave cada 2 s)", 1280, 720, 1280, 720, 2, false),
            Variante("V2 · ventana 1280x720 → 1280x720, 2 fps, claves escasos (cada 15 s)", 1280, 720, 1280, 720, 2, true),
            Variante("V3 · ventana 1280x720 → 960x540, 2 fps, claves escasos", 1280, 720, 960, 540, 2, true),
            Variante("V4 · ventana 1280x720 → 1280x720, 3 fps, claves escasos (cada 10 s)", 1280, 720, 1280, 720, 3, true),
            Variante("V5 · pantalla 1920x1080 → 1280x720, 2 fps, claves escasos", 1920, 1080, 1280, 720, 2, true),
            Variante("V6 · pantalla 1920x1080 → 960x540, 2 fps, claves escasos", 1920, 1080, 960, 540, 2, true),
            Variante("V7 · ventana 1280x720 → 960x540, 2 fps, como hoy", 1280, 720, 960, 540, 2, false),
            // Al vaciarse el cable: un fotograma nuevo solo cuando el anterior ha salido entero (y como mucho 2 por segundo).
            Variante("V8 · ventana 1280x720 → 1280x720, al vaciarse el cable, claves escasos", 1280, 720, 1280, 720, 2, true, true),
            Variante("V9 · ventana 1280x720 → 960x540, al vaciarse el cable, claves escasos", 1280, 720, 960, 540, 2, true, true),
            Variante("V10 · pantalla 1920x1080 → 1280x720, al vaciarse el cable, claves escasos", 1920, 1080, 1280, 720, 2, true, true),
            Variante("V11 · pantalla 1920x1080 → 960x540, al vaciarse el cable, claves escasos", 1920, 1080, 960, 540, 2, true, true),
            // Lo mismo, diciéndole al codificador 15 fps a 140 kbit/s (lo de hoy): menos bytes por fotograma.
            Variante("V12 · ventana 1280x720 → 1280x720, al vaciarse, 15 fps a 140 kbit/s declarados", 1280, 720, 1280, 720, 2, true, true, 140_000),
            Variante("V13 · ventana 1280x720 → 960x540, al vaciarse, 15 fps a 140 kbit/s declarados", 1280, 720, 960, 540, 2, true, true, 140_000),
            Variante("V14 · pantalla 1920x1080 → 960x540, al vaciarse, 15 fps a 140 kbit/s declarados", 1920, 1080, 960, 540, 2, true, true, 140_000),
            Variante("V15 · ventana 1280x720 → 1280x720, al vaciarse, 15 fps a 350 kbit/s declarados", 1280, 720, 1280, 720, 2, true, true, 350_000),
            // Y un clave en cuanto la pantalla cambia mucho (más del 10 % de los puntos).
            Variante("V16 · ventana 1280x720 → 1280x720, al vaciarse, clave al cambiar", 1280, 720, 1280, 720, 2, true, true, 140_000, true),
            Variante("V17 · ventana 1280x720 → 960x540, al vaciarse, clave al cambiar", 1280, 720, 960, 540, 2, true, true, 140_000, true),
            Variante("V18 · pantalla 1920x1080 → 1280x720, al vaciarse, clave al cambiar", 1920, 1080, 1280, 720, 2, true, true, 140_000, true),
            Variante("V19 · pantalla 1920x1080 → 960x540, al vaciarse, clave al cambiar", 1920, 1080, 960, 540, 2, true, true, 140_000, true),
            Variante("V20 · ventana 1280x720 → 1280x720, al vaciarse, clave al cambiar, 700 kbit/s declarados", 1280, 720, 1280, 720, 2, true, true, 700_000, true),
            Variante("V21 · pantalla 1920x1080 → 1280x720, al vaciarse, clave al cambiar, 700 kbit/s declarados", 1920, 1080, 1280, 720, 2, true, true, 700_000, true),
            Variante("V22 · ventana 1280x720 → 1280x720, al vaciarse, clave al cambiar, 450 kbit/s declarados", 1280, 720, 1280, 720, 2, true, true, 450_000, true),
            Variante("V23 · ventana 1280x720 → 1280x720, al vaciarse, clave al cambiar, 550 kbit/s declarados", 1280, 720, 1280, 720, 2, true, true, 550_000, true),
            Variante("V24 · pantalla 1920x1080 → 1280x720, al vaciarse, clave al cambiar, 450 kbit/s declarados", 1920, 1080, 1280, 720, 2, true, true, 450_000, true),
        ).let { todas ->
            val sel = System.getenv("PRIVCHAT_PANTALLA_VARIANTES")?.takeIf { it.isNotBlank() }?.split(",")?.map { it.trim() }
            if (sel == null) todas else todas.filter { v -> sel.any { v.nombre.startsWith("$it ") } }
        }
        val salida = StringBuilder()
        salida.append("java ${System.getProperty("java.version")} · ${System.getProperty("os.name")} · ${SEGUNDOS.toInt()} s de pantalla; el cable: ${EncuadreVideo.TAM} B cada ${EncuadreVideo.PERIODO_MS} ms (${EncuadreVideo.UTILES * 10 / 1000.0} KB/s útiles), cola de ${EncuadreVideo.MAX_COLA} B, fotograma de ${EncuadreVideo.MAX_FOTOGRAMA} B como mucho.\n")
        salida.append("Guion: 0–10 s el documento quieto; a los 10 s, la hoja de cálculo (pantalla nueva); 20–23 s el documento desplazándose; hasta 30 s, quieto.\n")
        salida.append("PSNR de la luminancia de lo que se ve en quien recibe contra la pantalla que se estaba enseñando en ese momento, al tamaño codificado.\n\n")
        for (v in variantes) {
            val fpsDeclarados = if (v.clavesEscasos) 15 else v.fps
            val tasa = if (v.tasaDeclarada > 0) v.tasaDeclarada else if (v.clavesEscasos) TASA_REAL * 15 / v.fps else TASA_REAL
            val cod = H264Nativo.codificadorCrear(v.w, v.h, fpsDeclarados, tasa)
            val dec = H264Nativo.decodificadorCrear()
            if (cod == 0L || dec == 0L) {
                salida.append("${v.nombre}: el sistema no da codificador o descodificador a ${v.w}x${v.h}\n\n")
                if (cod != 0L) H264Nativo.cerrar(cod)
                if (dec != 0L) H264Nativo.cerrar(dec)
                continue
            }
            val emisor = EncuadreVideo.Emisor()
            val receptor = EncuadreVideo.Receptor()
            val tamanos = ArrayList<Int>(); val claves = ArrayList<Int>()
            var forzarClave = true
            var tirados = 0; var clavesPorDesborde = 0; var demasiadoGrandes = 0; var clavesPorCambio = 0
            var ultima: BufferedImage? = null
            var pantallaActual: BufferedImage? = null
            val vistos = ArrayList<Triple<Double, Double, String>>() // (t, psnr, qué pantalla)
            var siguienteFotograma = 0.0
            var nFot = 0
            val pasos = (SEGUNDOS * 1000 / EncuadreVideo.PERIODO_MS).toInt()
            val guardar = setOf(9.0, 10.5, 11.0, 12.0, 13.0, 15.0, 19.0, 21.5, 26.0, 29.5)
            val retrasos = ArrayList<Double>() // segundos entre que un fotograma sale del codificador y se ve
            val salidaDe = HashMap<Long, Double>()
            var idFot = 0L
            var pendiente = 0 // bytes de fotogramas metidos en el emisor que aún no han salido por el cable
            for (paso in 0 until pasos) {
                val t = paso * EncuadreVideo.PERIODO_MS / 1000.0
                if (t + 1e-9 >= siguienteFotograma && (!v.alVaciarse || pendiente == 0)) {
                    siguienteFotograma = if (v.alVaciarse) t + 1.0 / v.fps else siguienteFotograma + 1.0 / v.fps
                    val p = reducida(pantalla(v, t), v.w, v.h)
                    val anterior = pantallaActual
                    pantallaActual = p
                    if (v.claveAlCambiar && anterior != null && cambioGrande(anterior, p)) { forzarClave = true; clavesPorCambio++ }
                    val pedir = forzarClave
                    forzarClave = false
                    val r = H264Nativo.codificar(cod, nv12(p), pedir)
                    nFot++
                    if (r != null && r.size > 1) {
                        val datos = r.copyOfRange(1, r.size)
                        val clave = r[0].toInt() != 0
                        tamanos.add(datos.size); if (clave) claves.add(nFot - 1)
                        if (datos.size > EncuadreVideo.MAX_FOTOGRAMA) demasiadoGrandes++
                        val antes = tirados
                        emisor.meter(datos, clave, 0)
                        if (datos.size <= EncuadreVideo.MAX_FOTOGRAMA) pendiente += EncuadreVideo.CABECERA_FOTOGRAMA + datos.size
                        salidaDe[idFot++] = t
                        if (emisor.pidaClaveLeida()) { forzarClave = true; clavesPorDesborde++; tirados++ }
                        if (tirados < antes) tirados = antes
                    }
                }
                // Un mensaje del cable por tic, y lo que complete se descodifica.
                val mensaje = emisor.siguiente()
                pendiente = maxOf(0, pendiente - (((mensaje[6].toInt() and 0xff) shl 8) or (mensaje[7].toInt() and 0xff)))
                for (f in receptor.meter(mensaje)) {
                    salidaDe[f.id]?.let { retrasos.add(t - it) }
                    H264Nativo.decodificar(dec, f.datos)?.let { deRgba(it) }?.let { ultima = it }
                }
                if (receptor.pideClaveLeida()) forzarClave = true
                val u = ultima
                // La que se enseña AHORA (no la última codificada): es la que el otro debería estar viendo.
                val pa = if (u != null && paso % 5 == 0) reducida(pantalla(v, t), v.w, v.h) else pantallaActual
                if (u != null && pa != null && paso % 5 == 0) {
                    val ps = psnr(u, pa)
                    vistos.add(Triple(t, ps, when { t < 10 -> "doc"; t < 20 -> "hoja"; t < 23 -> "desplazando"; else -> "doc" }))
                }
                val tt = Math.round(t * 10) / 10.0
                if (tt in guardar && u != null) ImageIO.write(u, "png", File(dir, "%s-t%04.1f.png".format(v.nombre.substringBefore(" "), tt).replace(',', '.')))
            }
            H264Nativo.cerrar(cod); H264Nativo.cerrar(dec)
            // Cuánto tarda en verse la hoja: el primer instante desde los 10 s en que lo que se ve está a 1 dB de lo mejor que se llega a ver de ella.
            val hoja = vistos.filter { it.third == "hoja" }
            val mejorHoja = hoja.maxOfOrNull { it.second } ?: 0.0
            // Si lo mejor que se ve en esos 10 s no pasa de 20 dB, sigue viéndose el documento: la hoja no llega.
            val llegaHoja = if (mejorHoja < 20.0) null else hoja.firstOrNull { it.second >= mejorHoja - 1.0 }?.first
            val docQuieto = vistos.filter { it.first in 5.0..9.9 }.map { it.second }
            val docFinal = vistos.filter { it.first in 27.0..29.9 }.map { it.second }
            salida.append("${v.nombre}\n")
            salida.append("   codificador: ${v.w}x${v.h}, declarados $fpsDeclarados fps y ${tasa / 1000} kbit/s; se le dan ${v.fps} por segundo (tasa real ~${TASA_REAL / 1000} kbit/s)\n")
            salida.append("   fotogramas: ${tamanos.size} · claves: ${claves.size} en ${claves.take(12)} · el mayor: ${tamanos.maxOrNull()} B · media de los claves: ${claves.mapNotNull { tamanos.getOrNull(it) }.average().toInt()} B · de los demás: ${tamanos.filterIndexed { i, _ -> i !in claves }.average().toInt()} B\n")
            salida.append("   total: %.0f KiB en %.0f s = %.1f KB/s (el cable da %.1f)\n".format(tamanos.sum() / 1024.0, SEGUNDOS, tamanos.sum() / SEGUNDOS / 1000, EncuadreVideo.UTILES * 10 / 1000.0))
            salida.append("   cola desbordada (se pide un clave): $clavesPorDesborde veces · fotogramas por encima del tope del cable: $demasiadoGrandes" + (if (v.claveAlCambiar) " · claves por cambio de pantalla: $clavesPorCambio" else "") + "\n")
            salida.append("   del codificador a la pantalla del otro: mediana %.1f s · máximo %.1f s (n=%d)\n".format(retrasos.sorted().let { if (it.isEmpty()) 0.0 else it[it.size / 2] }, retrasos.maxOrNull() ?: 0.0, retrasos.size))
            salida.append("   el documento quieto (5–10 s): PSNR %.1f dB · al final (27–30 s): %.1f dB\n".format(docQuieto.average(), docFinal.average()))
            salida.append("   la hoja (pantalla nueva a los 10 s): se ve bien (a 1 dB de lo mejor, %.1f dB) a los %s s\n\n".format(mejorHoja, llegaHoja?.let { "%.1f".format(it - 10.0) } ?: "— (no llega en 10 s)"))
        }
        File(dir, "medida.txt").writeText(salida.toString())
        println(salida)
    }
}
