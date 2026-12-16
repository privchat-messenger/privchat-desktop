package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.SalaUi
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.ClaseSala
import es.secureaudit.privchat.llamada.EntrarSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import es.secureaudit.privchat.llamada.EventoSala
import es.secureaudit.privchat.llamada.FinSala
import es.secureaudit.privchat.llamada.PedirPalabra
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

/**
 * **Un directo de un escritorio a ocho oyentes por Tor de verdad**: el
 * criterio de «hecho» de la fase 3 de las llamadas en grupo que no se puede
 * dar por bueno con el bus en memoria
 * (docs/diseno-llamadas-grupo-y-directos.md §10 y §17, fila F3).
 *
 * Es un **directo para contactos**: nueve [ServiciosEscritorio] enteros
 * —almacén cifrado en disco, su arti, su onion, su relleno y su tick—, ocho
 * de ellos emparejados solo con quien emite y con las llamadas activadas en
 * los dos lados. Quien emite «habla» un tono con el Opus de la aplicación; a
 * cada oyente se le analiza lo que le llega al altavoz para saber cuántos
 * segundos lo oye de verdad. Los oyentes no abren el micrófono ni mandan voz.
 *
 * Y lo que se comprueba con la red de por medio, además de que se oye: que
 * ningún oyente ve a nadie más que a quien emite, que quitar a uno no toca a
 * los demás, y que al terminar se acaba para todos y se cierran las tarjetas.
 *
 * No corre sola: sale a la red y tarda de quince a veinticinco minutos.
 *
 * ```
 * PRIVCHAT_DIRECTO_TOR=1 gradlew :escritorio-app:jvmTest --tests "*DirectoTorRealTest*"
 * ```
 *
 * `PRIVCHAT_DIRECTO_MINUTOS` cambia lo que dura la emisión (por defecto, 5) y
 * `PRIVCHAT_DIRECTO_OYENTES` cuántos escuchan (por defecto, 8).
 */
