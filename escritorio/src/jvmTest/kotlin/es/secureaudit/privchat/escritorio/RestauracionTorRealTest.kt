package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.crypto.PrekeyBundle
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.storage.AlmacenJdbc
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.privchat.chat.Canales
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.Restauracion
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.DestinoCarpeta
import es.secureaudit.privchat.copia.FuentesCopiaDeDirectorio
import es.secureaudit.privchat.copia.GestorCopia
import es.secureaudit.privchat.copia.Restaurador
import es.secureaudit.privchat.copia.ResultadoCopia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * La prueba de verdad de la copia periodica (docs/diseno-copia-periodica.md
 * §10, «Tor real, tres aparatos y una copia de dias»), con tres nodos y tres
 * Tor **reales** en este proceso, como `MedicionGruposTorTest`:
 *
 *  - **Ana**, con un perfil de escritorio de verdad en disco (frase, sello,
 *    `GestorCopia` sobre `FuentesCopiaDeDirectorio`): hace la copia, se
 *    **borra** y se restaura desde ella con otra frase.
 *  - **Bruno**: Ana lo añadio con su invitacion (Ana guarda su bundle).
 *  - **Carla**: añadio a Ana con la de Ana (Carla guarda el de Ana).
 *  Grupo de los tres y un canal propio de Ana con Bruno suscrito.
 *
 * Se mide con el reloj, desde «Tor en linea» en la Ana restaurada: (a) hasta
 * que Bruno tiene sesion nueva y sus dos mensajes pendientes llegan; (b)
 * hasta que Carla ve el aviso; (c) desde que Carla pulsa hasta dos sentidos;
 * (d) grupo conectado; (e) canal: Bruno ve «clave caducada» y vuelve con la
 * invitacion nueva. Los numeros salen como `>>> METRICA`.
 *
 * Se pide con `PRIVCHAT_RESTAURACION_TOR=1` (tarda minutos y sale a la red).
 * Con `PRIVCHAT_RESTAURACION_PUENTES=1` los tres van por los puentes
 * incorporados (obfs4 con el lyrebird de la app): en esta maquina el antivirus
 * intercepta el TLS y la conexion directa no pasa del primer canal («Peer cert
 * did not authenticate TLS cert», M-3 de la auditoria); obfs4 no es TLS en el
 * cable y no se puede interceptar asi.
 */
class RestauracionTorRealTest {

    private val porPuentes = System.getenv("PRIVCHAT_RESTAURACION_PUENTES") == "1"
    private val puentes: () -> String = { if (porPuentes) incorporadosPlataforma() else "" }
    private val lyrebird: String get() = if (porPuentes) binarioTransportesPlataforma() else ""
    private val logArti: String = System.getenv("PRIVCHAT_TOR_LOG").orEmpty()

    private class Extremo(val nombre: String, val engine: ChatEngine, val tor: TorTransport, val storage: SecureStorage, val canales: Canales) {
        val peerId: String get() = engine.peerId
    }

    private val raiz: File = Files.createTempDirectory("restauracion-tor").toFile()
    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = LinkedHashMap<String, Any>()
    private fun metrica(clave: String, valor: Any) {
        metricas[clave] = valor
        println(">>> METRICA $clave = $valor   [t=${s()} s]")
    }

    private fun extremo(nombre: String): Extremo {
        val identity = IdentityKeyPair.generate()
        val storage = SecureStorage(AlmacenJdbc.abrir(File(raiz, "$nombre.db").absolutePath, "clave-de-prueba".toCharArray()))
        val tor = TorTransport(
            stateDir = File(raiz, "${nombre}_tor_state"),
            cacheDir = File(raiz, "${nombre}_tor_cache"),
            onionKeyVault = File(raiz, "${nombre}_hsid.bin"),
            contentKey = ByteArray(32) { 3 },
            bridges = puentes,
            ptBinary = lyrebird,
            logFilter = logArti,
        )
        val engine = ChatEngine(
            identity = identity, prekeys = PrekeyBundle.generate(identity), storage = storage, transport = tor,
            displayName = nombre, attachmentsDir = File(raiz, "att_$nombre"), contentKey = ByteArray(32) { 1 },
        ).also { it.start() }
        val canales = Canales(File(raiz, "canales_$nombre"), storage, tor, ByteArray(32) { 1 })
        // Como la app, el PC y el bot: el onion de un canal contesta con su gestor.
        tor.manejadorCanales = canales::servir
        return Extremo(nombre, engine, tor, storage, canales)
    }

