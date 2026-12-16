package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.crypto.PrekeyBundle
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.privchat.chat.ChatEngine
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * **Fase 0 de docs/diseno-llamadas-grupo-y-directos.md**: lo que el §3.10 deja
 * SIN MEDIR de los grupos y se puede medir sin teléfonos, con el motor de
 * producción ([ChatEngine] + [TorTransport]) y **por Tor real**, al estilo de
 * [MedicionGruposTorTest] (N motores, cada uno con su arti y su onion, en una
 * sola JVM).
 *
 * **O148 — la nota de voz de grupo de 16 KB × (N−1).** La nota de voz de grupo
 * no existe todavía (es la F1). Lo que sí existe es su vehículo: un sobre de
 * grupo por el abanico de siempre, en el cuanto de 16 KB. Aquí se manda **un
 * texto de grupo de ~12 000 caracteres**, que el motor mete en ese mismo
 * cuanto (`TEXT_LARGE`) y reparte por los mismos cuatro carriles; y, en la
 * misma ventana y alternando, un texto corto (cuanto de 1 KB) como control.
 * Se mide cuánto tarda en llegar al primero, a la mitad y a todos, y lo que
 * el grupo apunta como enviado (para comprobar que de verdad fue el cuanto de
 * 16 KB). Escribe el admin, que tiene sesión con todos: no se esperan las
 * presentaciones.
 *
 * **O147 — la presentación adelantada.** «Adelantar» la presentación al entrar
 * en una sala (§6.5 del diseño) no está escrito. Lo que hay hoy es
 * `revisarPresentaciones`, que se dispara en el tick general. Aquí se forman
 * a la vez dos grupos iguales de 1 + M desconocidos: en uno el tick va cada
 * 60 s (la cadencia de [MedicionGruposTorTest]) y en el otro cada 2 s, que es
 * lo más cerca de «dispararla en el momento» que deja el código de hoy sin
 * tocarlo. Se mide, par a par, cuánto tarda en haber sesión en los dos lados
 * desde que el grupo está formado. Es una cota de lo que daría adelantarla,
 * no la función.
 *
 * No corre sola. Con `java` a pelo (así sale la salida a la vista):
 *
 * ```
 * java -Xmx4g -cp "$(cat escritorio/build/classpath-pruebas.txt)" -Djava.library.path=nativo/linux-x86_64 \
 *   es.secureaudit.privchat.escritorio.MedicionFase0Grupos nota 8        # o 32
 * java … es.secureaudit.privchat.escritorio.MedicionFase0Grupos presentacion 4
 * ```
 */
class MedicionFase0GruposTorTest {
    @Test
    fun notaDeVozDe16KbPorElAbanico() {
        val n = System.getenv("PRIVCHAT_F0_NOTA_N")?.toIntOrNull()
        assumeTrue("solo con PRIVCHAT_F0_NOTA_N", n != null && n >= 3)
        MedicionFase0Grupos().nota(n!!, System.getenv("PRIVCHAT_F0_RONDAS")?.toIntOrNull() ?: 3)
    }

    @Test
    fun presentacionAdelantada() {
        val m = System.getenv("PRIVCHAT_F0_PRESENTACION_M")?.toIntOrNull()
        assumeTrue("solo con PRIVCHAT_F0_PRESENTACION_M", m != null && m >= 2)
        MedicionFase0Grupos().presentacion(m!!)
    }
}

class MedicionFase0Grupos {

    companion object {
        @JvmStatic
        fun main(args: Array<String>) {
            val m = MedicionFase0Grupos()
            when (args.getOrNull(0)) {
                "nota" -> m.nota(args[1].toInt(), args.getOrNull(2)?.toInt() ?: 3)
                "presentacion" -> m.presentacion(args.getOrNull(1)?.toInt() ?: 4)
                else -> error("nota <N> [rondas] | presentacion [M]")
            }
            // Los hilos de arti no son demonios: sin esto la JVM no acaba.
            kotlin.system.exitProcess(0)
        }
    }