class DirectoTorRealTest {

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio, val medios: MediosTono, val almacen: AlmacenEscritorio) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
        val estados = CopyOnWriteArrayList<EstadoSala>()
        val eventos = CopyOnWriteArrayList<Pair<Long, EventoSala>>()
        fun activa() = servicios.salas.estado as? EstadoSala.Activa
        fun enCurso(): Set<String> = activa()?.participantes?.filter { it.estado == EstadoEnlace.EN_CURSO }?.map { it.peerId }?.toSet() ?: emptySet()
        fun fin() = estados.filterIsInstance<EstadoSala.Terminada>().lastOrNull()?.motivo
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun escritorio(raiz: File, nombre: String, hz: Double): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para el directo".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosTono(hz)
        val e = Escritorio(nombre, servicios, medios, almacen)
        servicios.mediosLlamada = { medios }
        servicios.recibirLlamadas(true)
        servicios.salas.alCambiar = { e.estados.add(it) }
        servicios.salas.alEvento = { e.eventos.add(System.currentTimeMillis() to it) }
        return e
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

    private fun mensajes(e: Escritorio, chat: String) = e.engine.state.value.messages(chat)
    private fun tarjetas(e: Escritorio, chat: String): List<SalaUi> = mensajes(e, chat).mapNotNull { it.sala }

    @Test
    fun unDirectoDeUnEscritorioAOchoOyentesPorTor() {
        assumeTrue("solo con PRIVCHAT_DIRECTO_TOR=1", System.getenv("PRIVCHAT_DIRECTO_TOR") == "1")
        val minutos = System.getenv("PRIVCHAT_DIRECTO_MINUTOS")?.toDoubleOrNull() ?: 5.0
        val cuantos = System.getenv("PRIVCHAT_DIRECTO_OYENTES")?.toIntOrNull() ?: 8
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-directo-tor").toFile()
        val ana = escritorio(raiz, "ana", TONOS_SALA[0])
        // El tono de un oyente no sale nunca (no habla): se le da uno que no está entre los que se buscan.
        val oyentes = (1..cuantos).map { escritorio(raiz, "oyente$it", 97.0 + it) }
        val todos = listOf(ana) + oyentes
        val informe = File("build/directo-tor").apply { mkdirs() }
        val muestras = StringBuilder("t_s;quien;con;estado;hablante;bufer_ms;voz_tardia_por_mil;caminos\n")
        try {
            // 1. Los nueve con su onion publicado.
            for (e in todos) e.servicios.arrancar()
            assertTrue("todos en línea", espera("Tor en los ${todos.size}", 20) { todos.all { it.servicios.tor.status.value is TorStatus.Online } })
            metrica("tor.todos_en_linea.segundos", s())

            // 2. Cada oyente se empareja con Ana y solo con Ana: entre ellos no se conocen.
            for (m in oyentes) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            assertTrue(espera("Ana recibe los $cuantos saludos", 20, paso = { for (m in oyentes) m.engine.retryNow(ana.peerId) }) {
                oyentes.all { m -> mensajes(ana, m.peerId).any { it.body.startsWith("hola ana") } }
            })
            for (m in oyentes) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            assertTrue(espera("los $cuantos reciben la respuesta", 20, paso = { for (m in oyentes) ana.engine.retryNow(m.peerId) }) {
                oyentes.all { m -> mensajes(m, ana.peerId).any { it.body.startsWith("hola ") } }
            })
            metrica("emparejados.segundos", s())

            // 3. El consentimiento que ya existe: las llamadas, activadas en los dos lados de cada chat.
            assertEquals("sin llamadas activadas no hay a quién avisar", EntrarSala.SIN_CONTACTOS, ana.servicios.salas.empezarDirecto(oyentes.map { it.peerId }))
            for (m in oyentes) {
                ana.engine.activarLlamadas(m.peerId, true)
                m.engine.activarLlamadas(ana.peerId, true)
            }
            ana.engine.prepararDirectos()
            assertTrue(
                "Ana puede avisar a los $cuantos",
                espera("llamadas activadas en los dos lados y salas entendidas", 15, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    ana.engine.contactosParaDirecto().toSet() == oyentes.map { it.peerId }.toSet() && oyentes.all { it.engine.llamadasCon(ana.peerId) }
                },
            )
            metrica("llamadas_activadas.segundos", s())

            // 4. Ana empieza el directo: el aviso llega al chat de cada uno con ella, sin timbre.
            val tEmpieza = System.currentTimeMillis()
            assertEquals(EntrarSala.HECHO, ana.servicios.salas.empezarDirecto(oyentes.map { it.peerId }))
            assertTrue("la tarjeta llega a los $cuantos", espera("tarjeta del directo", 10, paso = { ana.engine.processRetryTick() }) {
                oyentes.all { m -> tarjetas(m, ana.peerId).singleOrNull()?.let { it.directo && it.autor == ana.peerId } == true }
            })
            metrica("aviso.llega_a_todos.segundos", (System.currentTimeMillis() - tEmpieza) / 1000.0)
            assertEquals(ClaseSala.DIRECTO_CONTACTOS, ana.activa()!!.clase)
            assertTrue(ana.activa()!!.soyEmisor)
            val idSala = ana.activa()!!.idSala
            // Y en el de Ana, una tarjeta por contacto avisado.
            assertTrue(oyentes.all { m -> tarjetas(ana, m.peerId).singleOrNull()?.let { it.directo && it.autor == null && it.idSala == idSala } == true })

            // 5. Entran los ocho, de uno en uno, y se apunta lo que tarda cada uno en enlazarse con quien emite.
            // Si a alguno no le conecta (por Tor hay intentos que agotan el plazo, §3.8) y el gestor acaba dándolo
            // por cortado, hace lo que haría la persona: pulsar «Entrar» otra vez. Cada intento queda apuntado.
            for (m in oyentes) {
                val tEntra = System.currentTimeMillis()
                var intentos = 0
                var dentro = false
                while (!dentro && intentos < 3) {
                    intentos++
                    m.estados.clear()
                    val tIntento = System.currentTimeMillis()
                    assertEquals(EntrarSala.HECHO, m.servicios.salas.unirseADirecto(ana.peerId, tarjetas(m, ana.peerId).single().idSala))
                    espera("${m.nombre} dentro (intento $intentos)", 6) { (m.enCurso() == setOf(ana.peerId) && m.peerId in ana.enCurso()) || m.fin() != null }
                    dentro = m.fin() == null && m.enCurso() == setOf(ana.peerId) && m.peerId in ana.enCurso()
                    if (!dentro) {
                        metrica("entrar.${m.nombre}.intento_$intentos", "no entró en ${(System.currentTimeMillis() - tIntento) / 1000} s: ${m.fin() ?: "sin enlazar"}")
                        runCatching { m.servicios.salas.salir() }
                        // Más que la entrada mínima por persona del gestor (10 s).
                        Thread.sleep(12_000)
                    }
                }
                assertTrue("${m.nombre} se enlaza con Ana (en $intentos intentos)", dentro)
                metrica("entrar.${m.nombre}.segundos", (System.currentTimeMillis() - tEntra) / 1000.0)
                metrica("entrar.${m.nombre}.intentos", intentos)
            }
            assertEquals("los $cuantos dentro", oyentes.map { it.peerId }.toSet(), ana.enCurso())
            metrica("directo.todos_dentro.segundos", s())
            for (e in todos) { e.estados.clear(); e.eventos.clear() }
            val tDirecto = System.currentTimeMillis()
            fun minuto() = (System.currentTimeMillis() - tDirecto) / 60_000.0
            fun muestrear() {
                for (e in todos) for (p in e.activa()?.participantes ?: emptyList()) {
                    val con = todos.firstOrNull { it.peerId == p.peerId }?.nombre ?: p.peerId.take(8)
                    muestras.append("${(System.currentTimeMillis() - tDirecto) / 1000};${e.nombre};$con;${p.estado};${p.hablante};${p.bufferMs};${p.ocultadasPorMil};${p.caminos}\n")
                }
            }

            // 6. La emisión. Cada diez segundos se apunta cómo va cada enlace.
            while (minuto() < minutos) {
                Thread.sleep(10_000)
                muestrear()
            }
            muestrear()
            metrica("directo.minutos", "%.1f".format(minuto()))

            // 7. Quién ve a quién: cada oyente, solo a quien emite. Ni un nombre, ni un número de los demás.
            for (m in oyentes) {
                val a = m.activa()
                assertTrue("${m.nombre} sigue dentro", a != null)
                assertEquals("${m.nombre} solo ve a quien emite", listOf(ana.peerId), a!!.participantes.map { it.peerId })
                assertEquals(ClaseSala.DIRECTO_CONTACTOS, a.clase)
                assertFalse("${m.nombre} no habla", a.hablo)
                assertFalse("${m.nombre} no puede pedir la palabra en un directo para contactos", a.puedoPedirPalabra)
                assertEquals(PedirPalabra.NO_SE_PUEDE, m.servicios.salas.pedirPalabra())
                // En su aparato no hay rastro de los demás: su único contacto es Ana.
                assertEquals(listOf(ana.peerId), m.engine.state.value.contacts.filter { !it.esPropio }.map { it.peerId })
                // Y su micrófono no se ha abierto en ningún momento.
                assertEquals("${m.nombre} abrió el micro", 0, m.medios.arranquesConMicro.get())
            }
            assertEquals(cuantos, ana.activa()!!.oyentes)
            assertEquals(1, ana.activa()!!.hablantes)

            // 8. La calidad, apuntada: cuántos segundos oyó cada uno a quien emite, y cómo quedó su enlace.
            for (m in oyentes) {
                val total = m.medios.segundos.get()
                val oido = m.medios.oidos[ana.medios.hz]?.get() ?: 0
                metrica("oye.${m.nombre}", "$oido de $total s (${if (total == 0) 0 else oido * 100 / total} %)")
                val p = m.activa()?.participantes?.firstOrNull()
                if (p != null) metrica("enlace.${m.nombre}", "${p.estado} · búfer ${p.bufferMs} ms · voz tardía ${p.ocultadasPorMil / 10.0} % · ${p.caminos} caminos")
                val reconecto = m.estados.filterIsInstance<EstadoSala.Activa>().any { act -> act.participantes.any { it.estado == EstadoEnlace.RECONECTANDO } }
                metrica("reconectando_alguna_vez.${m.nombre}", reconecto)
                metrica("eventos.${m.nombre}", m.eventos.map { (t, ev) -> "${(t - tDirecto) / 1000}s:${ev::class.simpleName}" })
            }
            metrica("eventos.ana", ana.eventos.map { (t, ev) -> "${(t - tDirecto) / 1000}s:${ev::class.simpleName}" })
            metrica("ana.reconectando_alguna_vez", ana.estados.filterIsInstance<EstadoSala.Activa>()
                .flatMap { act -> act.participantes.filter { it.estado == EstadoEnlace.RECONECTANDO }.map { it.peerId } }.toSet()
                .map { p -> todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8) })
            // La calidad se APUNTA, no se exige (por Tor siempre hay un enlace peor que los demás: §3.6).
            // Lo que sí se exige es que nadie se quede sordo.
            for (m in oyentes) {
                val total = m.medios.segundos.get()
                val oido = m.medios.oidos[ana.medios.hz]?.get() ?: 0
                assertTrue("${m.nombre} oyó a quien emite $oido de $total s", total >= 30 && oido >= total / 2)
            }

            // 9. Ana quita al último: se le acaba a él y solo a él.
            val quitado = oyentes.last()
            val quedan = oyentes.dropLast(1)
            assertTrue(ana.servicios.salas.quitar(quitado.peerId))
            assertTrue("al quitado se le acaba, con su motivo", espera("fuera ${quitado.nombre}", 3, paso = { ana.engine.processRetryTick() }) { quitado.fin() == FinSala.EXPULSADO })
            // Para él el directo ha terminado: su tarjeta, y la de Ana en su chat, se cierran ya.
            assertTrue("la tarjeta del quitado se cierra en los dos chats", espera("tarjeta del quitado", 5, paso = { ana.engine.processRetryTick() }) {
                tarjetas(quitado, ana.peerId).single().terminada && tarjetas(ana, quitado.peerId).single().terminada
            })
            Thread.sleep(5_000)
            assertEquals("los demás siguen dentro", quedan.map { it.peerId }.toSet(), ana.enCurso())
            assertTrue("y sus tarjetas, vivas", quedan.all { !tarjetas(it, ana.peerId).single().terminada })
            assertTrue(quedan.all { it.enCurso() == setOf(ana.peerId) })

            // 10. Ana termina: se acaba para todos, y la tarjeta se cierra en el chat de cada uno.
            val tFin = System.currentTimeMillis()
            ana.servicios.salas.salir()
            assertTrue("a todos se les acaba el directo", espera("fin del directo en los oyentes", 5) {
                quedan.all { it.fin() == FinSala.TERMINADA || it.fin() == FinSala.CORTADA }
            })
            metrica("fin.motivos", quedan.map { "${it.nombre}:${it.fin()}" })
            metrica("fin.segundos", (System.currentTimeMillis() - tFin) / 1000.0)
            assertTrue("la tarjeta se cierra en todos", espera("tarjetas cerradas", 10, paso = { ana.engine.processRetryTick() }) {
                quedan.all { m -> tarjetas(m, ana.peerId).single().terminada } && oyentes.all { m -> tarjetas(ana, m.peerId).single().terminada }
            })
            metrica("tarjeta.duracion_segundos", quedan.map { "${it.nombre}:${tarjetas(it, ana.peerId).single().segundos}" })
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            File(informe, "muestras.csv").writeText(muestras.toString())
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos) runCatching { e.servicios.close() }
            raiz.deleteRecursively()
        }
    }
}