    /** Ana: un perfil de escritorio de verdad, para que la copia salga del mismo sitio que en la app. */
    private class Ana(val dir: File, val almacen: AlmacenEscritorio, puentes: () -> String, lyrebird: String, logArti: String = System.getenv("PRIVCHAT_TOR_LOG").orEmpty()) {
        val tor = TorTransport(
            stateDir = File(dir, "tor_state"),
            cacheDir = File(dir, "tor_cache"),
            onionKeyVault = File(dir, "tor_hsid.bin"),
            contentKey = almacen.claveDireccion(),
            bridges = puentes,
            ptBinary = lyrebird,
            logFilter = logArti,
        )
        val engine = ChatEngine(
            identity = almacen.identity, prekeys = almacen.prekeys, storage = almacen.storage, transport = tor,
            displayName = "Ana", attachmentsDir = File(dir, "attachments"), contentKey = almacen.contentKey,
        ).also { it.start() }
        val canales = Canales(File(dir, "canales"), almacen.storage, tor, almacen.contentKey).also { tor.manejadorCanales = it::servir }
        val copia = GestorCopia(
            almacen.storage,
            FuentesCopiaDeDirectorio(dir, almacen.sellado, almacen.storage, { almacen.claves }, engine.peerId, "escritorio", "prueba", ::abrirAlmacenCifrado),
            File(dir, "copia_cache"),
        )
        val peerId: String get() = engine.peerId
        fun cerrar() {
            runCatching { engine.close() }
            runCatching { tor.stop() }
            runCatching { almacen.close() }
        }
    }

    private fun espera(que: String, ms: Long, cada: Long = 5_000, paso: () -> Unit = {}, condicion: () -> Boolean): Long {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < ms) {
            if (condicion()) {
                val seg = (System.currentTimeMillis() - inicio) / 1000
                println(">>> OK en $seg s: $que   [t=${s()} s]")
                return seg
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                paso()
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(1_000)
        }
        println(">>> TIEMPO AGOTADO (${ms / 1000} s): $que   [t=${s()} s]")
        return -1
    }

    private fun cuerpos(e: ChatEngine, chat: String) = e.state.value.messages(chat).map { it.body }
    private fun contacto(e: ChatEngine, peer: String) = e.state.value.contacts.first { it.peerId == peer }