    private class Extremo(val nombre: String, val engine: ChatEngine, val tor: TorTransport, val storage: SecureStorage) {
        val peerId: String get() = engine.peerId
    }

    private val raiz: File = Files.createTempDirectory("medicion-f0-grupos").toFile()
    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private fun metrica(clave: String, valor: Any) = println(">>> METRICA $clave = $valor   [t=${s()} s, ${java.time.LocalTime.now().toString().take(8)}]")

    private fun extremo(nombre: String): Extremo {
        val identity = IdentityKeyPair.generate()
        val storage = SecureStorage(AlmacenJdbc.abrir(File(raiz, "$nombre.db").absolutePath, "clave-de-prueba".toCharArray()))
        val tor = TorTransport(
            stateDir = File(raiz, "${nombre}_tor_state"),
            cacheDir = File(raiz, "${nombre}_tor_cache"),
            onionKeyVault = File(raiz, "${nombre}_hsid.bin"),
            contentKey = ByteArray(32) { 3 },
        )
        val engine = ChatEngine(
            identity = identity,
            prekeys = PrekeyBundle.generate(identity),
            storage = storage,
            transport = tor,
            displayName = nombre,
            attachmentsDir = File(raiz, "att_$nombre"),
            contentKey = ByteArray(32) { 1 },
        ).also { it.start() }
        return Extremo(nombre, engine, tor, storage)
    }

    private fun espera(que: String, ms: Long, cada: Long = 5_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < ms) {
            if (condicion()) {
                println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                paso()
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO (${ms / 1000} s): $que   [t=${s()} s]")
        return condicion()
    }

    private fun mensajes(e: Extremo, chat: String) = e.engine.state.value.messages(chat)

    /** Arranca los Tor por lotes de 8 y devuelve los que quedaron en línea. */
    private fun arrancar(todos: List<Extremo>): List<Extremo> {
        val arranques = Executors.newFixedThreadPool(8)
        val tiempos = ConcurrentHashMap<String, Long>()
        for (e in todos) {
            arranques.submit {
                val ti = System.currentTimeMillis()
                if (e.tor.start() is TorStatus.Online) tiempos[e.nombre] = (System.currentTimeMillis() - ti) / 1000
            }
        }
        arranques.shutdown()
        arranques.awaitTermination(30, TimeUnit.MINUTES)
        metrica("tor.arrancados", "${tiempos.size} de ${todos.size}; mediana ${tiempos.values.sorted().let { if (it.isEmpty()) -1 else it[it.size / 2] }} s, máx ${tiempos.values.maxOrNull() ?: -1} s")
        return todos.filter { tiempos.containsKey(it.nombre) }
    }

    /** El admin se empareja con cada miembro: invitación y saludo en los dos sentidos. */
    private fun emparejar(admin: Extremo, miembros: List<Extremo>): List<Extremo> {
        val tEmp = System.currentTimeMillis()
        for (m in miembros) {
            m.engine.addContactFromInvitation(admin.engine.createInvitation(m.nombre), "admin")
            m.engine.sendText(admin.peerId, "hola")
        }
        espera("${admin.nombre} recibe el saludo de todos", 20 * 60_000, paso = {
            for (m in miembros) runCatching { m.engine.retryNow(admin.peerId) }
        }) { miembros.all { m -> mensajes(admin, m.peerId).any { it.body == "hola" } } }
        val conSaludo = miembros.filter { m -> mensajes(admin, m.peerId).any { it.body == "hola" } }
        for (m in conSaludo) admin.engine.sendText(m.peerId, "hola a ti")
        espera("todos reciben la respuesta de ${admin.nombre}", 20 * 60_000, paso = {
            for (m in conSaludo) runCatching { admin.engine.retryNow(m.peerId) }
        }) { conSaludo.all { m -> mensajes(m, admin.peerId).any { it.body == "hola a ti" } } }
        val listos = conSaludo.filter { m -> mensajes(m, admin.peerId).any { it.body == "hola a ti" } }
        metrica("emparejamiento.${admin.nombre}", "${listos.size} de ${miembros.size} en ${(System.currentTimeMillis() - tEmp) / 1000} s")
        return listos
    }

    /** Crea el grupo, lo aceptan todos y espera a que todos tengan la lista. Devuelve el id. */
    private fun formar(admin: Extremo, miembros: List<Extremo>, nombre: String): String {
        val tGrupo = System.currentTimeMillis()
        val gid = admin.engine.createGroup(nombre, miembros.map { it.peerId })
        espera("$nombre: todos ven la invitación", 20 * 60_000, paso = {
            runCatching { admin.engine.processRetryTick() }
        }) { miembros.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true } }
        for (m in miembros) runCatching { m.engine.acceptGroupInvitation(gid) }
        espera("$nombre: el admin tiene a todos activos", 20 * 60_000, paso = {
            for (m in miembros) runCatching { m.engine.retryNow(admin.peerId) }
        }) { admin.engine.state.value.grupo(gid)?.miembrosActivos == miembros.size + 1 }
        espera("$nombre: todos tienen la lista completa", 20 * 60_000, paso = {
            runCatching { admin.engine.processRetryTick() }
        }) { miembros.all { it.engine.state.value.grupo(gid)?.miembrosActivos == miembros.size + 1 } }
        metrica("grupo.$nombre.formado", "${(System.currentTimeMillis() - tGrupo) / 1000} s; grande=${admin.storage.group(gid)?.grande}")
        return gid
    }

