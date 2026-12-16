package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.crypto.MlDsa
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * **Fase 0 de docs/diseno-llamadas-grupo-y-directos.md, pendiente O152**: lo
 * que cuesta el sello ML-DSA-65 de un segmento de un directo de canal (§9.5:
 * una firma cada 6 s con voz, cada 10 s con vídeo).
 *
 * Usa la firma de producción ([MlDsa.firmar], la misma que `Canal.firmarPost`)
 * sobre mensajes del tamaño de un segmento: ~9,3 KB (6 s de voz) y ~255 KB
 * (10 s de vídeo). Mide en **esta máquina y esta JVM**: es un PC, no un
 * teléfono. Lo que da es la cifra de escritorio y una base para estimar; el
 * teléfono sigue **SIN MEDIR** (hace falta el aparato).
 *
 * Imprime `>>> METRICA`. No corre sola:
 *
 * ```
 * PRIVCHAT_F0_FIRMA=1 gradlew :escritorio:jvmTest --tests '*MedicionFirmaSegmentoTest*'
 * java -cp "$(cat escritorio/build/classpath-pruebas.txt)" es.secureaudit.privchat.escritorio.MedicionFirmaSegmento
 * ```
 */
class MedicionFirmaSegmentoTest {
    @Test
    fun costeDeFirmarUnSegmento() {
        assumeTrue("solo con PRIVCHAT_F0_FIRMA=1", System.getenv("PRIVCHAT_F0_FIRMA") == "1")
        MedicionFirmaSegmento.correr()
    }
}

object MedicionFirmaSegmento {
    @JvmStatic
    fun main(args: Array<String>) = correr()

    private fun metrica(clave: String, valor: Any) = println(">>> METRICA $clave = $valor")

    private fun pct(v: List<Double>, p: Int) = v.sorted()[(v.size - 1) * p / 100]

    private fun fmt(x: Double) = "%.2f".format(x)

    fun correr() {
        metrica("maquina", "${System.getProperty("os.name")} ${System.getProperty("os.arch")}, ${Runtime.getRuntime().availableProcessors()} hilos, JVM ${System.getProperty("java.version")}")
        val par = MlDsa.generar()
        val semilla = par.semilla
        val publica = MlDsa.publicaDe(semilla)
        for ((etiqueta, bytes) in listOf("voz_6s_9300B" to 9_300, "video_10s_255000B" to 255_000)) {
            val mensaje = CryptoPrimitives.randomBytes(bytes)
            // La primera firma, en frío (clases sin cargar, sin compilar): lo que
            // paga el primer segmento de un directo.
            val t0 = System.nanoTime()
            var firma = MlDsa.firmar(semilla, mensaje)
            metrica("$etiqueta.primera_ms", fmt((System.nanoTime() - t0) / 1e6))
            check(firma.size == MlDsa.SIGNATURE_BYTES) { "firma de ${firma.size} bytes" }
            repeat(200) { firma = MlDsa.firmar(semilla, mensaje) }
            val firmar = ArrayList<Double>()
            val verificar = ArrayList<Double>()
            repeat(500) { i ->
                mensaje[i % bytes] = (mensaje[i % bytes] + 1).toByte()
                val a = System.nanoTime()
                firma = MlDsa.firmar(semilla, mensaje)
                val b = System.nanoTime()
                check(MlDsa.verificar(publica, mensaje, firma))
                val c = System.nanoTime()
                firmar += (b - a) / 1e6
                verificar += (c - b) / 1e6
            }
            metrica("$etiqueta.firmar_ms", "media ${fmt(firmar.average())} mediana ${fmt(pct(firmar, 50))} p95 ${fmt(pct(firmar, 95))} máx ${fmt(firmar.max())} (500 firmas, un hilo)")
            metrica("$etiqueta.verificar_ms", "media ${fmt(verificar.average())} mediana ${fmt(pct(verificar, 50))} p95 ${fmt(pct(verificar, 95))} máx ${fmt(verificar.max())}")
            val cada = if (bytes < 100_000) 6.0 else 10.0
            metrica("$etiqueta.carga_de_un_nucleo_pct", "%.4f (una firma de ${fmt(firmar.average())} ms cada ${cada.toInt()} s)".format(100.0 * firmar.average() / (cada * 1000)))
        }
    }
}