    @Test
    fun unaCopiaDeDiasSeRestauraPorTorRealYSeMideCuantoTardaCadaContacto() {
        assumeTrue("solo con PRIVCHAT_RESTAURACION_TOR=1", System.getenv("PRIVCHAT_RESTAURACION_TOR") == "1")
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        es.secureaudit.p2pmsg.Registro.sumidero = es.secureaudit.p2pmsg.SumideroConsola(es.secureaudit.p2pmsg.Registro.Nivel.INFO)
        val MIN = 60_000L

        val dirAna = File(raiz, "ana")
        val fraseAna = "una frase larga de prueba para ana".toCharArray()
        var ana = Ana(dirAna, AlmacenEscritorio.estrenar(dirAna, fraseAna), puentes, lyrebird)
        metrica("via", if (porPuentes) "puentes incorporados obfs4" else "directa")
        val bruno = extremo("bruno")
        val carla = extremo("carla")
        val todos = { listOf(ana.engine, bruno.engine, carla.engine) }
        val reloj = Executors.newSingleThreadScheduledExecutor { r -> Thread(r, "restauracion-tick").apply { isDaemon = true } }
        reloj.scheduleAtFixedRate({ for (e in todos()) runCatching { e.processRetryTick() } }, 30, 30, TimeUnit.SECONDS)
        try {
            // 1. Tor, los tres a la vez.
            val arranques = Executors.newFixedThreadPool(3)
            val tiempos = java.util.concurrent.ConcurrentHashMap<String, Long>()
            for ((nombre, tor) in listOf("ana" to ana.tor, "bruno" to bruno.tor, "carla" to carla.tor)) {
                arranques.submit {
                    val ti = System.currentTimeMillis()
                    if (tor.start() is TorStatus.Online) tiempos[nombre] = (System.currentTimeMillis() - ti) / 1000
                }
            }
            arranques.shutdown()
            arranques.awaitTermination(20, TimeUnit.MINUTES)
            metrica("tor.arrancados", tiempos)
            assertEquals("los tres Tor en linea", 3, tiempos.size)
            val onionAnaAntes = ana.tor.myAddress()
            metrica("ana.onion", onionAnaAntes.take(16) + "…")

            // 2. Emparejar: Ana añade a Bruno (guarda SU bundle); Carla añade a Ana (guarda el de Ana).
            ana.engine.addContactFromInvitation(bruno.engine.createInvitation("ana"), "Bruno")
            ana.engine.sendText(bruno.peerId, "hola bruno")
            carla.engine.addContactFromInvitation(ana.engine.createInvitation("carla"), "Ana")
            carla.engine.sendText(ana.peerId, "hola ana")
            espera("Bruno y Ana reciben los saludos", 15 * MIN, paso = {
                runCatching { ana.engine.retryNow(bruno.peerId) }; runCatching { carla.engine.retryNow(ana.peerId) }
            }) { cuerpos(bruno.engine, ana.peerId).contains("hola bruno") && cuerpos(ana.engine, carla.peerId).contains("hola ana") }
            bruno.engine.sendText(ana.peerId, "hola a ti, ana")
            ana.engine.sendText(carla.peerId, "hola a ti, carla")
            espera("respuestas", 15 * MIN, paso = {
                runCatching { bruno.engine.retryNow(ana.peerId) }; runCatching { ana.engine.retryNow(carla.peerId) }
            }) { cuerpos(ana.engine, bruno.peerId).contains("hola a ti, ana") && cuerpos(carla.engine, ana.peerId).contains("hola a ti, carla") }
            assertTrue(ana.engine.puedoRehacerSesion(bruno.peerId))
            assertFalse(ana.engine.puedoRehacerSesion(carla.peerId))

            // 3. El grupo de los tres y el canal de Ana con Bruno suscrito.
            val gid = ana.engine.createGroup("Los tres", listOf(bruno.peerId, carla.peerId))
            espera("Bruno y Carla ven la invitacion", 15 * MIN, paso = { runCatching { ana.engine.processRetryTick() } }) {
                bruno.engine.state.value.grupo(gid)?.pendienteAceptar == true && carla.engine.state.value.grupo(gid)?.pendienteAceptar == true
            }
            bruno.engine.acceptGroupInvitation(gid)
            carla.engine.acceptGroupInvitation(gid)
            espera("el grupo tiene a los tres activos en Ana", 15 * MIN, paso = {
                runCatching { bruno.engine.retryNow(ana.peerId) }; runCatching { carla.engine.retryNow(ana.peerId) }
            }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == 3 }
            espera("Bruno y Carla tienen la lista", 15 * MIN, paso = { runCatching { ana.engine.processRetryTick() } }) {
                bruno.engine.state.value.grupo(gid)?.miembrosActivos == 3 && carla.engine.state.value.grupo(gid)?.miembrosActivos == 3
            }
            val canalId = ana.canales.crearCanal("Boletin de Ana", "prueba")
            ana.canales.arrancarServicios()
            espera("el canal tiene onion", 5 * MIN) { ana.canales.invitacionDe(canalId) != null }
            ana.canales.publicar(canalId, "uno")
            bruno.canales.suscribirse(Canal.encodeInvitacion(ana.canales.invitacionDe(canalId)!!))
            espera("Bruno lee el canal", 10 * MIN, paso = { runCatching { bruno.canales.sondear(canalId) } }) {
                bruno.canales.state.value.suscrito(canalId)?.posts?.any { it.texto == "uno" } == true
            }

            // 4. Dia 0: la copia.
            val carpetaCopias = File(raiz, "pendrive").also { it.mkdirs() }
            val (frase, privada) = es.secureaudit.p2pmsg.storage.Copia.generar(es.secureaudit.p2pmsg.storage.Copia.ParametrosKdf(16 * 1024, 2, 2))
            ana.copia.ajustes.publica = privada.publica
            privada.borrar()
            ana.copia.ajustes.carpeta = carpetaCopias.absolutePath
            ana.copia.ajustes.carpetaNombre = "pendrive"
            val tCopia = System.currentTimeMillis()
            val hecha = ana.copia.hacer(DestinoCarpeta(carpetaCopias), forzar = true)
            assertTrue("la copia se hizo: $hecha", hecha is ResultadoCopia.Hecha)
            hecha as ResultadoCopia.Hecha
            metrica("copia.bytes", hecha.bytes)
            metrica("copia.ms", System.currentTimeMillis() - tCopia)

            // 5. Dias 1-3: todos siguen hablando (pasos DH), el canal publica mas.
            for (i in 1..2) {
                ana.engine.sendText(bruno.peerId, "despues $i de ana")
                espera("Bruno recibe despues $i", 10 * MIN, paso = { runCatching { ana.engine.retryNow(bruno.peerId) } }) { cuerpos(bruno.engine, ana.peerId).contains("despues $i de ana") }
                bruno.engine.sendText(ana.peerId, "despues $i de bruno")
                espera("Ana recibe despues $i", 10 * MIN, paso = { runCatching { bruno.engine.retryNow(ana.peerId) } }) { cuerpos(ana.engine, bruno.peerId).contains("despues $i de bruno") }
                carla.engine.sendText(ana.peerId, "despues $i de carla")
                espera("Ana recibe de Carla $i", 10 * MIN, paso = { runCatching { carla.engine.retryNow(ana.peerId) } }) { cuerpos(ana.engine, carla.peerId).contains("despues $i de carla") }
                ana.engine.sendText(carla.peerId, "despues $i de ana a carla")
                espera("Carla recibe $i", 10 * MIN, paso = { runCatching { ana.engine.retryNow(carla.peerId) } }) { cuerpos(carla.engine, ana.peerId).contains("despues $i de ana a carla") }
            }
            ana.canales.publicar(canalId, "dos, despues de la copia")
            espera("Bruno lee dos", 10 * MIN, paso = { runCatching { bruno.canales.sondear(canalId) } }) {
                bruno.canales.state.value.suscrito(canalId)?.posts?.any { it.texto.startsWith("dos") } == true
            }

            // 6. Dia 3: Ana pierde el telefono (se BORRA). Bruno le deja dos mensajes que ella no contesta.
            ana.cerrar()
            AlmacenEscritorio.destruir(dirAna)
            dirAna.deleteRecursively()
            Thread.sleep(2_000)
            bruno.engine.sendText(ana.peerId, "pendiente 1 de bruno")
            bruno.engine.sendText(ana.peerId, "pendiente 2 de bruno")
            Thread.sleep(5_000)

            // 7. Se restaura la copia del dia 0 en un aparato limpio (otra frase de desbloqueo).
            val fraseNueva = "otra frase larga para la ana restaurada".toCharArray()
            val fichero = File(carpetaCopias, hecha.nombre)
            val temporal = File(raiz, "copia_tmp")
            val tRest = System.currentTimeMillis()
            val manifiesto = fichero.inputStream().use { Restaurador.extraer(it, frase, temporal) }
            val sellado = SelladoPassphrase.crear(dirAna, fraseNueva, SelladoPassphrase.MEMORIA_KIB_ESCRITORIO, SelladoPassphrase.ITERACIONES_ESCRITORIO)
            ColocadorDeDirectorio.colocar(dirAna, temporal, manifiesto, sellado, null, ::abrirAlmacenCifrado)
            Restaurador.triturar(temporal)
            ana = Ana(dirAna, AlmacenEscritorio.abrir(dirAna, fraseNueva), puentes, lyrebird)
            metrica("restaurar.colocar.ms", System.currentTimeMillis() - tRest)
            assertTrue(ana.engine.estaEnCuarentena(bruno.peerId) && ana.engine.estaEnCuarentena(carla.peerId))
            assertEquals(Restauracion.FASE_LOCAL, Restauracion.fase(ana.almacen.storage))
            // Lo de la copia esta; lo de despues, no.
            assertTrue(cuerpos(ana.engine, bruno.peerId).contains("hola a ti, ana"))
            assertFalse(cuerpos(ana.engine, bruno.peerId).contains("despues 1 de bruno"))
            // Los canales propios cortan (lo que hace ServiciosEscritorio al arrancar).
            assertEquals(1, ana.canales.cortarTrasRestaurar("Restaurado de una copia; lo publicado después puede faltar"))

            // Mientras Tor arranca, nada sale: la regla central.
            val enviadosAntes = ana.engine.state.value.messages(carla.peerId).size
            ana.engine.sendText(carla.peerId, "esto espera a que carla rehaga")
            assertEquals(1, ana.almacen.storage.textosDiferidos(carla.peerId).size)

            val tTor = System.currentTimeMillis()
            val estado = ana.tor.start()
            assertTrue("Tor de la Ana restaurada en linea: $estado", estado is TorStatus.Online)
            metrica("restaurar.tor.segundos", (System.currentTimeMillis() - tTor) / 1000)
            // La direccion solo se conoce con Tor arrancado: la misma semilla, la misma onion.
            assertEquals("misma direccion onion", onionAnaAntes, ana.tor.myAddress())
            metrica("restaurar.misma_onion", true)
            val t = System.currentTimeMillis()
            ana.canales.arrancarServicios()
            ana.engine.retryEverythingNow()
            bruno.engine.retryEverythingNow()

            // (a) Bruno: sesion rehecha sola y sus dos pendientes llegan.
            val a1 = espera("(a) la cuarentena con Bruno se levanta", 15 * MIN) { !ana.engine.estaEnCuarentena(bruno.peerId) }
            val a2 = espera("(a) los dos pendientes de Bruno llegan recifrados", 15 * MIN, paso = { runCatching { bruno.engine.retryNow(ana.peerId) } }) {
                cuerpos(ana.engine, bruno.peerId).containsAll(listOf("pendiente 1 de bruno", "pendiente 2 de bruno"))
            }
            metrica("a.bruno.sesion_rehecha.segundos_desde_tor", a1)
            metrica("a.bruno.pendientes_llegan.segundos_desde_tor", a1 + a2)
            ana.engine.sendText(bruno.peerId, "vuelta, bruno")
            espera("dos sentidos con Bruno", 10 * MIN, paso = { runCatching { ana.engine.retryNow(bruno.peerId) } }) { cuerpos(bruno.engine, ana.peerId).contains("vuelta, bruno") }

            // (b) Carla: el toque; ve el boton.
            espera("(b) Carla ve el aviso", 15 * MIN) { contacto(carla.engine, ana.peerId).sesionRota }
            metrica("b.carla.ve_el_aviso.segundos", (System.currentTimeMillis() - t) / 1000)
            assertTrue(contacto(carla.engine, ana.peerId).puedoRehacerSesion)
            assertTrue("Ana sigue sin cifrar hacia Carla", ana.engine.estaEnCuarentena(carla.peerId))
            assertEquals(1, ana.almacen.storage.textosDiferidos(carla.peerId).size)
            assertTrue(enviadosAntes >= 0)

            // (c) Carla pulsa: dos sentidos.
            val tC = System.currentTimeMillis()
            assertTrue(carla.engine.rehacerSesion(ana.peerId))
            // 2.22.0: el apreton de rehacerSesion se reintenta con RetryPolicy.
            // El paso es el tick normal de la cola (el que corre el servicio),
            // no un «Ahora»: asi se mide el calendario de verdad, 30 s, 1 min…
            val c1 = espera("(c) la cuarentena con Carla se levanta", 15 * MIN, paso = { runCatching { carla.engine.processRetryTick() } }) { !ana.engine.estaEnCuarentena(carla.peerId) }
            metrica("c.carla.cuarentena_levantada.segundos_tras_pulsar", c1)
            espera("(c) el texto que esperaba llega a Carla", 15 * MIN, paso = { runCatching { ana.engine.retryNow(carla.peerId) } }) { cuerpos(carla.engine, ana.peerId).contains("esto espera a que carla rehaga") }
            carla.engine.sendText(ana.peerId, "te leo otra vez")
            espera("(c) y Ana lee a Carla", 15 * MIN, paso = { runCatching { carla.engine.retryNow(ana.peerId) } }) { cuerpos(ana.engine, carla.peerId).contains("te leo otra vez") }
            metrica("c.carla.dos_sentidos_tras_pulsar.segundos", (System.currentTimeMillis() - tC) / 1000)

            // (d) Grupo: conectado con los dos.
            espera("(d) grupo conectado con 2 de 2", 10 * MIN) { ana.engine.state.value.grupo(gid)?.conectados == 2 }
            metrica("d.grupo.conectados", "${ana.engine.state.value.grupo(gid)?.conectados} de 2 en ${(System.currentTimeMillis() - t) / 1000} s")
            ana.engine.sendGroupText(gid, "ya estoy de vuelta")
            espera("(d) el grupo recibe el mensaje", 15 * MIN, paso = { runCatching { ana.engine.processRetryTick() } }) {
                cuerpos(bruno.engine, gid).contains("ya estoy de vuelta") && cuerpos(carla.engine, gid).contains("ya estoy de vuelta")
            }
            metrica("d.grupo.mensaje_a_los_dos.segundos", (System.currentTimeMillis() - t) / 1000)

            // (e) Canal: Bruno ve «clave caducada» y vuelve con la invitacion nueva.
            val tE = System.currentTimeMillis()
            espera("(e) Bruno ve clave caducada", 10 * MIN, paso = { runCatching { bruno.canales.sondear(canalId) } }) {
                bruno.canales.state.value.suscrito(canalId)?.claveCaducada == true
            }
            metrica("e.canal.clave_caducada.segundos", (System.currentTimeMillis() - tE) / 1000)
            bruno.canales.suscribirse(Canal.encodeInvitacion(ana.canales.invitacionDe(canalId)!!))
            ana.canales.publicar(canalId, "tres, tras restaurar")
            espera("(e) Bruno lee el aviso y lo nuevo con la invitacion nueva", 10 * MIN, paso = { runCatching { bruno.canales.sondear(canalId) } }) {
                bruno.canales.state.value.suscrito(canalId)?.posts?.any { it.texto.startsWith("tres") } == true
            }
            val textos = bruno.canales.state.value.suscrito(canalId)!!.posts.map { it.texto }
            metrica("e.canal.bruno_lee", textos)
            assertTrue(textos.any { it.startsWith("Restaurado de una copia") })

            espera("la tarjeta dice que la red termino", 2 * MIN) { ana.engine.state.value.restauracion?.redHecha == true }
            metrica("tarjeta", ana.engine.state.value.restauracion.toString())
            println(">>> RESUMEN " + metricas.entries.joinToString(" | ") { "${it.key}=${it.value}" })
        } finally {
            reloj.shutdownNow()
            runCatching { ana.cerrar() }
            for (e in listOf(bruno, carla)) {
                runCatching { e.engine.close() }
                runCatching { e.tor.stop() }
            }
            raiz.deleteRecursively()
        }
    }
}
