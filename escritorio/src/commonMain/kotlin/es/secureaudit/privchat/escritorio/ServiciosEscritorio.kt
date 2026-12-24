@file:OptIn(ExperimentalAtomicApi::class)

package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import kotlinx.coroutines.flow.StateFlow
import es.secureaudit.p2pmsg.transport.LoopbackTransport
import es.secureaudit.p2pmsg.transport.TransporteCerca
import es.secureaudit.p2pmsg.transport.RoutingTransport
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.p2pmsg.transport.VigilanteOnion
import es.secureaudit.p2pmsg.transport.TorTransport
import es.secureaudit.p2pmsg.transport.Transport
import es.secureaudit.privchat.chat.AbridorDocumento
import es.secureaudit.p2pmsg.escaner.OrigenesEscaner
import es.secureaudit.p2pmsg.escaner.PaginasEscaneadas
import es.secureaudit.privchat.chat.Canales
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.DummyTrafficScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import es.secureaudit.p2pmsg.comun.Cerrojo
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.abrirLecturaDesde
import es.secureaudit.p2pmsg.comun.ahoraNanos
import es.secureaudit.p2pmsg.comun.bloqueado
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private const val TAG = "Escritorio"

/**
 * El montaje del escritorio: lo que `PrivChatServices` + `PrivChatService` son
 * en la app y `ServiciosBot` en el bot (docs/diseno-multiplataforma.md §4.6).
 *
 * **Se construye con los mismos parametros que el bot**, y eso no es
 * casualidad: es la garantia de que un PC no habla distinto de un telefono. El
 * orden tampoco es gusto, es dependencia: motor antes que Tor, porque
 * `engine.start()` es quien pone a escuchar el transporte y registra el
 * manejador de invitaciones.
 *
 * Tres diferencias **decididas**, no heredadas por copia:
 *
 * 1. La semilla del onion se abre con la **clave de direccion**, como en la
 *    app, y no con la de contenido como en el bot. Asi un fichero de mudanza
 *    traido de un telefono sigue abriendo `tor_hsid.bin` y la direccion
 *    `.onion` no cambia en silencio.
 * 2. El relleno de trafico se revisa **en cada vuelta**, como en la app. El
 *    bot lo crea una sola vez dentro del arranque, asi que si Tor sube tarde
 *    se queda sin relleno para siempre; y el relleno solo sirve si ya estaba.
 * 3. Hay **vigilante del onion**, como en la app: si la autoprueba falla dos
 *    veces seguidas se reinicia Tor. El bot no lo tiene.
 *
 * Lo que **no** hay, y el motivo: buzon (no hay un Android matando el proceso,
 * y guardar algo en claro para poder arrancar sin la frase tiraria abajo la
 * premisa entera), wakelock, `specialUse`, WorkManager ni `BootReceiver`. El
 * autoarranque del sistema es un interruptor **apagado por defecto** y, aun
 * encendido, sin la frase no abre nada: solo deja el programa listo para que
 * la persona la escriba.
 */
