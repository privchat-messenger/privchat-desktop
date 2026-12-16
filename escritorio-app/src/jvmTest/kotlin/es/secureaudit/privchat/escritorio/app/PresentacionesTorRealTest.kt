package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.protocol.Grupo
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EntrarSala
import es.secureaudit.privchat.llamada.EstadoEnlace
import es.secureaudit.privchat.llamada.EstadoSala
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * **O212: una ronda corta para ver si los que solo se conocen por el grupo
 * llegan a tener sesión entre sí**, por Tor de verdad, y dónde se queda la
 * pareja que no llega (docs/diseno-llamadas-grupo-y-directos.md §19, O212).
 *
 * N instancias de `ServiciosEscritorio` en un PC, cada una con su arti y su
 * onion. Ana se empareja con las demás, crea el grupo y todas aceptan a la
 * vez. Desde ahí **la prueba no empuja nada**: corre lo que corre en la app
 * (el tick de 30 s y el relleno). Se apunta, segundo a segundo, qué lado de
 * cada pareja tiene sesión con el otro. Al acabar el plazo, de cada pareja
 * que no está completa se apunta cómo está por dentro (quién inicia, si la
 * presentación salió, qué hay en cola hacia quién) y se **sondea**:
 *
 * - **la matriz**: de cada nodo a cada otro, un envío crudo por Tor (unos
 *   bytes que el otro tira), con lo que tarda o si no entra en los 45 s del
 *   transporte. Dice si lo que falla es un nodo (su fila: no sale; su
 *   columna: no le entran) o una pareja suelta. Con dos **testigos** que no
 *   han hablado con nadie: clientes sin historia hacia ningún onion;
 * - lo que no entró se repite cada minuto, para ver si se cura solo y cuándo;
 * - pareja **a medias** (el que inicia tiene sesión, el otro no): un relleno
 *   del que inicia al otro, que es lo único que lleva el saludo;
 * - pareja **sin nada**: se repite la presentación como la repetiría una
 *   llamada (O167) y se mira si entonces cuaja.
 *
 * Con `PRIVCHAT_O212_MODO=sala`, en vez de sondear, todas entran en una
 * llamada del grupo y se mira si las parejas que faltaban se enlazan dentro.
 *
 * ```
 * PRIVCHAT_O212=1 gradlew :escritorio-app:jvmTest --tests "*PresentacionesTorRealTest*"
 * ```
 * `PRIVCHAT_O212_NODOS` (6), `PRIVCHAT_O212_MINUTOS` (4), `PRIVCHAT_O212_ETIQUETA` (carpeta de salida en `build/o212/`),
 * `PRIVCHAT_O212_LOG_ARTI` (filtro del registro de arti, p. ej. `warn,tor_hsclient=debug`; sale por stderr, sin hora).
 */
class PresentacionesTorRealTest {

    private class Nodo(val nombre: String, val almacen: AlmacenEscritorio, val servicios: ServiciosEscritorio) {
        val engine get() = servicios.engine
        val storage get() = almacen.storage
        val peerId: String get() = engine.peerId
        fun activa() = servicios.salas.estado as? EstadoSala.Activa
        fun enCurso(): Set<String> = activa()?.participantes?.filter { it.estado == EstadoEnlace.EN_CURSO }?.map { it.peerId }?.toSet() ?: emptySet()
    }

    /** De qué nodo es cada hilo: lo hereda quien se crea mientras se monta y se arranca ese nodo. Orientativo (los hilos compartidos no valen). */
    private val nodoDelHilo = InheritableThreadLocal<String>()

    private val t0 = System.currentTimeMillis()
    private fun s() = "%.1f".format((System.currentTimeMillis() - t0) / 1000.0)
    private lateinit var salida: File

