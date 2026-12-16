package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.traduccion.Traductor
import es.secureaudit.p2pmsg.transport.TorStatus
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * La descarga de un idioma **por Tor de verdad, desde privchat.wiki**, por el
 * mismo camino que la aplicación (`ServiciosEscritorio.modelos` →
 * `TorTransport.torHttpGetBytes`), con una **muerte del proceso a la mitad**
 * que reanuda (docs/diseno-traduccion-chats.md §14, F1, «hecho cuando» 2).
 * Sale a la red y tarda minutos, así que no corre sola. Son dos pasadas sobre
 * la misma carpeta:
 *
 * ```
 * gradlew :escritorio:jvmTest --tests "*ModelosTorRealTest*" -Dprivchat.modelos=1 -Dprivchat.modelos.dir=C:\tmp\modelos-tor -Dprivchat.modelos.morir=40
 * gradlew :escritorio:jvmTest --tests "*ModelosTorRealTest*" -Dprivchat.modelos=1 -Dprivchat.modelos.dir=C:\tmp\modelos-tor
 * ```
 *
 * La primera mata la JVM de golpe (`halt`, sin cerrar nada) al llevar 40
 * trozos; Gradle la da por fallida, que es lo esperado. La segunda abre el
 * mismo perfil, tiene que **seguir desde lo ya escrito** (no desde cero),
 * acabar, y traducir una frase con lo bajado.
 */
class ModelosTorRealTest {

    @Test
    fun unIdiomaPorTorRealConMuerteALaMitad() {
        assumeTrue("se pide con -Dprivchat.modelos=1", System.getProperty("privchat.modelos") == "1")
        val dir = File(System.getProperty("privchat.modelos.dir") ?: error("falta -Dprivchat.modelos.dir"))
        val morir = System.getProperty("privchat.modelos.morir")?.toIntOrNull()
        val idioma = System.getProperty("privchat.modelos.idioma") ?: "ru"
        val minutos = System.getProperty("privchat.modelos.minutos")?.toLongOrNull() ?: 8L
        val id = ModelosConocidos.idTexto(idioma)
        val frase = "una frase larga de prueba para los modelos".toCharArray()
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        dir.mkdirs()
        val raiz = Fichero(dir.absolutePath)
        val almacen = if (AlmacenEscritorio.existe(raiz)) AlmacenEscritorio.abrir(raiz, frase) else AlmacenEscritorio.estrenar(raiz, frase)
        val servicios = ServiciosEscritorio(almacen, relleno = false)
        try {
            servicios.arrancar()
            val limite = System.currentTimeMillis() + minutos * 60_000
            while (System.currentTimeMillis() < limite && servicios.tor.status.value !is TorStatus.Online) Thread.sleep(2_000)
            assertTrue("Tor no publicó en $minutos min: ${servicios.tor.status.value}", servicios.tor.status.value is TorStatus.Online)
            val g = servicios.modelos
            val alEmpezar = g.estado(id)
            println("# al abrir: $alEmpezar")
            val t0 = System.currentTimeMillis()
            g.descargar(id)
            var primero: Int? = null
            var ultimo = -1
            while (true) {
                when (val e = g.estado(id)) {
                    is GestorModelos.Estado.Bajando -> {
                        // El primer estado es siempre 0 (aún no ha contado lo escrito): vale el primer avance.
                        if (primero == null && e.hechos > 0) { primero = e.hechos; println("# primer avance: ${e.hechos}/${e.total} a los ${System.currentTimeMillis() - t0} ms") }
                        if (e.hechos != ultimo) {
                            ultimo = e.hechos
                            if (e.hechos % 10 == 0) println("# ${e.hechos}/${e.total} a los ${(System.currentTimeMillis() - t0) / 1000} s${if (e.esperando) " (esperando red)" else ""}")
                        }
                        if (morir != null && e.hechos >= morir) {
                            println("# MUERTE a los ${e.hechos} trozos, ${(System.currentTimeMillis() - t0) / 1000} s")
                            System.out.flush()
                            Runtime.getRuntime().halt(137)
                        }
                    }
                    is GestorModelos.Estado.Listo -> break
                    is GestorModelos.Estado.Fallo -> error("la descarga falló: ${e.motivo}")
                    GestorModelos.Estado.Ausente -> Unit
                }
                assertTrue("más de 40 min bajando", System.currentTimeMillis() - t0 < 40 * 60_000)
                Thread.sleep(250)
            }
            println("# listo en ${(System.currentTimeMillis() - t0) / 1000} s; empezó en ${primero ?: "(ya estaba)"}")
            if (morir == null && alEmpezar !is GestorModelos.Estado.Listo && System.getProperty("privchat.modelos.reanuda") != "0") {
                // La segunda pasada: no se empieza de cero.
                // (un trozo por Tor tarda segundos: un primer avance de decenas es lo que ya estaba en el disco)
                assertTrue("tenía que reanudar y empezó en $primero", (primero ?: 0) > 1)
            }
            // Lo bajado sirve: una frase, con el motor de verdad.
            assumeTrue("sin biblioteca de traducción aquí", servicios.traductor.disponible)
            val r = runBlocking { servicios.traductor.traducir("Завтра не приду, встретимся в субботу в 18:30.", idioma, "en") }
            println("# $idioma→en: $r")
            assertTrue("no tradujo: $r", r is Traductor.Resultado.Hecha)
            assertEquals(1, servicios.indiceTraduccion.paquetes().count { it.paquete == id && it.listo })
        } finally {
            servicios.close()
        }
    }
}