class ServiciosEscritorio(
    private val almacen: AlmacenEscritorio,
    /** Nombre que viaja a los contactos; vacio = ninguno, como en el bot. */
    displayName: String = "",
    /** Logs internos de arti. Vacio fuera de depuracion: dicen con que repetidores se habla. */
    private val logArti: String = "",
    /** Relleno de trafico, encendido por defecto como en la app. */
    private val relleno: Boolean = true,
    /** La version de la app que hace la copia, para su manifiesto. */
    private val versionApp: String = "escritorio",
) : AutoCloseable {

    // ---------------- Copia de seguridad periodica (docs/diseno-copia-periodica.md) ----------------

    /** Hace, rota, prueba y tritura copias; la carpeta y los topes viven en `settings`. */
    val copia: es.secureaudit.privchat.copia.GestorCopia by lazy {
        es.secureaudit.privchat.copia.GestorCopia(
            almacen.storage,
            es.secureaudit.privchat.copia.FuentesCopiaDeDirectorio(
                dir, almacen.sellado, almacen.storage, { almacen.claves }, engine.peerId,
                plataforma = if (almacen.conDispositivo) "iphone" else "escritorio",
                versionApp = versionApp,
                abrirAlmacen = ::abrirAlmacenCifrado,
                ajustesJson = { preferencias.exportarJson() },
            ),
            Fichero(dir, "copia_cache"),
        )
    }

    /** La carpeta elegida, o null si no hay o ya no se puede abrir. */
    fun destinoCopia(): es.secureaudit.privchat.copia.DestinoCopia? {
        val testigo = copia.ajustes.carpeta ?: return null
        val carpeta = carpetaDeCopia(testigo) ?: return es.secureaudit.privchat.copia.DestinoCarpeta(Fichero(testigo), copia.ajustes.carpetaNombre ?: testigo)
        return es.secureaudit.privchat.copia.DestinoCarpeta(carpeta, copia.ajustes.carpetaNombre ?: testigo)
    }

    /** El tick de la copia (§4.2): el almacen esta abierto mientras la app corre. Bloquea: desde el bucle o IO. */
    fun copiaSiToca(forzar: Boolean = false): es.secureaudit.privchat.copia.ResultadoCopia? {
        val gestor = copia
        if (!gestor.ajustes.configurada) return null
        if (gestor.recordatorioToca()) {
            alRecordatorioDeCopia?.invoke(gestor.diasSinCopia())
            gestor.ajustes.recordatorioEn = es.secureaudit.p2pmsg.comun.ahoraMs() / 1000
        }
        if (!forzar && !gestor.toca()) return null
        val destino = destinoCopia() ?: return null
        // Una operacion de claves (fallo 124): la copia lee el material y los
        // ficheros cifrados, y no puede hacerlo a mitad de un cambio de PIN.
        // Si hay uno en marcha, la copia periodica lo intenta en el siguiente tick.
        return OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.COPIA) { _ -> gestor.hacer(destino, forzar = forzar) }
    }

    /** «Hace N dias que no se hace la copia»: lo pinta quien tenga ventana. */
    var alRecordatorioDeCopia: ((dias: Int) -> Unit)? = null

    /** El material de clave de este perfil tal cual, para saber si una copia se cifro con la misma clave de contenido (modo «completar»). */
    fun materialVivo(): ByteArray = es.secureaudit.p2pmsg.storage.DatabaseKey(dir, almacen.sellado).exportarMaterial()

    /** (PC) La frase de desbloqueo es lo que protege configurar la copia (§3.1): se comprueba contra el sello. */
    fun comprobarFrase(frase: CharArray): Boolean =
        runCatching { es.secureaudit.p2pmsg.storage.SelladoPassphrase.abrir(dir, frase); true }.getOrDefault(false)

    /**
     * El aviso que un canal propio publica tras el corte de una restauracion
     * (§2.5), con la fecha de la copia. En español por defecto; la ventana
     * puede poner el suyo antes de [arrancar].
     */
    var textoAvisoCanal: (fecha: String) -> String = { "Restaurado de una copia del $it; lo publicado después de esa fecha puede faltar" }

    /** AAAA-MM-DD (UTC) de un epoch en segundos, sin depender de la plataforma. */
    private fun fechaIso(segundos: Long): String {
        var z = segundos / 86_400 + 719_468
        val era = (if (z >= 0) z else z - 146_096) / 146_097
        val doe = z - era * 146_097
        val yoe = (doe - doe / 1_460 + doe / 36_524 - doe / 146_096) / 365
        val y = yoe + era * 400
        val doy = doe - (365 * yoe + yoe / 4 - yoe / 100)
        val mp = (5 * doy + 2) / 153
        val d = doy - (153 * mp + 2) / 5 + 1
        val m = if (mp < 10) mp + 3 else mp - 9
        val anio = if (m <= 2) y + 1 else y
        return "$anio-" + m.toString().padStart(2, '0') + "-" + d.toString().padStart(2, '0')
    }

    private fun cortarCanalesSiRestaurado() {
        val fase = es.secureaudit.privchat.chat.Restauracion.fase(almacen.storage) ?: return
        if (fase == es.secureaudit.privchat.chat.Restauracion.FASE_COLOCADA) return
        if (almacen.storage.getSetting(es.secureaudit.privchat.chat.Restauracion.CANALES) != null) return
        val fecha = almacen.storage.getSetting(es.secureaudit.privchat.chat.Restauracion.FECHA)?.toLongOrNull() ?: 0L
        val n = runCatching { canales.cortarTrasRestaurar(textoAvisoCanal(fechaIso(fecha))) }
            .onFailure { Registro.w(TAG, "Corte de canales tras restaurar fallido", it) }
            .getOrDefault(0)
        almacen.storage.setSetting(es.secureaudit.privchat.chat.Restauracion.CANALES, n.toString())
    }

    private val dir: Fichero get() = almacen.dir

    /**
     * «Guardar desde otras apps» (docs/diseno-diario-notas.md §5.3 B): el
     * depósito sellado, o null donde esta copia no recibe de otras apps.
     */
    val deposito: DepositoNotas? by lazy {
        carpetaDeDeposito(dir)?.let { DepositoNotas(it, Fichero(dir, DepositoNotas.TEMPORAL), almacen.storage) }
    }

    // ---------------- Mapas (docs/diseno-lugar-en-mapa.md) ----------------

    @kotlin.concurrent.Volatile
    private var monederoCreado = false

    /**
     * El monedero de Monero (docs/diseno-monedero-monero.md §16): el mismo
     * `ServicioMonedero` que en Android, con su red **solo por Tor a nodos
     * `.onion`**, dentro del proceso. Null donde no existe ([motorMonero]: las
     * copias de Apple y donde no está la biblioteca). La biblioteca no se carga
     * aquí, solo al abrirlo.
     */
    val monedero: es.secureaudit.p2pmsg.monero.ServicioMonedero? by lazy {
        val motor = motorMonero() ?: return@lazy null
        monederoCreado = true
        es.secureaudit.p2pmsg.monero.ServicioMonedero(
            engine = engine,
            storage = almacen.storage,
            almacen = es.secureaudit.p2pmsg.monero.AlmacenMonedero(Fichero(dir, es.secureaudit.p2pmsg.monero.AlmacenMonedero.CARPETA)) { almacen.claves.contentKey },
            transporte = es.secureaudit.p2pmsg.monero.TransporteMoneroTor { tor },
            io = despachadorMapas,
            motor = motor,
            nombreDe = { peer -> engine.state.value.contact(peer)?.name ?: peer.take(8) },
        )
    }

    /** Lo ya traducido y qué idiomas hay descargados (docs/diseno-traduccion-chats.md §11.1). */
    val indiceTraduccion: es.secureaudit.p2pmsg.traduccion.IndiceTraduccion by lazy {
        es.secureaudit.p2pmsg.traduccion.IndiceTraduccion(almacen.storage)
    }

    /**
     * Los paquetes de idioma: **solo por Tor** desde privchat.wiki (el GET de
     * arti, sin User-Agent), en trozos de 1 MiB comprobados contra la huella
     * que lleva la app, y cifrados en `modelos/` con la clave de contenido.
     * Nada se baja solo: solo cuando la persona lo pide.
     */
    val modelos: es.secureaudit.p2pmsg.traduccion.GestorModelos by lazy {
        es.secureaudit.p2pmsg.traduccion.GestorModelos(
            dir = Fichero(dir, es.secureaudit.p2pmsg.traduccion.GestorModelos.CARPETA),
            indice = indiceTraduccion,
            clave = { almacen.claves.contentKey },
            red = { huella, que ->
                tor.torHttpGetBytes(
                    es.secureaudit.p2pmsg.traduccion.GestorModelos.HOST, 443, true,
                    es.secureaudit.p2pmsg.traduccion.GestorModelos.ruta(huella, que), "*/*", "",
                    es.secureaudit.p2pmsg.transport.TOPE_GET, es.secureaudit.p2pmsg.traduccion.GestorModelos.PLAZO_TROZO_MS,
                )?.takeIf { it.codigo == 200 }?.cuerpo
            },
            torEnLinea = { tor.status.value is TorStatus.Online },
            despachador = despachadorMapas,
        )
    }

    /**
     * La versión nueva de PrivChat Live, descargada por Tor al volumen cifrado
     * (docs/diseno-privchat-live.md §10.5). Null fuera del live.
     */
    val actualizacionLive: ActualizacionLive? by lazy {
        if (!enPrivChatLive) return@lazy null
        val enUso = ActualizacionLive.versionEnUso() ?: return@lazy null
        ActualizacionLive(
            dir = Fichero(dir, ActualizacionLive.CARPETA),
            storage = almacen.storage,
            red = { ruta ->
                tor.torHttpGetBytes(
                    VersionNuevaPc.HOST, 443, true, ruta, "*/*", "",
                    es.secureaudit.p2pmsg.transport.TOPE_GET, ActualizacionLive.PLAZO_TROZO_MS,
                )
            },
            torEnLinea = { tor.status.value is TorStatus.Online },
            despachador = Dispatchers.IO,
            enUso = enUso,
            conVolumen = liveConVolumen,
        )
    }

    /** Traduce en el aparato; sin motor nativo, todo sale «No disponible». */
    val traductor: es.secureaudit.p2pmsg.traduccion.Traductor by lazy {
        es.secureaudit.p2pmsg.traduccion.Traductor(motorTraduccion(), modelos, despachadorMapas)
    }

    /** Transcribe notas de voz en el aparato (§9); sin motor nativo, «Transcribir» no se ofrece. */
    val transcriptor: es.secureaudit.p2pmsg.traduccion.Transcriptor by lazy {
        es.secureaudit.p2pmsg.traduccion.Transcriptor(motorVoz(), modelos, despachadorMapas, hilos = hilosDeVoz())
    }

    /** Lee en voz alta la traducción de una nota (F3, §4.3); sin motor, «Escuchar» sale «No disponible». */
    val lector: es.secureaudit.p2pmsg.traduccion.Lector by lazy {
        es.secureaudit.p2pmsg.traduccion.Lector(motorHabla(), modelos, despachadorMapas, hilos = hilosDeVoz())
    }

    /** El idioma de la interfaz (dos letras); lo pone la aplicación al arrancar. De fábrica de «Leer en». */
    var idiomaDeLaApp: () -> String = { "en" }

    /** Lo que las pantallas usan de la traducción: ajustes, chip, traducir al pulsar y lo ya traducido. */
    val traduccion: es.secureaudit.p2pmsg.traduccion.ServicioTraduccion by lazy {
        es.secureaudit.p2pmsg.traduccion.ServicioTraduccion(almacen.storage, indiceTraduccion, modelos, traductor, transcriptor, lector) { idiomaDeLaApp() }
    }

    /**
     * Las teselas: importadas o en línea **solo por Tor** (el GET de arti, la
     * única puerta), cifradas en `mapas/` con la clave de contenido. Nada se
     * pide al recibir un lugar: solo cuando el visor lo pinta.
     */
    val mapas: es.secureaudit.p2pmsg.mapa.GestorMapas by lazy {
        es.secureaudit.p2pmsg.mapa.GestorMapas(
            dirMapas = Fichero(dir, "mapas"),
            storage = almacen.storage,
            clave = { almacen.claves.contentKey },
            red = { p, ruta, ua ->
                tor.torHttpGetBytes(p.host, p.puerto, p.tls, ruta, es.secureaudit.p2pmsg.mapa.GestorMapas.ACCEPT, ua, es.secureaudit.p2pmsg.transport.TOPE_GET, es.secureaudit.p2pmsg.mapa.GestorMapas.PLAZO_MS)
                    ?.let { es.secureaudit.p2pmsg.mapa.DescargadorTeselas.Respuesta(it.codigo, it.cuerpo) }
            },
            torEnLinea = { tor.status.value is TorStatus.Online },
            decodifica = ::decodificaTesela,
            userAgent = es.secureaudit.p2pmsg.mapa.GestorMapas.userAgentDe(versionDeLaApp()),
            despachador = despachadorMapas,
        ).also { g -> runCatching { g.comprobarCoherencia() }.onFailure { Registro.w(TAG, "Mapas: coherencia", it) } }
    }

    /** Abre un MBTiles en claro y de solo lectura para importarlo (§7.1). */
    fun abrirMbtilesParaImportar(ruta: String): es.secureaudit.p2pmsg.storage.Almacen = abrirMbtiles(ruta)

    /**
     * true mientras este aparato esta parado por una mudanza: ni envia ni
     * recibe por ningun camino (docs/diseno-mudanza-identidad.md §5; O89 de
     * docs/diseno-apariencia.md). Va **antes que todo lo que enciende red**
     * a proposito: la barrera de «En persona» y la de la malla lo leen, y
     * leido antes de inicializarse diria `false`.
     *
     * Es la barrera unica: lo que arranca Tor ([arrancar], [arrancarTorAMano],
     * el vigilante), el tick, la malla ([GestorMalla.bloqueada]), «En
     * persona», las invitaciones cercanas y el Buzon ([MedioConBarrera], por
     * debajo de todos ellos) lo miran aqui, y no cada pantalla.
     */
    @Volatile
    var paradoPorMudanza: Boolean = mudanzaExportadaEn() != null
        private set

    val tor: TorTransport = TorTransport(
        stateDir = Fichero(dir, "tor_state"),
        cacheDir = Fichero(dir, "tor_cache"),
        onionKeyVault = Fichero(dir, "tor_hsid.bin"),
        contentKey = almacen.claveDireccion(),
        logFilter = logArti,
        // Una funcion y no un valor: se lee en cada arranque, asi que cambiar
        // los puentes y reiniciar entra por los nuevos (fallo 71).
        bridges = { Puentes.leer(almacen.storage) },
        ptBinary = Puentes.binarioTransportes(),
        // Lo que «Aplicar» dejo apuntado: tirar guardianes y cache de
        // directorio. Aqui y no al pulsar, porque aqui no hay ningun arti vivo
        // que los reescriba (fallo 71, §6 de implementacion.md).
        antesDeArrancar = { Puentes.limpiarSiSePidio(almacen.dir, almacen.storage) },
    )

    /**
     * El mismo bus local que la app, con Tor detras. Sirve para el «peer de
     * prueba» y para las pruebas de la casa sin red; no cambia el cable.
     */
    /**
     * «En persona» (docs/diseno-sin-internet.md): el transporte cercano, debajo
     * del mismo sobre. En un ordenador solo hay red local (la misma wifi o el
     * punto de acceso de un teléfono); el medio se enciende con el primer
     * contacto y se apaga con el último.
     */
    // Cada medio va envuelto en la barrera de la mudanza ([MedioConBarrera]):
    // asi la cumple todo lo que enciende la radio cercana, venga de donde venga
    // (el servicio, el Buzon o una pantalla que llame a `cerca` directamente).
    val cerca: TransporteCerca = TransporteCerca(almacen.identity.peerId).also { t ->
        mediosCercanos().forEach { m -> t.anadirMedio(MedioConBarrera(m) { paradoPorMudanza }) }
    }
    /** La malla LoRa (docs/diseno-meshtastic.md): el último recurso, detrás de Tor. */
    private val transporteMalla = es.secureaudit.privchat.malla.TransporteMalla(almacen.identity.peerId)
    val transporte: Transport = RoutingTransport(LoopbackTransport("loopback://${almacen.identity.peerId}"), tor, cerca, transporteMalla)

    val engine: ChatEngine = ChatEngine(
        identity = almacen.identity,
        prekeys = almacen.prekeys,
        storage = almacen.storage,
        transport = transporte,
        displayName = displayName,
        attachmentsDir = Fichero(dir, "attachments"),
        contentKey = almacen.contentKey,
    ).also { motor ->
        // El primer sobre de un contacto nuevo pudo llegar por el enlace de la
        // invitación (docs/diseno-sin-internet.md §6.4): en cuanto se sabe su
        // dirección, ese enlace responde por ella.
        motor.onContactoNuevo = { peerId, inviteId ->
            if (inviteId != null) almacen.storage.getOnionAddress(peerId)?.let { cerca.reasignarInvitacion(inviteId, it) }
        }
        // Lo que me entregue el Buzón de un contacto entra como un paquete (docs/diseno-buzon.md §5).
        es.secureaudit.privchat.buzon.Buzon.depositante(motor, cerca)
    }

    /** La malla LoRa vista desde Ajustes: el interruptor, el nodo (USB, TCP o Bluetooth) y lo que se le propone. */
    val malla: GestorMalla = GestorMalla(almacen.storage, engine, transporteMalla).also {
        // Parado por una mudanza: ni conectar al nodo ni buscar nodos, tampoco a mano (O89).
        it.bloqueada = { paradoPorMudanza }
    }

    /** Mi Buzón (docs/diseno-buzon.md): el escritorio también puede ser su dueño. */
    val buzon: es.secureaudit.privchat.buzon.ClienteBuzon =
        es.secureaudit.privchat.buzon.ClienteBuzon(almacen.storage, engine, cerca).also {
            // Fase 4 de la malla: fuera de casa y sin internet, el Buzón por radio.
            it.porRadio = { transporteMalla.encendido && transporteMalla.nodoPuedeEmitir }
            it.torEnLinea = { tor.status.value is TorStatus.Online }
            it.arrancar()
        }

    /** Enciende «En persona» con un contacto durante [minutos]. False si aún no se conocen sus claves. */
    fun encenderEnPersona(peerId: String, direccion: String?, minutos: Int): Boolean {
        // Parado por una mudanza: tampoco de cerca (docs/diseno-mudanza-identidad.md §5).
        if (paradoPorMudanza) return false
        val dir = direccion ?: return false
        if (engine.clavesCercaCon(peerId) == null) return false
        // Las claves se piden cada vez: la semilla del par se renueva (§6.5 del diseño).
        cerca.activarContacto(peerId, dir, { engine.clavesCercaCon(peerId) }, es.secureaudit.p2pmsg.comun.ahoraMs() + minutos * 60_000L)
        return true
    }

    fun apagarEnPersona(direccion: String) = cerca.desactivarContacto(direccion)

    /** Mientras se muestra un QR compacto, quien lo escanee a tiro puede pedir el resto por el enlace (§6.4). */
    fun mostrandoInvitacion(inviteId: String) {
        if (paradoPorMudanza) return
        cerca.anunciarInvitacion(inviteId, es.secureaudit.p2pmsg.comun.ahoraMs() + 10 * 60_000L)
    }

    /** Acabo de escanear o pegar un QR compacto: si el que lo muestra está cerca, el resto llega por el enlace. */
    fun invitacionEscaneada(peerId: String) {
        if (paradoPorMudanza) return
        engine.invitacionPendienteDe(peerId)?.let { (id, direccion) ->
            cerca.buscarInvitacion(id, direccion, es.secureaudit.p2pmsg.comun.ahoraMs() + 10 * 60_000L)
        }
    }

    val canales: Canales = Canales(Fichero(dir, "canales"), almacen.storage, tor, almacen.contentKey).also {
        tor.manejadorCanales = it::servir
    }

    /**
     * Los ajustes que se recuerdan entre arranques (hoy, el tema). Van dentro
     * del almacén cifrado; ver [Preferencias] para por qué y no en un fichero
     * suelto del sistema.
     */
    val preferencias: Preferencias = Preferencias(almacen.storage)

    // ---------------- Llamadas (docs/diseno-videollamadas.md §15) ----------------

    /**
     * Micro y altavoz de esta plataforma para una llamada; los pone la app
     * (en el PC, `MediosLlamadaJvm`). Sin ellos no se ofrece llamar.
     */
    /**
     * Subtítulos en las llamadas (F5 de la traducción, docs/diseno-traduccion-chats.md §10): solo donde se ha
     * medido que caben sin cortar la voz. Lo pone la app al arrancar; apagado, la llamada no los ofrece.
     */
    @kotlin.concurrent.Volatile
    var subtitulosEnLlamadas: Boolean = false

    @kotlin.concurrent.Volatile
    var mediosLlamada: (() -> es.secureaudit.privchat.llamada.MediosLlamada)? = null
        set(valor) {
            field = valor
            engine.anunciaLlamadas = preferencias.recibirLlamadas && valor != null
        }

    /** Cámara y pantalla de vídeo de esta plataforma (§15.7); null = solo voz. */
    @kotlin.concurrent.Volatile
    var mediosVideo: (() -> es.secureaudit.privchat.llamada.MediosVideo)? = null

    /**
     * Cámara y pantallas de una **sala** (docs/diseno-llamadas-grupo-y-directos.md §7); null = este
     * aparato no tiene vídeo (el snap): entra en las salas solo con voz y nadie le manda ninguno.
     */
    @kotlin.concurrent.Volatile
    var mediosVideoSala: (() -> es.secureaudit.privchat.llamada.MediosVideoSala)? = null

    /** Una sola cosa con micro o altavoz a la vez: una llamada 1:1 o una sala (docs/diseno-llamadas-grupo-y-directos.md §6.6). */
    private val turnoDeVoz = es.secureaudit.privchat.llamada.TurnoDeVoz()

    /** Las llamadas 1:1: señalización por el motor, transporte por arti. */
    val llamadas: es.secureaudit.privchat.llamada.GestorLlamadas =
        es.secureaudit.privchat.llamada.GestorLlamadas(
            senal = es.secureaudit.privchat.llamada.SenalizacionMotor(engine),
            transporte = tor,
            medios = { mediosLlamada?.invoke() ?: error("esta plataforma no tiene medios de llamada") },
            distorsionDe = { peer -> runCatching { almacen.storage.listContacts().firstOrNull { it.peerId == peer }?.vozDistorsionada == true }.getOrDefault(false) },
            aceptoLlamadas = { peer -> engine.aceptoLlamadasDe(peer) },
            mediosVideo = { mediosVideo?.invoke() },
            videoDisponible = { mediosVideo != null },
            turno = turnoDeVoz,
            motorSubtitulos = { if (subtitulosEnLlamadas) es.secureaudit.p2pmsg.traduccion.MotorSubtitulosDeServicio(traduccion, rapido = true) else null },
        ).also { g ->
            engine.alLlamada = g::alRecibir
            engine.anunciaLlamadas = preferencias.recibirLlamadas && mediosLlamada != null
            // Se reintenta en el siguiente arranque si la base no se puede tocar ahora.
            runCatching { engine.migrarLlamadasPorChat(preferencias.recibirLlamadasAntes) }
        }

    /**
     * Las llamadas de grupo (docs/diseno-llamadas-grupo-y-directos.md §5): una
     * sala en malla, con los mismos medios y el mismo transporte que una
     * llamada 1:1 y su mismo turno.
     */
    val salas: es.secureaudit.privchat.llamada.GestorSala =
        es.secureaudit.privchat.llamada.GestorSala(
            senal = es.secureaudit.privchat.llamada.SenalizacionSalaMotor(engine),
            transporte = tor,
            medios = { mediosLlamada?.invoke() ?: error("esta plataforma no tiene medios de llamada") },
            turno = turnoDeVoz,
            mediosVideo = { mediosVideoSala?.invoke() },
            videoDisponible = { mediosVideoSala != null },
        ).also { g ->
            engine.alSala = g::alRecibir
            engine.salaConGente = g::conGente
        }

    /**
     * El directo de canal por segmentos (docs/diseno-llamadas-grupo-y-directos.md
     * §9): el micro y el altavoz de las llamadas y su mismo turno. Lo guardado
     * vive en `directos/`, aparte de `canales/`: no lleva la capa del PIN, no
     * entra en la copia ni en la mudanza, y se borra con todo lo demás.
     */
    val directosCanal: es.secureaudit.privchat.chat.DirectosCanal =
        es.secureaudit.privchat.chat.DirectosCanal(
            canales = canales,
            dir = Fichero(dir, "directos"),
            tor = tor,
            medios = { mediosLlamada?.invoke() },
            turno = turnoDeVoz,
            // El vídeo del directo (§9.9): la cámara y la pantalla de las salas. Sin ellas (el snap), solo voz.
            mediosVideo = { mediosVideoSala?.invoke() },
            // Los subtítulos de lo que miro (F4 de la traducción): con el mismo servicio de las notas de voz, sin guardar nada.
            motorSubtitulos = { es.secureaudit.p2pmsg.traduccion.MotorSubtitulosDeServicio(traduccion) },
        ).also { canales.directos = it }

    /** Enciende o apaga todas las llamadas de este aparato; los contactos activados lo saben al momento. */
    fun recibirLlamadas(si: Boolean) {
        preferencias.recibirLlamadas = si
        engine.ponerLlamadasGeneral(si && mediosLlamada != null)
    }

    /** Mi huella de verificación, la que se compara en persona. */
    fun miHuella(): String = almacen.identity.publicBundle().fingerprint()

    // ---------------- El PIN del telefono (docs/diseno-apple.md, B2) ----------------
    // El trabajo lo hace `AlmacenEscritorio` (asi se prueba sin Tor) con el
    // molde del fallo 124; aqui se le da la pausa de los escritores del motor
    // y se avisa, en el punto de no retorno, a las piezas vivas que saben
    // cambiar de clave de contenido. A Tor no: su semilla va con la clave de
    // direccion, que no depende del PIN.

    /** true si la clave maestra la custodia el aparato (iPhone) y no una frase (PC). */
    val conDispositivo: Boolean get() = almacen.conDispositivo

    fun pinActivo(): Boolean = almacen.material().pinEnabled()

    fun claveMaestraEnHardware(): Boolean = conDispositivo && claveMaestraDelAparatoEnHardware()

    /**
     * Activa el PIN, todo o nada. Bloquea (Argon2id + recifrado): desde IO.
     * Lanza `OperacionDeClaves.OperacionEnCurso` si ya hay un cambio de
     * claves en marcha, y nada cambia.
     */
    fun ponerPin(pin: String) {
        almacen.ponerPin(pin, pararEscritores = ::pausaDelMotor, alConmutar = ::avisarClaveDeContenido)
    }

    /** true si [pin] es el PIN actual. Bloquea medio segundo: desde IO. */
    fun comprobarPin(pin: String): Boolean = almacen.comprobarPin(pin)

    /** Quita el PIN (quien llama ya lo ha comprobado con [comprobarPin]). Se lleva el de panico. */
    fun quitarPin() {
        almacen.quitarPin(pararEscritores = ::pausaDelMotor, alConmutar = ::avisarClaveDeContenido)
    }

    /** Lo que hay en marcha (poner el PIN, quitarlo, copia…) y su avance, para la interfaz. */
    val estadoClaves: StateFlow<OperacionDeClaves.EnCurso?> get() = OperacionDeClaves.estado

    /**
     * La puerta de ficheros del motor: ningun adjunto se escribe a medias con
     * la clave vieja mientras se conmuta. Si hay transferencias en marcha se
     * espera a que acaben, y la interfaz lo dice («transferencias:N»).
     */
    private fun pausaDelMotor(bloque: () -> Unit) {
        engine.conFicherosParados(alEsperar = { n -> OperacionDeClaves.anotar("transferencias:$n") }) { bloque() }
    }

    fun hayPinDePanico(): Boolean = almacen.material().hasPanicPin()

    /**
     * true si [pin] es el PIN de pánico: para el bloqueo en caliente
     * (docs/diseno-panico-y-voz.md §3.6, hallazgo 1), que hasta ahora solo lo
     * miraba el camino frío de `Pin.kt`. Bloquea medio segundo (Argon2id): desde IO.
     */
    fun esPinDePanico(pin: String): Boolean = almacen.material().isPanicPin(pin)

    /**
     * Distinto del PIN normal: lo comprueba quien llama, que es quien lo
     * conoce. Bloquea: desde IO. Una operacion de claves: reescribe el
     * material, y no puede cruzarse con un cambio de PIN.
     */
    fun ponerPinDePanico(pin: String) {
        OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.PIN_PANICO) { _ -> almacen.material().setPanicPin(pin) }
    }

    fun quitarPinDePanico() {
        OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.PIN_PANICO) { _ -> almacen.material().clearPanicPin() }
    }

    private fun avisarClaveDeContenido(nueva: ByteArray) {
        engine.actualizarContentKey(nueva)
        canales.actualizarContentKey(nueva)
    }

    /** La carpeta del perfil, para poder decir en voz alta qué se va a borrar. */
    val carpeta: Fichero get() = dir

    init {
        // Los archivos de varios GB se envian por trozos y hay que poder volver
        // a abrir el original despues de que el proceso muera
        // (docs/diseno-archivos-gb.md §2.2). En Android eso obliga a pedir un
        // permiso persistente sobre un URI; aqui el «origen» es la ruta del
        // fichero, que no caduca. Se abre en **solo lectura** y se salta a
        // `desde` sin leer lo anterior.
        // Envuelto por el escáner de documentos (docs/diseno-escaner-pdf.md):
        // un PDF que se genera al vuelo se manda con un origen `escaner:` que
        // solo existe mientras dura el envío.
        engine.abridorDocumento = OrigenesEscaner.envolver(
            AbridorDocumento { origen, desde ->
                runCatching {
                    val f = Fichero(origen)
                    if (!f.isFile()) return@runCatching null
                    f.abrirLecturaDesde(desde)
                }.getOrNull()
            },
        )
        // Lo que dejara un escaneo interrumpido: cifrado con una clave que ya
        // no existe, pero no tiene por qué quedarse.
        runCatching { PaginasEscaneadas.limpiarRestos(carpetaEscaner) }
    }

    /** Donde viven, cifradas, las páginas de un escaneo en curso. */
    val carpetaEscaner: Fichero get() = Fichero(dir, "escaner")

    private val ambito = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var rellenador: DummyTrafficScheduler? = null
    private var hiloTor: Job? = null
    private var bucle: Job? = null

    @Volatile
    var torListo = false
        private set

    /**
     * Decir que Tor ha dejado de estar listo, para que al volver a estarlo el
     * bucle de mantenimiento republique lo que cuelga del handle: los servicios
     * onion de los canales propios. Lo usa «Aplicar» de los puentes, que hace
     * `stop()` + `start()` y crea un handle nuevo.
     */
    fun marcarTorNoListo() {
        torListo = false
    }

    /** Una sola autoprueba a la vez: ver [probarCircuito]. */
    private val candadoAutoprueba = Cerrojo()

    /**
     * La autoprueba del circuito onion, **de una en una**.
     *
     * `TorTransport.selfTest` guarda un solo nonce: si dos pruebas se cruzan,
     * la segunda pisa el de la primera y la primera no puede acertar aunque el
     * circuito vaya bien. Visto el 16-09 en un Kali: la comprobacion del dialogo
     * de puentes seguia en marcha y «Probar el circuito onion» se quedo en
     * «Probando…» hasta agotar su plazo. Por aqui pasan las tres que hay: el
     * vigilante, el dialogo de puentes y el boton de Ajustes.
     */
    fun probarCircuito(): Boolean = bloqueado(candadoAutoprueba) { tor.selfTest() }

    /** Para que el vigilante no lance dos reinicios a la vez. */
    private val reiniciando = AtomicBoolean(false)

    /** Lo ultimo que se supo de Tor, para que la ventana lo pinte sin adivinar. */
    val estadoTor get() = tor.status

    /** Si la ultima autoprueba volvio: lo unico que demuestra que este nodo es alcanzable (fallo 80). */
    val torAlcanzable get() = tor.alcanzable

    /**
     * Los ajustes del almacen. La ventana los necesita para los puentes, que
     * son lo unico que se configura antes de que Tor exista. **Todo lo demas
     * pasa por el motor**: esto no es una puerta de atras a la base.
     */
    val ajustes: es.secureaudit.p2pmsg.storage.SecureStorage get() = almacen.storage

    /**
     * El borrador de cada chat (docs/implementacion.md §4.125, preparado en
     * la 2.22.1 de Android y pendiente de la proxima version del escritorio y
     * del iPhone): el mismo [es.secureaudit.privchat.chat.EstadoChats] de
     * Android, en la base cifrada, que no viaja en la copia.
     */
    val estadoChats: es.secureaudit.privchat.chat.EstadoChats by lazy {
        es.secureaudit.privchat.chat.EstadoChats(almacen.storage).also { e ->
            runCatching { e.refresh() }
            engine.onEstadoChatCambia = { runCatching { e.refresh() } }
        }
    }

    /**
     * Arranca. Tor va en su hilo porque el bootstrap bloquea decenas de
     * segundos --y con una red que lo bloquea, para siempre (§8.36)--, y la
     * ventana no puede quedarse esperando a eso.
     */
    fun arrancar() {
        arrancado = true
        // `engine.start()` y `canales.refresh()` **leen la base**, y a esto se
        // le llama desde el gesto de abrir el almacen, o sea desde el hilo que
        // pinta. Va aparte, como Tor: la ventana no puede quedarse en blanco
        // mientras se lee una conversacion larga.
        hiloTor = ambito.launch {
            runCatching { engine.start() }.onFailure { Registro.e(TAG, "El motor no arranco", it) }
            // El depósito de «Guardar desde otras apps»: la carpeta, de acuerdo con lo que dice la base.
            runCatching { Fichero(dir, DepositoNotas.TEMPORAL).borrarRecursivo(); deposito?.asegurar() }
                .onFailure { Registro.w(TAG, "Depósito no preparado", it) }
            // El monedero: el motor sabe desde ya si lo anuncia y quién atiende un PAGO.
            runCatching { monedero }.onFailure { Registro.w(TAG, "Monedero no preparado", it) }
            // Restaurado de una copia: los canales propios cortan (§2.5), una vez.
            runCatching { cortarCanalesSiRestaurado() }.onFailure { Registro.w(TAG, "Restauracion de canales fallida", it) }
            runCatching { canales.refresh() }.onFailure { Registro.w(TAG, "Los canales no refrescaron", it) }
            // Exportada una mudanza (docs/diseno-mudanza-identidad.md §5): este
            // aparato no vuelve a la red solo, como Android no vuelve a
            // levantar su servicio. Se lee y se escribe, pero ni envia ni recibe.
            if (paradoPorMudanza) {
                Registro.i(TAG, "Hay una mudanza exportada: sin red hasta «Seguir usando este aparato»")
                return@launch
            }
            arrancarTor()
        }
        if (!paradoPorMudanza) bucle = ambito.launch { mantenimiento() }
    }

    // ---------------- La mudanza (docs/diseno-mudanza-identidad.md; O40) ----------------
    //
    // Lo que en Android son `PrivChatService.stop` + `setServiceWanted(false)`
    // y `Preferences.ultimaExportacion`: al exportar, este aparato SE PARA.
    // Si siguiera, su ratchet avanzaria y el fichero se quedaria viejo: el
    // aparato nuevo importaria un estado anterior al del contacto y ninguno
    // de los dos lados podria descifrar al otro (§5 del diseño).

    /** true desde que se llamo a [arrancar]: solo entonces [seguirTrasMudanza] vuelve a encender la red. */
    @Volatile
    private var arrancado = false

    /**
     * Quien sella identidad, prekeys y material en este aparato (la frase en
     * un PC, el Llavero en un iPhone). La mudanza le quita esa capa al
     * exportar (`MudanzaPc.kt` de la ventana), como Android le quita la del
     * Keystore; lo de dentro sigue envuelto con la clave de contenido. Es lo
     * mismo que ya usa la copia periodica ([copia]).
     */
    val sellado: es.secureaudit.p2pmsg.storage.Sellado get() = almacen.sellado

    /** Epoch en segundos de la ultima mudanza exportada desde aqui, o null si no la hay (o se siguio aqui). */
    fun mudanzaExportadaEn(): Long? =
        runCatching { almacen.storage.getSetting(AJUSTE_MUDANZA) }.getOrNull()?.toLongOrNull()?.takeIf { it > 0 }

    // [paradoPorMudanza] esta arriba, antes de `tor`: ver alli por que.

    /**
     * Deja de enviar y de recibir por todos los caminos: el tick (reintentos,
     * relleno, Buzon, malla), Tor, «En persona» y la malla. Se llama ANTES de
     * copiar la base, no despues como en Android: asi ningun ratchet avanza
     * entre la instantanea y la parada. No se recuerda hasta
     * [marcarMudanzaExportada]; si la exportacion falla, [seguirTrasMudanza].
     */
    fun pararParaMudanza() {
        paradoPorMudanza = true
        torListo = false
        bucle?.cancel()
        bucle = null
        rellenador?.stop()
        rellenador = null
        runCatching { malla.parar() }
        runCatching { cerca.parar() }
        runCatching { tor.stop() }.onFailure { Registro.w(TAG, "Tor no paro limpio", it) }
        Registro.i(TAG, "Mudanza: este aparato deja de enviar y de recibir")
    }

    /** La mudanza ya esta escrita: se recuerda, y el siguiente arranque tampoco enciende la red. */
    fun marcarMudanzaExportada(segundos: Long) {
        almacen.storage.setSetting(AJUSTE_MUDANZA, segundos.toString())
    }

    /**
     * «Seguir usando este teléfono», o la exportacion fallo: se olvida la marca
     * y vuelve la red. El fichero que se hizo deja de servir, y la tarjeta lo
     * dice antes. Bloquea poco (escribe un ajuste): desde IO.
     */
    fun seguirTrasMudanza() {
        almacen.storage.setSetting(AJUSTE_MUDANZA, "0")
        if (!paradoPorMudanza) return
        // Lo que se pidio a «En persona» mientras estaba parado dejo el modo
        // «activo» sin ningun medio encendido (la barrera los rechazo): se
        // vacia, para que lo siguiente que se encienda encienda de verdad. El
        // Buzon vuelve solo desde el tick.
        runCatching { cerca.parar() }
        paradoPorMudanza = false
        if (!arrancado) return
        Registro.i(TAG, "Se sigue en este aparato tras la mudanza: vuelve la red")
        hiloTor = ambito.launch { arrancarTor() }
        bucle = ambito.launch { mantenimiento() }
    }

    /**
     * Reinicia Tor fuera del hilo de mantenimiento, y **sin solaparse consigo
     * mismo**: si el anterior sigue intentandolo, no se lanza otro.
     */
    private fun reiniciarTorAparte(deCero: Boolean = false) {
        if (paradoPorMudanza) return
        if (reiniciando.exchange(true)) return
        ambito.launch {
            try {
                runCatching { tor.stop() }
                // De cero = sin guardianes ni cache de directorio, la ultima
                // escala del vigilante (fallo 80). Se pide aqui y lo hace el
                // arranque, que es cuando no hay un arti vivo reescribiendolos.
                if (deCero) tor.pedirArranqueDeCero()
                val estado = runCatching { tor.start() }.getOrNull()
                if (estado is TorStatus.Online) alPonerseEnLinea()
            } finally {
                reiniciando.store(false)
            }
        }
    }

    /**
     * Arrancar Tor desde fuera del servicio: el «Aplicar» de los puentes
     * (`aplicarConPlazo` de PantallaPuentes.kt), que antes llamaba a
     * `tor.start()` directamente y asi saltaba la parada de la mudanza (O89).
     * Parado: no arranca y devuelve `Stopped`. Si la mudanza se exporta
     * mientras arranca, [pararParaMudanza] lo para y aqui se vuelve a parar
     * por si acaso. Bloquea todo el bootstrap: desde un hilo de fondo.
     */
    fun arrancarTorAMano(): TorStatus {
        if (paradoPorMudanza) {
            Registro.i(TAG, "Parado por una mudanza: Tor no se arranca")
            return TorStatus.Stopped
        }
        val estado = tor.start()
        if (paradoPorMudanza) {
            runCatching { tor.stop() }
            return TorStatus.Stopped
        }
        return estado
    }

    private fun arrancarTor() {
        if (paradoPorMudanza) return
        val estado = try {
            tor.start()
        } catch (e: Throwable) {
            Registro.e(TAG, "arti no pudo arrancar", e)
            return
        }
        // Un fallo, como aviso: la ventana ya no enseña el motivo técnico (lo
        // escribe `:nucleo` en español y para el registro), asi que tiene que
        // quedar aqui.
        if (estado is TorStatus.Failed) {
            Registro.w(TAG, "Tor tras el arranque: ${resumen(estado)}")
        } else {
            Registro.i(TAG, "Tor tras el arranque: ${resumen(estado)}")
        }
        if (estado is TorStatus.Online) alPonerseEnLinea()
    }

    private fun alPonerseEnLinea() {
        // Un arranque que ya estaba en vuelo cuando se exporto la mudanza: se apaga y nada sale.
        if (paradoPorMudanza) {
            runCatching { tor.stop() }
            return
        }
        torListo = true
        // La primera autoprueba, ya y aparte: «Online» sale de la cache y no
        // demuestra nada (fallo 80). Hasta que vuelva, la ventana dice
        // «publicado, comprobando» y no «alcanzable».
        // Repetida mientras no vuelva: al reabrir enseguida, la primera recibe
        // el descriptor del arranque anterior y falla (PrimeraAutoprueba).
        ambito.launch {
            runCatching {
                es.secureaudit.p2pmsg.transport.PrimeraAutoprueba.hastaQueVuelva(
                    sigue = { torListo && !paradoPorMudanza },
                ) { probarCircuito() }
            }
        }
        runCatching { engine.retryEverythingNow() }.onFailure { Registro.w(TAG, "Reintento inicial fallido", it) }
        runCatching { canales.arrancarServicios() }.onFailure { Registro.w(TAG, "Arranque de canales fallido", it) }
        runCatching { canales.sondearTodos(soloFondo = false) }.onFailure { Registro.w(TAG, "Sondeo inicial fallido", it) }
    }

    /**
     * El tick de 30 s de la app, sin Android. Ademas del mantenimiento hace
     * dos cosas que el bot no hace:
     *
     * - **revisar el relleno en cada vuelta**, para que encenderlo o que Tor
     *   suba tarde no deje al nodo sin el;
     * - **vigilar el onion**: la autoprueba cada 20 min y, a la segunda falla
     *   seguida, reiniciar Tor. Un PC que se suspende y despierta pierde los
     *   circuitos igual que un movil que cambia de red.
     */
    private suspend fun mantenimiento() {
        var ultimaAutoprueba = ahoraNanos()
        // La escalera del vigilante (fallo 80): dos fallidas seguidas,
        // reinicio (que ya rehabilita guardianes); dos mas tras el reinicio,
        // arranque de cero.
        val vigilante = VigilanteOnion()
        var anterior = ahoraNanos()
        while (currentCoroutineContext().isActive) {
            try {
                delay(TICK_MILLIS)
            } catch (e: CancellationException) {
                return
            }
            // Parado por una mudanza (lo cancela [pararParaMudanza]; esto es por si
            // la vuelta ya habia salido del `delay`).
            if (paradoPorMudanza) return
            try {
                // Un salto de reloj mucho mayor que el tick es que el PC estuvo
                // suspendido: al volver, lo mismo que hace la app cuando vuelve
                // la red, que es reintentar todo.
                val ahora = ahoraNanos()
                val saltoMs = (ahora - anterior) / 1_000_000
                anterior = ahora
                if (saltoMs > TICK_MILLIS * 3 && torListo) {
                    Registro.i(TAG, "El equipo estuvo suspendido ${saltoMs / 1000} s: al dia otra vez")
                    runCatching { engine.retryEverythingNow() }
                }

                engine.processRetryTick()
                engine.purgeEphemeral()
                canales.purgeEphemeral()
                // La copia de seguridad periodica (docs/diseno-copia-periodica.md §4.2).
                runCatching { copiaSiToca() }.onFailure { Registro.w(TAG, "Copia periodica fallida", it) }
                // «En persona»: caducan los plazos y se cierran los enlaces mudos.
                runCatching { cerca.mantenimiento() }
                // La malla LoRa: pedir lo que falta, olvidar lo viejo y volver al nodo si se perdió.
                runCatching { malla.mantenimiento() }
                // Mi Buzón (docs/diseno-buzon.md §4): en casa, «En persona» con él sin
                // encenderlo a mano, y una sincronización de vez en cuando.
                if (buzon.buzon() != null) runCatching {
                    buzon.mantener(es.secureaudit.p2pmsg.comun.ahoraMs() + es.secureaudit.privchat.buzon.ClienteBuzon.MANTENER_MS)
                    buzon.sincronizarSiToca()
                }
                canales.sondearTodos(soloFondo = true)

                // El relleno se lee **en cada vuelta**, no al construir: si
                // no, apagarlo o encenderlo desde Ajustes no tendria efecto
                // hasta reabrir el programa. Y se puede PARAR, que era la otra
                // mitad que faltaba: antes solo se sabia crearlo.
                val quiereRelleno = relleno && runCatching { preferencias.relleno }.getOrDefault(true)
                if (quiereRelleno && torListo && !paradoPorMudanza && rellenador == null) {
                    rellenador = DummyTrafficScheduler(engine).also { it.start(ambito) }
                } else if (!quiereRelleno && rellenador != null) {
                    rellenador?.stop()
                    rellenador = null
                }
                if (!torListo && tor.status.value is TorStatus.Online) alPonerseEnLinea()

                if (torListo && (ahora - ultimaAutoprueba) / 1_000_000 >= VIGILANTE_MILLIS) {
                    // La autoprueba sale a la red y puede tardar; lo que tarde
                    // NO es tiempo suspendido. Sin esto, una autoprueba lenta
                    // hacia creer en la vuelta siguiente que el equipo habia
                    // estado dormido y disparaba un reintento de todo.
                    ultimaAutoprueba = ahora
                    val ok = runCatching { probarCircuito() }.getOrDefault(false)
                    anterior = ahoraNanos()
                    val accion = vigilante.tras(ok)
                    if (!ok) {
                        Registro.w(TAG, "El servicio onion no responde (${vigilante.fallos} seguidas)")
                        // Una puede ser un circuito con mala suerte; dos no.
                        if (accion != VigilanteOnion.Accion.NADA) {
                            val deCero = accion == VigilanteOnion.Accion.REINICIAR_DE_CERO
                            Registro.w(
                                TAG,
                                if (deCero) "Reiniciando Tor DE CERO: el reinicio anterior no devolvio la autoprueba"
                                else "Reiniciando Tor para volver a publicar el servicio onion",
                            )
                            torListo = false
                            // **En su propio hilo, no en este.** `start()`
                            // bloquea hasta que el bootstrap termina, y con una
                            // red que censura Tor eso puede ser *nunca*
                            // (§8.36): hacerlo aqui dejaria sin tick a la cola
                            // de reintentos, al relleno y a los canales, o sea
                            // dejaria de funcionar todo lo demas por intentar
                            // arreglar una cosa.
                            reiniciarTorAparte(deCero)
                        }
                    }
                }
            } catch (e: Exception) {
                Registro.w(TAG, "Fallo en el tick de mantenimiento", e)
            }
        }
    }

    /** Parada ordenada, en el mismo orden que el bot: dejar de escuchar, motor, Tor. */
    override fun close() {
        // El monedero primero: guarda su caché y suelta wallet2 antes de que Tor y
        // el motor se vayan (si nunca se creó, no se crea para cerrarlo).
        if (monederoCreado) runCatching { runBlocking { monedero?.cerrar() } }
        bucle?.cancel()
        rellenador?.stop()
        // Un directo de canal en marcha se cierra diciéndolo (su registro de fin), con Tor todavía arriba.
        runCatching { directosCanal.cerrar() }
        runCatching { malla.parar() }
        runCatching { cerca.parar() }
        ambito.cancel()
        runCatching { tor.stop() }.onFailure { Registro.w(TAG, "Tor no paro limpio", it) }
        runCatching { engine.close() }.onFailure { Registro.w(TAG, "El motor no cerro limpio", it) }
        runCatching { almacen.close() }
        runBlocking { withTimeoutOrNull(2_000) { hiloTor?.join() } }
    }

    private fun resumen(estado: TorStatus): String = when (estado) {
        is TorStatus.Online -> "en linea"
        is TorStatus.Bootstrapping -> "arrancando"
        is TorStatus.Stopped -> "parado"
        is TorStatus.Unavailable -> "sin biblioteca nativa"
        is TorStatus.Failed -> "fallo: ${estado.reason}"
    }

    companion object {
        /**
         * El ajuste (en la base cifrada) con la fecha de la ultima mudanza
         * exportada, en segundos; "0" o ausente = no hay. Es lo que en Android
         * guarda `Preferences.marcarExportacion`. Quien importa una mudanza lo
         * pone a "0": si la base llego con el (se exporto dos veces), el
         * aparato nuevo no tiene por que nacer parado.
         */
        const val AJUSTE_MUDANZA = "mudanza_exportada_en"

        /**
         * 30 s, como el servicio de la app. No es un numero redondo elegido a
         * ojo: es el primer escalon del backoff de la cola de reintentos.
         */
        const val TICK_MILLIS = 30_000L

        /**
         * 20 min entre autopruebas del onion, como la app: el descriptor se
         * republica cada ~2 h, asi que hay seis oportunidades de enterarse
         * antes de que caduque.
         */
        const val VIGILANTE_MILLIS = 20 * 60 * 1000L
    }
}