    private fun cerrar(todos: List<Extremo>) {
        for (e in todos) runCatching { e.engine.close() }
        for (e in todos) runCatching { e.tor.stop() }
    }

    // ---------------- O148: un sobre de grupo de 16 KB a N−1 ----------------

    /** Manda [texto] al grupo y apunta cuándo llega a cada destino. */
    private fun medirEnvio(etiqueta: String, autor: Extremo, destinos: List<Extremo>, gid: String, texto: String, plazoMs: Long = 15 * 60_000) {
        val antes = autor.storage.group(gid)?.bytesEnviados ?: 0L
        val llegadas = ConcurrentHashMap<String, Long>()
        val t = System.currentTimeMillis()
        autor.engine.sendGroupText(gid, texto)
        val tVuelve = System.currentTimeMillis() - t
        var ultimoTick = System.currentTimeMillis()
        while (llegadas.size < destinos.size && System.currentTimeMillis() - t < plazoMs) {
            for (d in destinos) {
                if (llegadas.containsKey(d.nombre)) continue
                if (mensajes(d, gid).any { it.body.length == texto.length && it.body == texto }) llegadas[d.nombre] = System.currentTimeMillis() - t
            }
            if (System.currentTimeMillis() - ultimoTick > 5_000) {
                ultimoTick = System.currentTimeMillis()
                runCatching { autor.engine.processRetryTick() }
            }
            Thread.sleep(100)
        }
        val v = llegadas.values.sorted()
        fun seg(ms: Long?) = if (ms == null) "—" else "%.1f".format(ms / 1000.0)
        // Las confirmaciones tardan algo más que la entrega: se les da un rato.
        espera("$etiqueta: confirmado", 120_000, cada = 5_000, paso = { runCatching { autor.engine.processRetryTick() } }) {
            mensajes(autor, gid).firstOrNull { it.body.length == texto.length && it.body == texto }?.entrega?.let { it.first == destinos.size } == true
        }
        val entrega = mensajes(autor, gid).firstOrNull { it.body.length == texto.length && it.body == texto }?.entrega
        val bytes = (autor.storage.group(gid)?.bytesEnviados ?: 0L) - antes
        metrica(
            "envio.$etiqueta",
            "llegan ${v.size} de ${destinos.size}; primero ${seg(v.firstOrNull())} s, mediana ${seg(v.getOrNull(v.size / 2))} s, " +
                "p90 ${seg(v.getOrNull((v.size - 1) * 9 / 10))} s, todos ${if (v.size == destinos.size) seg(v.last()) else "NO (plazo)"} s; " +
                "sendGroupText volvió en $tVuelve ms; confirmados $entrega; bytes apuntados $bytes (${if (destinos.isNotEmpty()) bytes / destinos.size else 0} por destino)",
        )
    }

