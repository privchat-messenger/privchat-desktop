package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.malla.ClienteMalla
import es.secureaudit.privchat.malla.ClienteMeshCore
import es.secureaudit.privchat.malla.RadioMalla
import es.secureaudit.privchat.malla.Meshtastic
import es.secureaudit.privchat.malla.TransporteMalla
import es.secureaudit.privchat.malla.TuboMalla
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile

/**
 * La malla LoRa en el escritorio y el iPhone (docs/diseno-meshtastic.md §7,
 * §8, §11): lo mismo que `Malla` en Android, con el nodo detrás de lo que
 * cada plataforma sabe abrir ([abrirTuboMalla]): un puerto USB o `host:4403`
 * en el PC, Bluetooth en el iPhone ([buscarNodosMalla]).
 *
 * Lo que se guarda (almacén cifrado): el interruptor y la dirección del nodo.
 * El resto se lee del nodo al conectar. El interruptor manda sobre la
 * **emisión** ([TransporteMalla.encendido]); la conexión se mantiene mientras
 * esté encendido o la sección de Ajustes esté a la vista.
 */
class GestorMalla(
    private val storage: SecureStorage,
    private val engine: ChatEngine,
    val transporte: TransporteMalla,
) {
    enum class Conexion { SIN_NODO, DESCONECTADO, CONECTANDO, CONECTADO, LISTO }

    class NodoVisto(val direccion: String, val nombre: String)

    /**
     * Por qué se perdió el nodo, como **tipo** y no como frase (§4.125): la
     * pantalla lo dice en su idioma. El detalle (el puerto, lo que contó el
     * Bluetooth del iPhone) va al registro, que es donde sirve.
     */
    enum class Fallo { NO_SE_ABRE, NO_CONTESTA, SE_CAYO }

    data class Estado(
        val encendido: Boolean = false,
        val nodo: String? = null,
        val nombreNodo: String? = null,
        val conexion: Conexion = Conexion.SIN_NODO,
        val buscando: Boolean = false,
        val encontrados: List<NodoVisto> = emptyList(),
        val fallo: Fallo? = null,
        /** Sube con cada cambio en el nodo (batería, nombre…) para que la pantalla se repinte. */
        val cambio: Int = 0,
    )

    private val _estado = MutableStateFlow(Estado())
    val estado: StateFlow<Estado> = _estado.asStateFlow()

    @Volatile private var tubo: TuboMalla? = null
    @Volatile private var conectando = false
    private var conectandoDesdeMs = 0L
    private var ultimoIntentoMs = 0L

    /** Mientras la sección de la malla está a la vista se mantiene la conexión aunque el interruptor esté apagado. */
    @Volatile var pantallaAbierta: Boolean = false

    /**
     * true = no se conecta al nodo ni se buscan nodos, ni desde el tick ni a
     * mano: el aparato está parado por una mudanza (O89 de
     * docs/diseno-apariencia.md). Lo pone `ServiciosEscritorio`, que es quien
     * lo sabe; los ajustes (interruptor, nodo) se siguen guardando.
     */
    @Volatile var bloqueada: () -> Boolean = { false }

    /** Las mallas propias (docs/diseno-meshtastic.md §21): crear, usar la de un contacto, quitar. */
    val propias = es.secureaudit.privchat.malla.MallasPropias(storage) { transporte.radio }

    init {
        val encendido = runCatching { storage.getSetting(AJUSTE_ENCENDIDO) }.getOrNull() == "1"
        val nodo = runCatching { storage.getSetting(AJUSTE_NODO) }.getOrNull()?.takeIf { it.isNotBlank() }
        val nombre = runCatching { storage.getSetting(AJUSTE_NOMBRE) }.getOrNull()
        transporte.encendido = encendido
        transporte.contactos = {
            engine.state.value.contacts.mapNotNull { c ->
                val dir = c.address ?: return@mapNotNull null
                TransporteMalla.Contacto(c.peerId, dir, { engine.clavesMallaCon(c.peerId) }, canal = propias.canalDe(c.peerId))
            }
        }
        // Por radio solo con los contactos marcados; se marcan solos al oírlos (fallo 105).
        transporte.soloCon = { porRadioCon(it) }
        transporte.alContactoOido = { if (!porRadioCon(it)) ponerPorRadioCon(it, true) }
        // Oírle por el canal de su malla propia es saber que la ha aceptado (§21.5).
        transporte.alOidoEnCanal = { peerId, canal -> runCatching { propias.anotarOido(peerId, canal) } }
        _estado.value = Estado(encendido = encendido, nodo = nodo, nombreNodo = nombre, conexion = if (nodo == null) Conexion.SIN_NODO else Conexion.DESCONECTADO)
    }

    fun arrancar() = mantenimiento()

    /** Si a [peerId] se le envía por radio (fallo 105). Apagado de fábrica; se enciende solo al oírle. */
    fun porRadioCon(peerId: String): Boolean = runCatching { storage.getSetting(AJUSTE_CON + peerId) }.getOrNull() == "1"

    fun ponerPorRadioCon(peerId: String, si: Boolean) {
        runCatching { storage.setSetting(AJUSTE_CON + peerId, if (si) "1" else "0") }
        _estado.update { it.copy(cambio = it.cambio + 1) }
    }


    /** Un contacto que va por una malla propia y lo que se sabe de él en ella (si ya la usa, si no contesta por ella). */
    class ContactoEnPropia(val peerId: String, val nombre: String, val uso: es.secureaudit.privchat.malla.MallasPropias.Uso)

    /** Una malla propia para la pantalla: su índice en el nodo, la malla y los contactos que van por ella. */
    class PropiaEnPantalla(val indice: Int, val malla: es.secureaudit.privchat.malla.MallaPropia, val contactos: List<ContactoEnPropia>)

    /** Las mallas propias guardadas, con quién va por cada una y si ya la usa (diseño §21.5). */
    fun mallasPropias(): List<PropiaEnPantalla> {
        val contactos = engine.state.value.contacts.filter { it.address != null }
        val ahora = ahoraMs()
        return runCatching { propias.listar() }.getOrDefault(emptyList()).map { p ->
            PropiaEnPantalla(p.indice, p.malla, contactos.filter { propias.canalAsignado(it.peerId) == p.indice }.map {
                ContactoEnPropia(it.peerId, it.nombreVisible ?: it.name, propias.uso(it.peerId, transporte, ahora) ?: es.secureaudit.privchat.malla.MallasPropias.Uso.SIN_NOTICIAS)
            })
        }
    }

    /** La malla propia por la que va [peerId], con lo que se sabe de él en ella; null si va por la de todos. */
    fun mallaPropiaCon(peerId: String): Pair<PropiaEnPantalla, ContactoEnPropia>? {
        val p = runCatching { propias.propiaDe(peerId) }.getOrNull() ?: return null
        val propia = mallasPropias().firstOrNull { it.indice == p.indice } ?: return null
        val c = propia.contactos.firstOrNull { it.peerId == peerId } ?: return null
        return propia to c
    }

    /**
     * Deja de usar con [peerId] su malla propia: vuelve a la de todos. Si
     * nadie más iba por ella (o es aparte), se quita también del nodo.
     */
    fun dejarMallaPropia(peerId: String, alHecho: (Boolean) -> Unit) {
        val p = runCatching { propias.propiaDe(peerId) }.getOrNull() ?: return
        val otros = engine.state.value.contacts.any { it.peerId != peerId && it.address != null && propias.canalAsignado(it.peerId) == p.indice }
        if (p.malla.aparte || !otros) {
            quitarMallaPropia(p.indice, alHecho)
        } else {
            runCatching { propias.asignar(peerId, 0) }
            _estado.update { it.copy(cambio = it.cambio + 1) }
            alHecho(true)
        }
    }

    /** Quita la malla propia [indice] del nodo y del almacén; sus contactos vuelven a la malla de todos. */
    fun quitarMallaPropia(indice: Int, alHecho: (Boolean) -> Unit) {
        propias.quitarConNodo(indice) { enNodo -> alHecho(enNodo); _estado.update { it.copy(cambio = it.cambio + 1) } }
        _estado.update { it.copy(cambio = it.cambio + 1) }
    }

    /** Los contactos con dirección, para la lista de la pantalla: (peerId, nombre). */
    fun contactosParaRadio(): List<Pair<String, String>> =
        engine.state.value.contacts.filter { it.address != null }.map { it.peerId to (it.nombreVisible ?: it.name) }

    fun encender(si: Boolean) {
        runCatching { storage.setSetting(AJUSTE_ENCENDIDO, if (si) "1" else "0") }
        transporte.encendido = si
        _estado.update { it.copy(encendido = si) }
        if (si) mantenimiento() else if (!pantallaAbierta) desconectar()
    }

    fun emparejar(nodo: NodoVisto) {
        runCatching { storage.setSetting(AJUSTE_NODO, nodo.direccion); storage.setSetting(AJUSTE_NOMBRE, nodo.nombre) }
        desconectar()
        _estado.update { it.copy(nodo = nodo.direccion, nombreNodo = nodo.nombre, conexion = Conexion.DESCONECTADO, fallo = null, encontrados = emptyList()) }
        ultimoIntentoMs = 0
        conectar()
    }

    fun olvidar() {
        desconectar()
        runCatching { storage.setSetting(AJUSTE_NODO, ""); storage.setSetting(AJUSTE_NOMBRE, "") }
        _estado.update { it.copy(nodo = null, nombreNodo = null, conexion = Conexion.SIN_NODO, fallo = null) }
    }

    /** Busca nodos (puertos USB en el PC, nodos Bluetooth en el iPhone). */
    fun buscar(segundos: Int = 12) {
        if (bloqueada()) return
        if (_estado.value.buscando) return
        _estado.update { it.copy(buscando = true, encontrados = emptyList(), fallo = null) }
        buscarNodosMalla(
            segundos,
            alVisto = { direccion, nombre ->
                _estado.update { e -> if (e.encontrados.any { it.direccion == direccion }) e else e.copy(encontrados = e.encontrados + NodoVisto(direccion, nombre)) }
            },
            alFin = { _estado.update { it.copy(buscando = false) } },
        )
    }

    fun conectar() {
        if (bloqueada()) return
        val direccion = _estado.value.nodo ?: return
        if (conectando || tubo?.activo == true) return
        conectando = true
        conectandoDesdeMs = ahoraMs()
        ultimoIntentoMs = conectandoDesdeMs
        _estado.update { it.copy(conexion = Conexion.CONECTANDO, fallo = null) }
        // En el PC el tubo (serie o TCP) está listo en el acto y `alListo` llega
        // ANTES de que esta función siga; en el iPhone llega después. El cliente
        // se crea en el primero de los dos sitios que lo necesite.
        val caja = arrayOfNulls<RadioMalla>(1)
        // El cliente de la red del nodo: Meshtastic o MeshCore (lo sabe el tubo al abrirse).
        fun clienteDe(t: TuboMalla): RadioMalla = caja[0] ?: RadioMalla.para(t).also { caja[0] = it }
        val t = abrirTuboMalla(
            direccion,
            alMensaje = { caja[0]?.recibir(it) },
            alListo = { abierto ->
                val cliente = clienteDe(abierto)
                conectando = false
                _estado.update { it.copy(conexion = Conexion.CONECTADO, fallo = null) }
                cliente.alListo = {
                    _estado.update { it.copy(conexion = Conexion.LISTO, cambio = it.cambio + 1) }
                    // Un nodo MeshCore no trae las mallas propias de otro nodo: se le ponen (§21).
                    if (cliente.red == RadioMalla.Red.MESHCORE) propias.reponerEnNodo()
                }
                cliente.alCambio = { _estado.update { it.copy(cambio = it.cambio + 1) } }
                transporte.conectar(cliente)
                cliente.arrancar()
                Registro.i(TAG, "Nodo $direccion conectado; se pide su configuración")
            },
            alCaida = { motivo ->
                conectando = false
                Registro.w(TAG, "Se perdió el nodo: $motivo")
                if (tubo?.activo != true) {
                    _estado.update { it.copy(conexion = if (it.nodo == null) Conexion.SIN_NODO else Conexion.DESCONECTADO, fallo = Fallo.SE_CAYO) }
                }
            },
        )
        if (t == null) {
            conectando = false
            Registro.w(TAG, "No se pudo abrir $direccion")
            _estado.update { it.copy(conexion = Conexion.DESCONECTADO, fallo = Fallo.NO_SE_ABRE) }
            return
        }
        tubo = t
        clienteDe(t)
    }

    fun desconectar() {
        transporte.desconectar()
        tubo?.cerrar()
        tubo = null
        conectando = false
        _estado.update { it.copy(conexion = if (it.nodo == null) Conexion.SIN_NODO else Conexion.DESCONECTADO) }
    }

    /** Desde el tick de 30 s: el mantenimiento del transporte y volver al nodo si se perdió. */
    fun mantenimiento() {
        // Parado: ni pedir por radio lo que falta ni volver al nodo.
        if (bloqueada()) return
        transporte.mantenimiento()
        val e = _estado.value
        val ahora = ahoraMs()
        if (conectando && ahora - conectandoDesdeMs > PLAZO_CONECTAR_MS) {
            conectando = false
            tubo?.cerrar(); tubo = null
            _estado.update { it.copy(conexion = Conexion.DESCONECTADO, fallo = Fallo.NO_CONTESTA) }
        }
        val mantener = e.nodo != null && (e.encendido || pantallaAbierta)
        if (!mantener) return
        if (tubo?.activo == true || conectando) return
        if (ahora - ultimoIntentoMs < REINTENTO_MS) return
        conectar()
    }

    val cliente: ClienteMalla? get() = transporte.nodo

    /** El nodo si es MeshCore (docs/diseno-meshcore.md): la pantalla enseña lo suyo. */
    val nodoMeshCore: ClienteMeshCore? get() = transporte.nodoMeshCore

    fun regionPropuesta(): Int? = paisDelSistema()?.takeIf { it.isNotBlank() }?.let { Meshtastic.regionDelPais(it) }

    fun cambiarRegion(region: Int, alHecho: (Boolean) -> Unit) = cliente?.cambiarRegion(region, alHecho) ?: alHecho(false)

    fun apagarPosicion(alHecho: (Boolean) -> Unit) = cliente?.apagarPosicion(alHecho) ?: alHecho(false)

    fun nombreNeutro(): Pair<String, String> {
        val hex = (cliente?.miNodo ?: 0L).toString(16).padStart(4, '0').takeLast(4)
        return "Nodo $hex" to hex
    }

    fun ponerNombreNeutro(alHecho: (Boolean) -> Unit) {
        val (largo, corto) = nombreNeutro()
        cliente?.ponerNombre(largo, corto, alHecho) ?: alHecho(false)
    }

    fun parar() = desconectar()

    companion object {
        private const val TAG = "Malla"
        private const val AJUSTE_ENCENDIDO = "malla_encendida"
        private const val AJUSTE_CON = "malla_con_"
        private const val AJUSTE_NODO = "malla_nodo"
        private const val AJUSTE_NOMBRE = "malla_nodo_nombre"
        private const val REINTENTO_MS = 20_000L
        private const val PLAZO_CONECTAR_MS = 40_000L
    }
}
