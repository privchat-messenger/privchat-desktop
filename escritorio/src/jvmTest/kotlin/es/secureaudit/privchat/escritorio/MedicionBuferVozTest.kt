package es.secureaudit.privchat.escritorio

import es.secureaudit.privchat.llamada.BuferVoz
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.Random

/**
 * **Fase 0 de docs/diseno-llamadas-grupo-y-directos.md**: una comprobación
 * que salió de las pasadas por Tor, hecha aparte y **sin red**, para no
 * suponer la causa.
 *
 * En las pasadas, el [BuferVoz] de producción daba mucha más voz «ocultada»
 * que la que llega tarde con un búfer fijo de 500 ms sobre la misma voz. Aquí
 * se le da de comer al búfer de producción una voz sintética con reloj de
 * mentira —un lote de 12 tramas cada 240 ms, cada uno con su retardo de red— y
 * se le saca una trama cada 20 ms, como el altavoz. Se cambia **una sola
 * cosa** entre los casos: el retardo del **primer** lote respecto a los demás.
 *
 * Lo que se quiere ver es si el punto de partida de la reproducción queda
 * anclado al primer lote (que llega cuando el objetivo aún es de 240 ms: un
 * lote justo) y si después el búfer vuelve a coger margen o no.
 *
 * ```
 * java -cp "$(cat escritorio/build/classpath-pruebas.txt)" es.secureaudit.privchat.escritorio.MedicionBuferVoz
 * ```
 */
class MedicionBuferVozTest {
    @Test
    fun elArranqueDelBufer() {
        assumeTrue("solo con PRIVCHAT_F0_BUFER=1", System.getenv("PRIVCHAT_F0_BUFER") == "1")
        MedicionBuferVoz.correr()
    }

    /**
     * **Fase 2 (O166)**: el mismo búfer, las mismas redes y los mismos
     * primeros lotes, comparando el rellenado de las llamadas 1:1 (espera un
     * segundo vacío) con el de las salas (al primer vacío). Se cuenta lo que
     * **no suena** de verdad —lo ocultado más el silencio de rellenar— y lo
     * que cuesta: el retardo medio con el que suena cada trama.
     */
    @Test
    fun elBuferDeLaSala() {
        assumeTrue("solo con PRIVCHAT_F2_BUFER=1", System.getenv("PRIVCHAT_F2_BUFER") == "1")
        MedicionBuferVoz.correrSala()
    }
}

object MedicionBuferVoz {
    @JvmStatic
    fun main(args: Array<String>) = correr()

    /**
     * Simula [segundos] de voz. El lote k sale en k·240 ms y llega con el
     * retardo `retardo(k)`. Devuelve (porcentaje ocultado en total, porcentaje
     * ocultado pasados los primeros 30 s, objetivo final en ms).
     */
    private fun simular(segundos: Int, retardo: (Int) -> Int): Triple<Double, Double, Int> {
        var ahora = 0L
        val b = BuferVoz(240) { ahora }
        val lotes = segundos * 1000 / 240
        val llegada = IntArray(lotes) { it * 240 + retardo(it) }
        val orden = (0 until lotes).sortedBy { llegada[it] }
        var siguienteLote = 0
        var rep30 = 0L
        var ocu30 = 0L
        val fin = segundos * 1000
        var t = llegada[orden[0]]
        while (t < fin) {
            ahora = t.toLong()
            while (siguienteLote < lotes && llegada[orden[siguienteLote]] <= t) {
                val k = orden[siguienteLote++]
                b.meter(k * 12L, List(12) { ByteArray(30) })
            }
            b.sacar()
            if (t < 30_000) {
                rep30 = b.reproducidas
                ocu30 = b.ocultadas
            }
            t += 20
        }
        val total = 100.0 * b.ocultadas / maxOf(1, b.reproducidas + b.ocultadas)
        val regimen = 100.0 * (b.ocultadas - ocu30) / maxOf(1, (b.reproducidas - rep30) + (b.ocultadas - ocu30))
        return Triple(total, regimen, b.objetivoMs)
    }

    /** Lo mismo con un búfer fijo: tarde = llega más de [buferMs] por encima del mejor retardo. */
    private fun tardeFijo(segundos: Int, buferMs: Int, retardo: (Int) -> Int): Double {
        val lotes = segundos * 1000 / 240
        val r = IntArray(lotes) { retardo(it) }
        val mejor = r.min()
        return 100.0 * r.count { it > mejor + buferMs } / lotes
    }

    /** Como [simular], con el umbral de rellenado [vacio]: (% que no sonó, retardo medio de lo que sonó en ms, objetivo final). */
    private fun simularSala(segundos: Int, vacio: Int?, retardo: (Int) -> Int): Triple<Double, Double, Int> {
        var ahora = 0L
        val b = if (vacio == null) BuferVoz(240) { ahora } else BuferVoz(240, vacioParaRellenar = vacio) { ahora }
        val lotes = segundos * 1000 / 240
        val llegada = IntArray(lotes) { it * 240 + retardo(it) }
        val orden = (0 until lotes).sortedBy { llegada[it] }
        var siguienteLote = 0
        val fin = segundos * 1000
        var t = llegada[orden[0]]
        var sumaRetardo = 0L
        var sonadas = 0L
        var mudas = 0L
        var empezo = false
        while (t < fin) {
            ahora = t.toLong()
            while (siguienteLote < lotes && llegada[orden[siguienteLote]] <= t) {
                val k = orden[siguienteLote++]
                // Cada trama lleva su número: así se sabe con cuánto retraso suena.
                b.meter(k * 12L, List(12) { i -> val s = k * 12 + i; byteArrayOf((s shr 16).toByte(), (s shr 8).toByte(), s.toByte()) })
            }
            val trama = b.sacar()
            if (trama != null) {
                empezo = true
                val s = ((trama[0].toInt() and 0xff) shl 16) or ((trama[1].toInt() and 0xff) shl 8) or (trama[2].toInt() and 0xff)
                sumaRetardo += t - s * 20L
                sonadas++
            } else if (empezo) {
                mudas++
            }
            t += 20
        }
        return Triple(100.0 * mudas / maxOf(1, sonadas + mudas), sumaRetardo.toDouble() / maxOf(1, sonadas), b.objetivoMs)
    }