    fun nota(n: Int, rondas: Int) {
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.AVISO)
        metrica("nota.config", "N=$n rondas=$rondas")
        val todos = (0 until n).map { extremo("m$it") }
        // El «tick del servicio» y el relleno, cada minuto, como MedicionGruposTorTest.
        val reloj = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "f0-tick").apply { isDaemon = true } }
        reloj.scheduleAtFixedRate({ for (e in todos) runCatching { e.engine.processRetryTick() } }, 60, 60, TimeUnit.SECONDS)
        reloj.scheduleAtFixedRate({ for (e in todos) runCatching { e.engine.sendDummyToRandomContact() } }, 45, 60, TimeUnit.SECONDS)
        try {
            val vivos = arrancar(todos)
            val admin = todos[0]
            check(admin in vivos) { "el admin no arrancó" }
            val miembros = emparejar(admin, vivos.filter { it != admin })
            check(miembros.size >= 2) { "no hay miembros" }
            val gid = formar(admin, miembros, "Nota$n")
            metrica("nota.miembros", "${miembros.size + 1} (${miembros.size} destinos)")
            // ~12 000 caracteres ASCII: cabe en el cuanto de 16 KB y no en el de 1 KB.
            val relleno = "0123456789abcdefghijklmnopqrstuvwxyz ".repeat(400).take(12_000)
            for (r in 1..rondas) {
                medirEnvio("texto_1KB.admin.ronda$r", admin, miembros, gid, "corto $r de admin")
                medirEnvio("sobre_16KB.admin.ronda$r", admin, miembros, gid, "largo $r de admin $relleno")
            }
            // Un miembro que no es el admin, hacia quienes tenga sesión ya (presentados).
            val autor = miembros.last()
            val conSesion = (listOf(admin) + miembros.filter { it != autor }).filter { d ->
                d == admin || autor.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == d.peerId }?.tieneSesion == true
            }
            metrica("nota.miembro.con_sesion", "${conSesion.size} de ${miembros.size} (los demás esperan su presentación y no se miden)")
            if (conSesion.size == miembros.size) {
                medirEnvio("texto_1KB.miembro", autor, conSesion, gid, "corto de ${autor.nombre}")
                medirEnvio("sobre_16KB.miembro", autor, conSesion, gid, "largo de ${autor.nombre} $relleno")
            }
            metrica("fin.segundos", s())
        } finally {
            reloj.shutdownNow()
            cerrar(todos)
        }
    }

    // ---------------- O147: presentación entre miembros sin sesión ----------------

    fun presentacion(m: Int) {
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.AVISO)
        metrica("presentacion.config", "dos grupos de 1 + $m desconocidos a la vez: tick cada 60 s y tick cada 2 s")
        val lenta = (0..m).map { extremo("l$it") }
        val rapida = (0..m).map { extremo("r$it") }
        val todos = lenta + rapida
        val reloj = Executors.newScheduledThreadPool(2) { r -> Thread(r, "f0-tick").apply { isDaemon = true } }
        // El relleno, igual en las dos (sin él, un control que falló una vez espera su backoff entero).
        reloj.scheduleAtFixedRate({ for (e in todos) runCatching { e.engine.sendDummyToRandomContact() } }, 45, 60, TimeUnit.SECONDS)
        try {
            val vivos = arrancar(todos)
            check(vivos.size == todos.size) { "no arrancaron todos: ${vivos.size} de ${todos.size}" }
            val ml = emparejar(lenta[0], lenta.drop(1))
            val mr = emparejar(rapida[0], rapida.drop(1))
            check(ml.size == m && mr.size == m) { "no se emparejaron todos" }
            // Desde aquí, la única diferencia entre los dos grupos: cada cuánto va el tick.
            reloj.scheduleAtFixedRate({ for (e in lenta) runCatching { e.engine.processRetryTick() } }, 60, 60, TimeUnit.SECONDS)
            reloj.scheduleAtFixedRate({ for (e in rapida) runCatching { e.engine.processRetryTick() } }, 2, 2, TimeUnit.SECONDS)
            val gids = ConcurrentHashMap<String, String>()
            val formados = ConcurrentHashMap<String, Long>()
            val hilos = listOf("lenta" to lenta, "rapida" to rapida).map { (nombre, e) ->
                kotlin.concurrent.thread(name = "f0-formar-$nombre") {
                    gids[nombre] = formar(e[0], e.drop(1), nombre)
                    formados[nombre] = System.currentTimeMillis()
                }
            }
            hilos.forEach { it.join() }
            // Par a par: cuándo hay sesión en los dos lados, contado desde que SU grupo quedó formado.
            val pares = ArrayList<Triple<String, Extremo, Extremo>>()
            for ((nombre, e) in listOf("lenta" to lenta, "rapida" to rapida)) {
                val mm = e.drop(1)
                for (i in mm.indices) for (j in i + 1 until mm.size) pares += Triple(nombre, mm[i], mm[j])
            }
            val hecho = ConcurrentHashMap<Int, Long>()
            fun conSesion(nombre: String, a: Extremo, b: Extremo): Boolean {
                val gid = gids.getValue(nombre)
                val ab = a.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == b.peerId }?.tieneSesion == true
                val ba = b.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == a.peerId }?.tieneSesion == true
                return ab && ba
            }
            val limite = System.currentTimeMillis() + 40 * 60_000
            var informe = 0L
            while (hecho.size < pares.size && System.currentTimeMillis() < limite) {
                for ((k, p) in pares.withIndex()) {
                    if (!hecho.containsKey(k) && conSesion(p.first, p.second, p.third)) hecho[k] = System.currentTimeMillis() - formados.getValue(p.first)
                }
                if (System.currentTimeMillis() - informe > 60_000) {
                    informe = System.currentTimeMillis()
                    println(">>> presentaciones: ${hecho.size} de ${pares.size} pares con sesión   [t=${s()} s]")
                }
                Thread.sleep(250)
            }
            for (nombre in listOf("lenta", "rapida")) {
                val v = pares.withIndex().filter { it.value.first == nombre }.map { hecho[it.index] }
                val ok = v.filterNotNull().sorted()
                metrica(
                    "presentacion.$nombre",
                    "pares con sesión ${ok.size} de ${v.size}; segundos desde que el grupo quedó formado: " +
                        ok.joinToString(" ") { "%.0f".format(it / 1000.0) } +
                        if (ok.isNotEmpty()) " (mín ${ok.first() / 1000}, mediana ${ok[ok.size / 2] / 1000}, máx ${ok.last() / 1000})" else "",
                )
            }
            // Y, con la sesión hecha, lo que tarda un miembro en hacerse oír por los demás
            // (un sobre de 1 KB a cada uno: lo que costaría mandar un SALA_ENTRO).
            for ((nombre, e) in listOf("lenta" to lenta, "rapida" to rapida)) {
                val gid = gids.getValue(nombre)
                val autor = e.last()
                val destinos = e.dropLast(1)
                if (pares.withIndex().filter { it.value.first == nombre }.all { hecho.containsKey(it.index) }) {
                    medirEnvio("texto_1KB.miembro.$nombre", autor, destinos, gid, "hola de ${autor.nombre}", plazoMs = 5 * 60_000)
                }
            }
            metrica("fin.segundos", s())
        } finally {
            reloj.shutdownNow()
            cerrar(todos)
        }
    }
}
