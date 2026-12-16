package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.crypto.PrekeyBundle
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.privchat.chat.ChatEngine
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * La fase 0 de docs/diseno-grupos-200.md (§11): un grupo de N motores, cada
 * uno con SU arti y su onion, por Tor de verdad. Mide lo que el diseño pide
 * medir y lo imprime como `>>> METRICA`:
 *
 *  - cuanto tarda cada Tor en publicar su onion;
 *  - cuanto tarda el admin en tener a todos dentro (invitacion, ACEPTO,
 *    lista) y, con N > 16, cuanto tarda el grupo en pasar al regimen grande;
 *  - cuanto tarda «conectado con todos» (las presentaciones entre
 *    desconocidos, que pasan por el admin) y cuantos pares quedan sin sesion
 *    al plazo;
 *  - cuanto tarda un mensaje del admin en llegar a todos los encendidos, y
 *    uno de un miembro (que lo abanica por las sesiones presentadas);
 *  - bytes y sobres que el admin ha gastado en altas (`bytes_enviados`).
 *
 * No corre sola: N arranques de Tor en una JVM. Con N = 32 son ~4 GB de heap
 * (`PRIVCHAT_MEDICION_XMX`), y el arranque va por lotes de 8.
 *
 *     PRIVCHAT_MEDICION_N=32 gradlew :escritorio:jvmTest --tests '*MedicionGruposTorTest*'
 *
 * El tick de la cola se dispara cada 60 s en todos (la app lo hace cada 15
 * min desde el servicio, y antes si el peer habla o un relleno llega), y cada
 * motor manda un relleno a un contacto al azar cada 60 s (la app, cada
 * 20–90 s desde el servicio): sin el relleno, un control de presentacion que
 * fallo una vez espera su backoff entero (hasta 30 min), que es lo que se vio
 * en la primera medicion con 8. Es una medicion de protocolo y transporte,
 * no de la cadencia de Android.
 */
class MedicionGruposTorTest {

    private class Extremo(val nombre: String, val engine: ChatEngine, val tor: TorTransport, val storage: SecureStorage) {
        val peerId: String get() = engine.peerId
    }