    fun correrSala() {
        val salida = StringBuilder()
        fun di(s: String) { println(">>> $s"); salida.appendLine(s) }
        di("BuferVoz con voz sintética: lotes de 240 ms, 180 s, reloj de mentira. «No sonó» = ocultado + silencio de rellenar, desde la primera trama que suena.")
        di("red | primer lote | 1:1 (un segundo vacío): no sonó · retardo medio | sala (al primer vacío): no sonó · retardo medio | tarde con búfer fijo de 500 ms")
        val redes = listOf<Pair<String, (Random) -> Int>>(
            "tranquila 150–250 ms" to { a -> 150 + a.nextInt(100) },
            "normal 150–450 ms" to { a -> 150 + a.nextInt(300) },
            "a trompicones (3 % a 0,9–1,5 s)" to { a -> if (a.nextInt(100) < 3) 900 + a.nextInt(600) else 150 + a.nextInt(300) },
            "mala (150–1 350 ms, como el peor enlace de la sala real)" to { a -> 150 + a.nextInt(1200) },
        )
        // Dos niveles, como parece haber ido el peor enlace de la sala real del 26-11 (su objetivo saltaba
        // al tope y volvía cada medio minuto): un camino lento que entrega siempre y otro rápido que solo
        // entrega unos segundos de cada treinta. Aquí el retardo depende de cuándo sale el lote, no del azar.
        di("--- dos niveles: camino lento (~1,5 s) y uno rápido (~0,3 s) que solo entrega 3 s (o 8 s) de cada 30 ---")
        for (rapidoMs in listOf(3_000, 8_000)) {
            val a = Random(7)
            val retardos = IntArray(180_000 / 240) { k -> if ((k * 240) % 30_000 < rapidoMs) 250 + a.nextInt(100) else 1_450 + a.nextInt(100) }
            val (m1, r1, _) = simularSala(180, null) { retardos[it] }
            val (m2, r2, _) = simularSala(180, 1) { retardos[it] }
            di("dos niveles, rápido %d s de cada 30 | | %.1f %% · %.0f ms | %.1f %% · %.0f ms | %.1f %%".format(rapidoMs / 1000, m1, r1, m2, r2, tardeFijo(180, 500) { retardos[it] }))
        }
        di("--- redes al azar ---")
        for ((nombre, red) in redes) {
            for ((primero, que) in listOf(150 to "el más rápido", 300 to "uno corriente", 450 to "uno lento")) {
                val a = Random(7)
                val retardos = IntArray(180_000 / 240) { red(a) }
                retardos[0] = primero
                val (m1, r1, _) = simularSala(180, null) { retardos[it] }
                val (m2, r2, _) = simularSala(180, 1) { retardos[it] }
                val fijo = tardeFijo(180, 500) { retardos[it] }
                di("%s | %d ms (%s) | %.1f %% · %.0f ms | %.1f %% · %.0f ms | %.1f %%".format(nombre, primero, que, m1, r1, m2, r2, fijo))
            }
        }
        java.io.File("build/bufer-sala.txt").apply { parentFile?.mkdirs() }.writeText(salida.toString())
    }

    fun correr() {
        println(">>> BuferVoz de producción con voz sintética: lotes de 240 ms, 180 s, reloj de mentira")
        println(">>> caso | primer lote | resto | ocultado total | ocultado tras 30 s | objetivo final | tarde con búfer fijo de 500 ms")
        // Tres redes: tranquila (retardo 150–250 ms), normal (150–450) y a trompicones (150–450 y un 3 % de lotes a 900–1500).
        val redes = listOf<Pair<String, (Random) -> Int>>(
            "tranquila 150–250 ms" to { a -> 150 + a.nextInt(100) },
            "normal 150–450 ms" to { a -> 150 + a.nextInt(300) },
            "a trompicones (3 % a 0,9–1,5 s)" to { a -> if (a.nextInt(100) < 3) 900 + a.nextInt(600) else 150 + a.nextInt(300) },
        )
        for ((nombre, red) in redes) {
            for ((primero, que) in listOf(150 to "el más rápido posible", 300 to "uno corriente", 450 to "uno lento", 1200 to "uno muy lento")) {
                val a = Random(7)
                val retardos = IntArray(180_000 / 240) { red(a) }
                retardos[0] = primero
                val (total, regimen, objetivo) = simular(180) { retardos[it] }
                val fijo = tardeFijo(180, 500) { retardos[it] }
                println(">>> %s | %d ms (%s) | | %.1f %% | %.1f %% | %d ms | %.1f %%".format(nombre, primero, que, total, regimen, objetivo, fijo))
            }
        }
    }
}