    private fun paso(linea: String) {
        // Con la hora de reloj: el stderr nativo de arti se sella con ella desde fuera, y así casan.
        val l = "[t=${s()}|${"%.1f".format(java.util.Locale.ROOT, System.currentTimeMillis() / 1000.0)}] $linea"
        println(">>> $l")
        // También a stderr: los avisos de arti van ahí, sin hora, y así quedan entre dos marcas.
        System.err.println(">>> $l")
        runCatching { File(salida, "pasos.txt").appendText(l + "\n") }
    }

    private fun espera(que: String, segundos: Long, empujar: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimo = 0L
        while (System.currentTimeMillis() - inicio < segundos * 1000) {
            if (runCatching(condicion).getOrDefault(false)) {
                paso("OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que")
                return true
            }
            if (System.currentTimeMillis() - ultimo > 10_000) {
                runCatching(empujar)
                ultimo = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        paso("TIEMPO AGOTADO ($segundos s): $que")
        return runCatching(condicion).getOrDefault(false)
    }

    private fun mensajes(n: Nodo, chat: String) = n.engine.state.value.messages(chat)

    @Test
    fun losQueSoloSeConocenPorElGrupoLleganATenerSesion() {
        assumeTrue("solo con PRIVCHAT_O212=1", System.getenv("PRIVCHAT_O212") == "1")
        val cuantos = System.getenv("PRIVCHAT_O212_NODOS")?.toIntOrNull() ?: 6
        val minutos = System.getenv("PRIVCHAT_O212_MINUTOS")?.toDoubleOrNull() ?: 4.0
        val modo = System.getenv("PRIVCHAT_O212_MODO") ?: "fuera"
        salida = File("build/o212/" + (System.getenv("PRIVCHAT_O212_ETIQUETA") ?: "ronda")).apply { deleteRecursively(); mkdirs() }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())

        // El registro del núcleo, entero y con hora, a un fichero (por defecto solo salen los avisos, sin hora).
        val registro = File(salida, "registro-nucleo.txt")
        val anterior = Registro.sumidero
        Registro.sumidero = object : Registro.Sumidero {
            override fun escribir(nivel: Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
                if (nivel == Registro.Nivel.DEPURACION) return
                val l = "[t=${s()}] ${nivel.name.first()} $tag [${Thread.currentThread().name}|${nodoDelHilo.get() ?: "?"}]: $mensaje" +
                    (error?.let { " (${it::class.simpleName}: ${it.message})" } ?: "")
                synchronized(registro) { runCatching { registro.appendText(l + "\n") } }
            }
        }

        val raiz = Files.createTempDirectory("privchat-o212").toFile()
        val nombres = listOf("ana", "bruno", "carla", "dani", "eva", "fran", "gema", "hugo").take(cuantos)
        fun montar(nombre: String): Nodo {
            nodoDelHilo.set(nombre)
            val dir = File(raiz, nombre).apply { mkdirs() }
            val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para las presentaciones".toCharArray())
            // El registro interno de arti (apagado en la app): solo para ver qué hace su cliente de servicios onion mientras nuestro envío espera.
            val servicios = ServiciosEscritorio(almacen, displayName = nombre, logArti = System.getenv("PRIVCHAT_O212_LOG_ARTI").orEmpty())
            servicios.preferencias.condicionesAceptadas = true
            servicios.mediosLlamada = { MediosTono(440.0) }
            servicios.recibirLlamadas(true)
            return Nodo(nombre, almacen, servicios).also { nodoDelHilo.set("prueba") }
        }
        val todos = nombres.map { montar(it) }
        // Dos que no se emparejan con nadie: arrancan con los demás (su onion no es «recién nacido» cuando se usa) y no han hablado con ningún otro.
        val testigos = listOf("testigo1", "testigo2").map { montar(it) }
        val ana = todos[0]
        val otros = todos.drop(1)
        fun nombreDe(p: String) = todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8)
        val resumen = StringBuilder()
        fun apunta(l: String) {
            paso(l)
            resumen.appendLine(l)
        }
        try {
            for (e in todos + testigos) {
                nodoDelHilo.set(e.nombre)
                e.servicios.arrancar()
            }
            nodoDelHilo.set("prueba")
            val enLinea = HashMap<String, String>()
            assertTrue("todos en línea", espera("Tor en los ${cuantos + testigos.size}", 900) {
                for (e in todos + testigos) if (e.nombre !in enLinea && e.servicios.tor.status.value is TorStatus.Online) enLinea[e.nombre] = s()
                enLinea.size == cuantos + testigos.size
            })
            for (e in todos + testigos) apunta("QUIEN ${e.nombre} = ${e.peerId.take(8)} · en línea a los ${enLinea[e.nombre]} s")

            // Ana se empareja con cada uno (esto sí se empuja: no es lo que se mide).
            for (m in otros) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            assertTrue(espera("Ana recibe los saludos", 1200, empujar = { for (m in otros) m.engine.retryNow(ana.peerId) }) {
                otros.all { m -> mensajes(ana, m.peerId).any { it.body.startsWith("hola ana") } }
            })
            for (m in otros) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            assertTrue(espera("reciben la respuesta", 1200, empujar = { for (m in otros) ana.engine.retryNow(m.peerId) }) {
                otros.all { m -> mensajes(m, ana.peerId).any { it.body.startsWith("hola ") } }
            })

            // El grupo: aceptan todos a la vez, como cuando se crea y la gente lo abre.
            val gid = ana.engine.createGroup("O212", otros.map { it.peerId })
            assertTrue(espera("ven la invitación", 900, empujar = { ana.engine.processRetryTick() }) {
                otros.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true }
            })
            val tAceptan = System.currentTimeMillis()
            for (m in otros) m.engine.acceptGroupInvitation(gid)
            paso("ACEPTAN todos; desde aquí la prueba no empuja nada")

            // Lo que se mide: cada lado de cada pareja, segundo a segundo.
            val parejas = otros.flatMapIndexed { i, a -> otros.drop(i + 1).map { b -> if (Grupo.iniciaElPar(a.peerId, b.peerId)) a to b else b to a } }
            val desde = HashMap<Pair<String, String>, Double>()
            val listaCompleta = HashMap<String, Double>()
            fun muestrear() {
                val t = (System.currentTimeMillis() - tAceptan) / 1000.0
                for (n in otros) {
                    if (n.nombre !in listaCompleta && n.engine.state.value.grupo(gid)?.let { it.enLista && it.miembrosActivos == cuantos } == true) {
                        listaCompleta[n.nombre] = t
                        paso("LISTA completa en ${n.nombre} a los ${"%.0f".format(t)} s de aceptar")
                    }
                }
                for ((x, y) in parejas) for ((a, b) in listOf(x to y, y to x)) {
                    val k = a.nombre to b.nombre
                    if (k !in desde && a.engine.haySesionCon(b.peerId)) {
                        desde[k] = t
                        paso("SESION ${a.nombre}→${b.nombre} a los ${"%.0f".format(t)} s de aceptar" + if (a === x) " (inicia)" else "")
                    }
                }
            }
            fun completas() = parejas.count { (x, y) -> (x.nombre to y.nombre) in desde && (y.nombre to x.nombre) in desde }
            val fin = System.currentTimeMillis() + (minutos * 60_000).toLong()
            while (System.currentTimeMillis() < fin && completas() < parejas.size) {
                muestrear()
                Thread.sleep(1000)
            }
            muestrear()
            val tObservado = (System.currentTimeMillis() - tAceptan) / 1000
            apunta("RESULTADO a los $tObservado s de aceptar: ${completas()} de ${parejas.size} parejas presentadas por el grupo con sesión en los dos lados")
            for (n in otros) if (n.nombre !in listaCompleta) apunta("LISTA: ${n.nombre} sigue sin la lista completa (activos que ve: ${n.engine.state.value.grupo(gid)?.miembrosActivos})")

            // Cómo está por dentro cada pareja que no está completa.
            fun cola(de: Nodo, a: Nodo) = de.storage.salientesEnCola(a.peerId).joinToString { "${it.msgType}/${it.body.take(18)}/${it.state}" }.ifEmpty { "nada" }
            fun miembro(en: Nodo, de: Nodo) = en.storage.groupMembers(gid).firstOrNull { it.peerId == de.peerId }
            val aMedias = ArrayList<Pair<Nodo, Nodo>>()
            val sinNada = ArrayList<Pair<Nodo, Nodo>>()
            for ((x, y) in parejas) {
                val xy = (x.nombre to y.nombre) in desde
                val yx = (y.nombre to x.nombre) in desde
                if (xy && yx) continue
                val clase = when {
                    xy -> "A MEDIAS (quien inicia tiene sesión; el otro no)"
                    yx -> "AL REVÉS (tiene sesión quien NO inicia)"
                    else -> "SIN NADA"
                }
                if (xy && !yx) aMedias.add(x to y) else if (!xy && !yx) sinNada.add(x to y)
                val mx = miembro(y, x)
                val my = miembro(x, y)
                apunta(
                    "PAREJA ${x.nombre}(inicia)–${y.nombre}: $clase" +
                        " · en ${y.nombre}, ${x.nombre} está ${mx?.estado}, presentado=${mx?.presentado}" +
                        (mx?.presentadoEn?.let { " hace ${"%.0f".format(System.currentTimeMillis() / 1000.0 - it)} s" } ?: "") +
                        " · en ${x.nombre}, ${y.nombre} está ${my?.estado}" +
                        " · cola ${y.nombre}→ana: ${cola(y, ana)} · cola ana→${x.nombre}: ${cola(ana, x)}" +
                        " · cola ${x.nombre}→${y.nombre}: ${cola(x, y)} · cola ${y.nombre}→${x.nombre}: ${cola(y, x)}",
                )
            }

            if (modo == "sala") {
                // En vez de sondear: todos a una llamada del grupo, y a ver si las que faltaban se enlazan dentro.
                for (e in todos) e.engine.activarLlamadasGrupo(gid, true)
                Thread.sleep(3000)
                assertEquals(EntrarSala.HECHO, ana.servicios.salas.empezar(gid))
                espera("la tarjeta llega", 300) { otros.all { n -> mensajes(n, gid).any { it.sala != null } } }
                for (m in otros) {
                    val t = mensajes(m, gid).mapNotNull { it.sala }.lastOrNull() ?: continue
                    m.servicios.salas.unirse(gid, t.idSala, listOfNotNull(t.autor))
                }
                val tSala = System.currentTimeMillis()
                paso("SALA: todos dentro a la vez")
                val enlazadas = HashMap<Pair<String, String>, Double>()
                val minutosSala = System.getenv("PRIVCHAT_O212_MINUTOS_SALA")?.toDoubleOrNull() ?: minutos
                val finSala = System.currentTimeMillis() + (minutosSala * 60_000).toLong()
                fun todasEnlazadas() = todos.all { a -> a.enCurso().size == cuantos - 1 }
                while (System.currentTimeMillis() < finSala && !todasEnlazadas()) {
                    val t = (System.currentTimeMillis() - tSala) / 1000.0
                    muestrear()
                    for (a in todos) for (p in a.enCurso()) {
                        val k = a.nombre to nombreDe(p)
                        if (k !in enlazadas) {
                            enlazadas[k] = t
                            paso("ENLACE ${k.first}→${k.second} a los ${"%.0f".format(t)} s de entrar")
                        }
                    }
                    Thread.sleep(1000)
                }
                apunta("SALA a los ${(System.currentTimeMillis() - tSala) / 1000} s: " + if (todasEnlazadas()) "todos enlazados con todos" else "faltan enlaces")
                for (a in todos) {
                    apunta("SALA · ${a.nombre}: " + (a.activa()?.participantes?.joinToString { p -> "${nombreDe(p.peerId)}=${p.estado}/${p.caminos}c" } ?: "fuera") +
                        " · sin sesión con: " + todos.filter { it !== a && !a.engine.haySesionCon(it.peerId) }.joinToString { it.nombre }.ifEmpty { "nadie" })
                }
                for ((x, y) in parejas) {
                    if (x.enCurso().contains(y.peerId) && y.enCurso().contains(x.peerId)) continue
                    apunta("SALA · PAREJA SIN ENLACE ${x.nombre}(inicia)–${y.nombre}: sesión ${x.nombre}→${y.nombre}=${x.engine.haySesionCon(y.peerId)}, ${y.nombre}→${x.nombre}=${y.engine.haySesionCon(x.peerId)}" +
                        " · cola ${x.nombre}→${y.nombre}: ${cola(x, y)} · cola ${y.nombre}→${x.nombre}: ${cola(y, x)} · cola ${y.nombre}→ana: ${cola(y, ana)} · cola ana→${x.nombre}: ${cola(ana, x)}")
                }
                // O213 de paso: cuelgan todos a la vez, y la tarjeta tiene que cerrarse en todos.
                val hilos = todos.map { n -> kotlin.concurrent.thread { n.servicios.salas.salir() } }
                hilos.forEach { it.join() }
                val tCuelgan = System.currentTimeMillis()
                paso("CUELGAN todos a la vez")
                val cerradas = espera("la tarjeta se cierra en todos", 180) { todos.all { n -> mensajes(n, gid).mapNotNull { it.sala }.lastOrNull()?.terminada == true } }
                apunta("O213: tras colgar todos a la vez, la tarjeta " + (if (cerradas) "se cierra en todos a los ${(System.currentTimeMillis() - tCuelgan) / 1000} s" else "NO se cierra en " +
                    todos.filter { n -> mensajes(n, gid).mapNotNull { it.sala }.lastOrNull()?.terminada != true }.joinToString { it.nombre }))
            } else {
                // La matriz: de cada uno a cada otro, un envío crudo por Tor. Cada origen, en su hilo; sus destinos, de uno en uno.
                val sondeados = todos + testigos
                val basura = ByteArray(48) { 7 }
                fun matriz(titulo: String, pares: List<Pair<Nodo, Nodo>>): Map<Pair<Nodo, Nodo>, Long> {
                    val r = java.util.concurrent.ConcurrentHashMap<Pair<Nodo, Nodo>, Long>()
                    val hilos = pares.groupBy { it.first }.map { (de, suyos) ->
                        kotlin.concurrent.thread {
                            for ((_, a) in suyos) {
                                val c = System.currentTimeMillis()
                                val ok = runCatching { de.servicios.tor.send(a.servicios.tor.myAddress(), basura) }.getOrDefault(false)
                                r[de to a] = if (ok) System.currentTimeMillis() - c else -1L
                            }
                        }
                    }
                    hilos.forEach { it.join() }
                    apunta("MATRIZ $titulo (ms; NO = no entró en 45 s; filas = quién envía)")
                    apunta("MATRIZ " + "".padEnd(9) + sondeados.joinToString("") { it.nombre.take(8).padStart(9) })
                    for (de in sondeados) {
                        if (pares.none { it.first === de }) continue
                        apunta("MATRIZ " + de.nombre.take(8).padEnd(9) + sondeados.joinToString("") { a ->
                            (r[de to a]?.let { if (it < 0) "NO" else it.toString() } ?: "·").padStart(9)
                        })
                    }
                    return r
                }
                val todosLosPares = sondeados.flatMap { de -> sondeados.filter { it !== de }.map { de to it } }
                var fallan = matriz("a los $tObservado s de aceptar", todosLosPares).filter { it.value < 0 }.keys.toList()
                apunta("MATRIZ: no entraron ${fallan.size} de ${todosLosPares.size}: " + fallan.joinToString { "${it.first.nombre}→${it.second.nombre}" }.ifEmpty { "ninguno" })
                // Lo que no entró, otra vez cada minuto: ¿se cura solo?
                var vuelta = 0
                while (fallan.isNotEmpty() && vuelta < 6) {
                    vuelta++
                    Thread.sleep(60_000)
                    muestrear()
                    val otra = matriz("repetición $vuelta de lo que no entró", fallan)
                    for ((k, v) in otra) if (v >= 0) apunta("MATRIZ: ${k.first.nombre}→${k.second.nombre} ENTRA a la repetición $vuelta (${v} ms)")
                    fallan = otra.filter { it.value < 0 }.keys.toList()
                }
                apunta("MATRIZ: tras $vuelta repeticiones siguen sin entrar: " + fallan.joinToString { "${it.first.nombre}→${it.second.nombre}" }.ifEmpty { "ninguno" })
                // A medias: ¿llega ahora un relleno de quien inicia (lo único que lleva el saludo), y con eso se cierra el par?
                for ((x, y) in aMedias) {
                    if (y.engine.haySesionCon(x.peerId)) {
                        apunta("SONDA ${x.nombre}→${y.nombre}: mientras tanto ${y.nombre} YA tiene sesión (sin empujarla)")
                        continue
                    }
                    val c1 = System.currentTimeMillis()
                    val ok = x.engine.sendDummy(y.peerId)
                    apunta("SONDA ${x.nombre}→${y.nombre}: relleno de ${x.nombre} ${if (ok) "ENTREGADO" else "NO entregado"} en ${System.currentTimeMillis() - c1} ms")
                    if (ok) {
                        val curada = espera("${y.nombre} tiene sesión con ${x.nombre} tras la sonda", 30) { y.engine.haySesionCon(x.peerId) }
                        apunta("SONDA ${x.nombre}→${y.nombre}: tras el relleno entregado, ${y.nombre} ${if (curada) "YA tiene sesión" else "sigue SIN sesión"}")
                    }
                }
                // Sin nada: se repite la presentación como lo haría una llamada (O167), y se mira si cuaja.
                for ((x, y) in sinNada) {
                    paso("REPITE la presentación ${y.nombre}→(ana)→${x.nombre}")
                    y.engine.adelantarPresentacionSala(gid, x.peerId, null)
                    val t1 = System.currentTimeMillis()
                    val cuaja = espera("${x.nombre} y ${y.nombre} con sesión tras repetir la presentación", 150) { x.engine.haySesionCon(y.peerId) && y.engine.haySesionCon(x.peerId) }
                    apunta("REPETIDA ${x.nombre}–${y.nombre}: " + (if (cuaja) "cuaja en ${(System.currentTimeMillis() - t1) / 1000} s" else
                        "NO cuaja en 150 s (sesión ${x.nombre}→${y.nombre}=${x.engine.haySesionCon(y.peerId)}, ${y.nombre}→${x.nombre}=${y.engine.haySesionCon(x.peerId)})"))
                }
            }
            apunta("TIEMPOS de sesión (s desde aceptar): " + parejas.joinToString { (x, y) ->
                "${x.nombre}–${y.nombre}=" + (desde[x.nombre to y.nombre]?.let { "%.0f".format(it) } ?: "—") + "/" + (desde[y.nombre to x.nombre]?.let { "%.0f".format(it) } ?: "—")
            })
            apunta("RONDA completa en ${s()} s")
        } finally {
            File(salida, "resumen.txt").writeText(resumen.toString())
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos + testigos) runCatching { e.servicios.close() }
            Registro.sumidero = anterior
            raiz.deleteRecursively()
        }
    }
}
