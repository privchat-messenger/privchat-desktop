package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * **O297 contra lo que está en la calle** (29-11-2026): quien manda lleva el arreglo (este árbol, un
 * [ServiciosEscritorio] entero) y quien recibe son **los binarios publicados de la 2.31.0**
 * (`pruebas/interop-231/Perfil231.kt`, en su proceso), por Tor de verdad. El caso exacto del fallo: el otro está en la
 * 2.29, escribe —y con eso recibe mi perfil de ahora, sin la frase—, se actualiza a la 2.31.0 y vuelve a escribir.
 * Tiene que acabar con mi frase y mi portada. Con `PRIVCHAT_PERFIL_231_COMO_ANTES=1` este lado manda como la 2.31
 * (el fallo, tal cual): es el control, y ahí la frase NO tiene que llegar.
 *
 * ```
 * pruebas/interop-231/compilar.sh <trabajo> Perfil231.kt
 * pruebas/interop-231/correr.sh   <trabajo> <buzón> Perfil231Kt        # en otra consola
 * PRIVCHAT_PERFIL_231_BUZON=<buzón> gradlew :escritorio-app:jvmTest --tests "*PerfilInterop231TorRealTest*"
 * ```
 */
class PerfilInterop231TorRealTest {

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                runCatching(paso)
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    @Test
    fun quienSeActualizaALa231PublicadaRecibeLaFraseYLaPortada() {
        val buzon = System.getenv("PRIVCHAT_PERFIL_231_BUZON")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_PERFIL_231_BUZON=<buzón>", buzon != null)
        buzon!!
        val comoAntes = System.getenv("PRIVCHAT_PERFIL_231_COMO_ANTES") == "1"
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-perfil-231").toFile()
        val informe = File("build/perfil-231").apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(raiz, "una frase larga de prueba para el perfil con la 2.31".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = "nuevo")
        servicios.preferencias.condicionesAceptadas = true
        val engine = servicios.engine
        engine.perfilComoLa231 = comoAntes
        metrica("este.lado.manda", if (comoAntes) "como la 2.31 publicada (control: el fallo)" else "con el arreglo")
        val eventosViejo = File(buzon, "viejo-eventos.txt")
        fun lineasViejo() = if (eventosViejo.isFile) eventosViejo.readLines() else emptyList()
        fun perfilesViejo() = lineasViejo().filter { it.startsWith("perfil ") }
        fun contadorViejo() = perfilesViejo().lastOrNull()?.substringAfter("contador=")?.substringBefore(' ')?.toLongOrNull() ?: 0L
        try {
            servicios.arrancar()
            assertTrue("Tor en este lado", espera("Tor", 15) { servicios.tor.status.value is TorStatus.Online })
            val f = File(buzon, "invitacion-viejo.txt")
            assertTrue("la 2.31.0 deja su invitación en el buzón", espera("invitación de la 2.31.0", 15) { f.isFile && f.length() > 0 })
            // Un onion recién nacido tarda en ser alcanzable: se le dan dos minutos y se insiste con el sobre entero.
            while (s() < 150) Thread.sleep(1000)
            val viejo = engine.addContactFromInvitation(f.readText().trim(), "Viejo")
            engine.sendText(viejo, "hola, soy el árbol nuevo")
            assertTrue(
                "la 2.31.0 confirma el saludo",
                espera("ACK de la 2.31.0", 15, cada = 30_000, paso = { engine.retryNow(viejo, todo = true) }) {
                    engine.state.value.messages(viejo).any { it.outgoing && it.state == MessageState.ACKED }
                },
            )
            metrica("emparejado.segundos", s())

            // Mi perfil: foto, frase y portada. Al otro, que no ha enseñado que lee la frase, solo le toca la foto.
            engine.ponerMiFoto(ByteArray(900) { (it * 5).toByte() })
            engine.ponerMiEstado("De viaje hasta el lunes")
            engine.ponerMiPortada("oceano")
            // La foto le sale cuando dé señal de vida o ya (según le conste que la lee): se le da un rato.
            espera("la 2.29 recibe algo de mi perfil (o no, hasta que escriba)", 3, paso = { engine.retryNow(viejo) }) { perfilesViejo().any { " foto=900 " in "$it " } }
            val antesDeEscribir = contadorViejo()
            metrica("la229.contador.antes.de.escribir", antesDeEscribir)

            // 1) Estando en la 2.29, escribe. Con eso le sale mi perfil de ahora, sin la frase.
            File(buzon, "orden-escribir").writeText("1")
            assertTrue("me llega lo que escribe la 2.29", espera("texto de la 2.29", 10, paso = { engine.retryNow(viejo) }) {
                engine.state.value.messages(viejo).any { !it.outgoing && it.body == "sigo en la 2.29" }
            })
            assertTrue("a la 2.29 le llega mi perfil de ahora (contador mayor), sin la frase", espera("perfil sin frase en la 2.29", 10, paso = { engine.retryNow(viejo) }) {
                contadorViejo() > antesDeEscribir && perfilesViejo().last().contains("foto=900") && perfilesViejo().last().contains("frase=-")
            })
            val corto = contadorViejo()
            metrica("la229.contador.con.el.perfil.sin.frase", corto)

            // 2) Se actualiza a la 2.31.0 y vuelve a escribir.
            File(buzon, "orden-actualizarse").writeText("1")
            assertTrue("me llega lo que escribe ya actualizado", espera("texto de la 2.31.0", 10, paso = { engine.retryNow(viejo) }) {
                engine.state.value.messages(viejo).any { !it.outgoing && it.body == "ya me he actualizado" }
            })
            val llego = espera("la frase y la portada en la 2.31.0 publicada", if (comoAntes) 4 else 10, paso = { engine.retryNow(viejo) }) {
                perfilesViejo().last().let { it.contains("frase=De viaje hasta el lunes") && it.contains("portada=oceano") }
            }
            metrica("la231.contador.al.final", contadorViejo())
            metrica("la231.perfil.al.final", perfilesViejo().last())
            metrica("la.frase.y.la.portada.llegan", llego)
            if (comoAntes) {
                assertTrue("CONTROL: mandando como la 2.31 la frase NO llega (O297) y el contador no sube", !llego && contadorViejo() == corto)
            } else {
                assertTrue("a la 2.31.0 publicada le llegan la frase y la portada", llego)
                assertTrue("con un contador mayor que el del perfil corto", contadorViejo() > corto)
                assertTrue("y la foto sigue", perfilesViejo().last().contains("foto=900"))
            }
        } finally {
            File(buzon, "fin").writeText("1")
            File(informe, if (comoAntes) "metricas-control.txt" else "metricas.txt").writeText(metricas.toString())
            runCatching { File(informe, if (comoAntes) "viejo-eventos-control.txt" else "viejo-eventos.txt").writeText(lineasViejo().joinToString("\n")) }
            runCatching { servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