/**
 * Un medio de «En persona» (red local o Bluetooth) que **no se enciende**
 * mientras [parado] diga que si (O89 de docs/diseno-apariencia.md): el
 * aparato esta parado por una mudanza. La barrera va aqui, debajo de
 * `TransporteCerca`, y no en cada llamada, porque son muchas las que lo
 * encienden: «En persona» con un contacto, mostrar o escanear una
 * invitacion, el Buzon (emparejarlo, mantenerlo) y lo que una pantalla pida
 * a `cerca` directamente. Todas pasan por `activar` de cada medio.
 *
 * Rechazar es lanzar: `TransporteCerca.activarMedio` lo apunta como medio
 * fallido y no lo enciende. Apagar ([desactivar]) siempre se deja pasar.
 */
internal class MedioConBarrera(
    private val medio: es.secureaudit.p2pmsg.transport.MedioCerca,
    private val parado: () -> Boolean,
) : es.secureaudit.p2pmsg.transport.MedioCerca {
    override val nombre: String get() = medio.nombre

    override fun activar(
        anuncios: () -> List<ByteArray>,
        alVer: (sello: ByteArray, abrir: () -> es.secureaudit.p2pmsg.transport.CanalCerca?) -> Unit,
        alEntrante: (es.secureaudit.p2pmsg.transport.CanalCerca) -> Unit,
    ) {
        if (parado()) throw IllegalStateException("Parado por una mudanza: el medio ${medio.nombre} no se enciende")
        medio.activar(anuncios, alVer, alEntrante)
    }

    override fun desactivar() = medio.desactivar()
}