    private val raiz: File = Files.createTempDirectory("medicion-grupos").toFile()
    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private fun metrica(clave: String, valor: Any) = println(">>> METRICA $clave = $valor   [t=${s()} s]")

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
            Thread.sleep(1_000)
        }
        println(">>> TIEMPO AGOTADO (${ms / 1000} s): $que   [t=${s()} s]")
        return condicion()
    }

    private fun mensajes(e: Extremo, chat: String) = e.engine.state.value.messages(chat)

    @Test
    fun medirUnGrupoDeNPorTorReal() {
        val n = System.getenv("PRIVCHAT_MEDICION_N")?.toIntOrNull()
        assumeTrue("solo con PRIVCHAT_MEDICION_N", n != null && n >= 3)
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.INFO)
        val todos = (0 until n!!).map { extremo("m$it") }
        val admin = todos[0]
        val miembros = todos.drop(1)
        // Un «tick del servicio» cada minuto en todos, como explica el encabezado.
        val reloj = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "medicion-tick").apply { isDaemon = true } }
        reloj.scheduleAtFixedRate({
            for (e in todos) runCatching { e.engine.processRetryTick() }
        }, 60, 60, TimeUnit.SECONDS)
        reloj.scheduleAtFixedRate({
            for (e in todos) runCatching { e.engine.sendDummyToRandomContact() }
        }, 45, 60, TimeUnit.SECONDS)
        try {
            // 1. Tor, por lotes de 8.
            val arranques = Executors.newFixedThreadPool(8)
            val tiempos = java.util.concurrent.ConcurrentHashMap<String, Long>()
            val fallos = java.util.concurrent.ConcurrentHashMap<String, String>()
            for (e in todos) {
                arranques.submit {
                    val ti = System.currentTimeMillis()
                    val estado = e.tor.start()
                    if (estado is TorStatus.Online) tiempos[e.nombre] = (System.currentTimeMillis() - ti) / 1000 else fallos[e.nombre] = estado.toString()
                }
            }
            arranques.shutdown()
            arranques.awaitTermination(30, TimeUnit.MINUTES)
            metrica("tor.arrancados", "${tiempos.size} de $n")
            metrica("tor.fallidos", fallos)
            metrica("tor.segundos.mediana", tiempos.values.sorted().let { if (it.isEmpty()) -1 else it[it.size / 2] })
            metrica("tor.segundos.max", tiempos.values.maxOrNull() ?: -1)
            assertTrue("al menos tres Tor en linea", tiempos.size >= 3)
            val vivos = todos.filter { tiempos.containsKey(it.nombre) }
            val miembrosVivos = miembros.filter { tiempos.containsKey(it.nombre) }
            assertTrue("el admin en linea", tiempos.containsKey(admin.nombre))

            // 2. El admin se empareja con cada miembro (invitacion + saludo en los dos sentidos).
            val tEmp = System.currentTimeMillis()
            for (m in miembrosVivos) {
                m.engine.addContactFromInvitation(admin.engine.createInvitation(m.nombre), "admin")
                m.engine.sendText(admin.peerId, "hola")
            }
            espera("el admin recibe el saludo de todos", 20 * 60_000, paso = {
                for (m in miembrosVivos) runCatching { m.engine.retryNow(admin.peerId) }
            }) { miembrosVivos.all { m -> mensajes(admin, m.peerId).any { it.body == "hola" } } }
            // Cuantos llegaron de verdad: con el plazo agotado, el numero es el dato.
            metrica("emparejamiento.saludos_en_admin", "${miembrosVivos.count { m -> mensajes(admin, m.peerId).any { it.body == "hola" } }} de ${miembrosVivos.size}")
            for (m in miembrosVivos) admin.engine.sendText(m.peerId, "hola a ti")
            espera("todos reciben la respuesta del admin", 20 * 60_000, paso = {
                for (m in miembrosVivos) runCatching { admin.engine.retryNow(m.peerId) }
            }) { miembrosVivos.all { m -> mensajes(m, admin.peerId).any { it.body == "hola a ti" } } }
            metrica("emparejamiento.respuestas_recibidas", "${miembrosVivos.count { m -> mensajes(m, admin.peerId).any { it.body == "hola a ti" } }} de ${miembrosVivos.size}")
            metrica("emparejamiento.segundos", (System.currentTimeMillis() - tEmp) / 1000)
            val bytesAntes = admin.storage.listGroups().sumOf { it.bytesEnviados }

            // 3. El grupo: invitar, aceptar, lista.
            val tGrupo = System.currentTimeMillis()
            val gid = admin.engine.createGroup("Medicion $n", miembrosVivos.map { it.peerId })
            metrica("grupo.grande_al_crear", admin.storage.group(gid)!!.grande)
            espera("todos ven la invitacion", 20 * 60_000, paso = {
                runCatching { admin.engine.processRetryTick() }
            }) { miembrosVivos.all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true } }
            for (m in miembrosVivos) m.engine.acceptGroupInvitation(gid)
            espera("el admin tiene a todos activos", 20 * 60_000, paso = {
                for (m in miembrosVivos) runCatching { m.engine.retryNow(admin.peerId) }
            }) { admin.engine.state.value.grupo(gid)?.miembrosActivos == miembrosVivos.size + 1 }
            espera("todos tienen la lista completa", 20 * 60_000, paso = {
                runCatching { admin.engine.processRetryTick() }
            }) { miembrosVivos.all { it.engine.state.value.grupo(gid)?.miembrosActivos == miembrosVivos.size + 1 } }
            metrica("grupo.formado.segundos", (System.currentTimeMillis() - tGrupo) / 1000)
            metrica("grupo.grande", miembrosVivos.all { it.storage.group(gid)?.grande == true })
            metrica("admin.bytes_enviados.altas", admin.storage.group(gid)!!.bytesEnviados - bytesAntes)

            // 4. Conectado con todos: las presentaciones entre desconocidos.
            val pares = miembrosVivos.size * (miembrosVivos.size - 1) / 2
            fun conSesion(): Int {
                var c = 0
                for (i in miembrosVivos.indices) for (j in i + 1 until miembrosVivos.size) {
                    val a = miembrosVivos[i]; val b = miembrosVivos[j]
                    val ab = a.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == b.peerId }?.tieneSesion == true
                    val ba = b.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == a.peerId }?.tieneSesion == true
                    if (ab && ba) c++
                }
                return c
            }
            val tPres = System.currentTimeMillis()
            var ultimoInforme = 0L
            val completo = espera("conectado con todos ($pares pares)", 60 * 60_000, cada = 30_000, paso = {
                if (System.currentTimeMillis() - ultimoInforme > 60_000) {
                    println(">>> presentaciones: ${conSesion()} de $pares pares con sesion   [t=${s()} s]")
                    ultimoInforme = System.currentTimeMillis()
                }
                for (e in vivos) runCatching { e.engine.processRetryTick() }
            }) { conSesion() == pares }
            metrica("presentaciones.segundos", (System.currentTimeMillis() - tPres) / 1000)
            metrica("presentaciones.pares_sin_sesion_al_plazo", pares - conSesion())
            metrica("presentaciones.completo", completo)

            // 5. Un mensaje del admin a todos.
            val tMsg = System.currentTimeMillis()
            admin.engine.sendGroupText(gid, "primero del admin")
            espera("el mensaje del admin llega a todos", 20 * 60_000, paso = {
                runCatching { admin.engine.processRetryTick() }
            }) { miembrosVivos.all { m -> mensajes(m, gid).any { it.body == "primero del admin" } } }
            metrica("mensaje.admin.segundos_hasta_todos", (System.currentTimeMillis() - tMsg) / 1000)
            espera("y confirmado a todos", 10 * 60_000) {
                mensajes(admin, gid).firstOrNull { it.body == "primero del admin" }?.entrega == (miembrosVivos.size to miembrosVivos.size)
            }
            metrica("mensaje.admin.entrega", mensajes(admin, gid).firstOrNull { it.body == "primero del admin" }?.entrega.toString())

            // 6. Un mensaje de un miembro (abanico por las sesiones presentadas).
            val autor = miembrosVivos.last()
            val tMsg2 = System.currentTimeMillis()
            autor.engine.sendGroupText(gid, "hola de ${autor.nombre}")
            val destinos = vivos.filter { it != autor }
            espera("el mensaje del miembro llega a todos", 20 * 60_000, paso = {
                runCatching { autor.engine.processRetryTick() }
            }) { destinos.all { d -> mensajes(d, gid).any { it.body == "hola de ${autor.nombre}" } } }
            metrica("mensaje.miembro.segundos_hasta_todos", (System.currentTimeMillis() - tMsg2) / 1000)
            metrica("mensaje.miembro.entrega", mensajes(autor, gid).firstOrNull { it.body == "hola de ${autor.nombre}" }?.entrega.toString())
            metrica("mensaje.miembro.huecos_en_receptores", destinos.sumOf { it.engine.state.value.grupo(gid)?.huecos ?: 0 })
            metrica("admin.bytes_enviados.total", admin.storage.group(gid)!!.bytesEnviados)
            metrica("fin.segundos", s())
        } finally {
            reloj.shutdownNow()
            for (e in todos) runCatching { e.engine.close() }
            for (e in todos) runCatching { e.tor.stop() }
        }
    }
}
