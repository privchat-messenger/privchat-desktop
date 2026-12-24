package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Almacen

/*
 * La costura de plataforma del motor (docs/diseno-apple.md, B2): lo poco que
 * `AlmacenEscritorio`, `ServiciosEscritorio` y `Puentes` necesitan del
 * sistema y que un PC y un iPhone resuelven distinto. Todo lo demas del
 * motor es comun.
 */

/** La base SQLCipher de la app, en [ruta], con [passphrase]: JDBC en la JVM, Rust en iOS. */
expect fun abrirAlmacenCifrado(ruta: String, passphrase: CharArray): Almacen

/**
 * La carpeta de la copia de seguridad a partir del testigo guardado
 * (docs/diseno-copia-periodica.md §4.1): una ruta en el PC, un marcador de
 * seguridad en el iPhone. Null si ya no se puede abrir (pendrive quitado).
 */
expect fun carpetaDeCopia(testigo: String): Fichero?

/**
 * El cerrojo de instancia sobre la carpeta del perfil: en un PC impide que dos
 * ventanas abran los mismos datos; en iOS solo hay un proceso.
 */
expect class CerrojoDeCarpeta {
    fun soltar()
}

/** Toma el cerrojo sobre [fichero], o null si ya lo tiene otra instancia. */
expect fun tomarCerrojoDeCarpeta(fichero: Fichero): CerrojoDeCarpeta?

/**
 * Deja la carpeta del perfil fuera de las copias del sistema (Time Machine,
 * la copia de iCloud) y, donde exista, con la proteccion de ficheros del
 * sistema. Devuelve si pudo.
 */
expect fun marcarFueraDeCopias(dir: Fichero): Boolean

/**
 * La carpeta del depósito sellado de «Guardar desde otras apps»
 * ([DepositoNotas], docs/diseno-diario-notas.md §5.3 B), o null donde esta
 * copia no puede recibir de otras apps. En el iPhone y en el Mac es el
 * contenedor del grupo, que es lo único que la extensión de compartir y la
 * app ven las dos; en Windows, una carpeta del perfil. No la crea.
 */
expect fun carpetaDeDeposito(dir: Fichero): Fichero?

/** Crea la carpeta del depósito, fuera de las copias del sistema y con la protección de ficheros que toque. */
expect fun prepararCarpetaDeDeposito(carpeta: Fichero)

/** Que servicio de nube sincroniza [dir], si alguno (Dropbox, iCloud…), para avisar. */
expect fun nubeQueLaSincroniza(dir: Fichero): String?

/** La ruta del binario de transportes conectables (lyrebird), o vacio si no hay. */
expect fun binarioTransportesPlataforma(): String

/** Los puentes incorporados en el paquete (texto de lineas), o vacio. */
expect fun incorporadosPlataforma(): String

/**
 * Quien custodia la clave maestra en este aparato, si el sistema tiene una
 * pieza para ello: el Secure Enclave o el llavero en un iPhone. `null` en un
 * PC, donde no la hay y el almacen se abre con la frase (docs/diseno-apple.md).
 */
expect fun selladoDelDispositivo(): es.secureaudit.p2pmsg.storage.Sellado?

/** true si la clave maestra de [selladoDelDispositivo] vive en hardware dedicado (Secure Enclave). */
expect fun claveMaestraDelAparatoEnHardware(): Boolean

/**
 * Lo poquisimo que vive **fuera** del almacen cifrado, porque hace falta
 * antes de abrirlo: el contador de PIN fallidos y si se borra todo al
 * decimo (Android lo tiene en SharedPreferences por la misma razon). En un
 * iPhone son los `NSUserDefaults` de la app; en un PC no hay PIN y no se usa.
 */
expect object AjustesEnClaro {
    fun leer(clave: String): String?
    fun escribir(clave: String, valor: String)
}

/**
 * Los medios de «En persona» de esta plataforma (docs/diseno-sin-internet.md
 * §9): la red local en Windows, Linux y macOS; ninguno todavía en el iPhone,
 * que es la fase 2. Sin medios la interfaz no ofrece el modo.
 */
expect fun mediosCercanos(): List<es.secureaudit.p2pmsg.transport.MedioCerca>

/**
 * La app corre en PrivChat Live, la imagen arrancable desde USB
 * (docs/diseno-privchat-live.md §12.1, P22). Lo pone la sesión del live con
 * `PRIVCHAT_LIVE=1`. Allí no hay otros programas (ni navegador ni visor de
 * ficheros) y el cortafuegos cierra la red local, así que lo que depende de
 * eso sale apagado y con «No disponible»: la red local de «En persona», el
 * nodo de la malla por TCP y abrir adjuntos, lugares o enlaces en otra app.
 * Siempre false fuera de Linux.
 */
expect val enPrivChatLive: Boolean

/**
 * La malla LoRa (docs/diseno-meshtastic.md §11): cómo habla esta plataforma
 * con el nodo. En el PC, un puerto USB (`COM4`, `/dev/ttyACM0`) o `host:4403`;
 * en el iPhone, Bluetooth. [mallaPorBluetooth] dice cuál de las dos
 * pantallas ofrecer (lista de nodos, o un campo para el puerto).
 */
expect val mallaPorBluetooth: Boolean

/** Busca nodos durante [segundos]; [alVisto] recibe (dirección, nombre) por cada uno y [alFin] al acabar. */
expect fun buscarNodosMalla(segundos: Int, alVisto: (String, String) -> Unit, alFin: () -> Unit)

/**
 * Abre el tubo hacia [direccion]. [alListo] se llama cuando ya se puede
 * escribir; [alCaida], si se pierde después, con el motivo. Null si no se
 * pudo abrir.
 */
expect fun abrirTuboMalla(
    direccion: String,
    alMensaje: (ByteArray) -> Unit,
    alListo: (es.secureaudit.privchat.malla.TuboMalla) -> Unit,
    alCaida: (String) -> Unit,
): es.secureaudit.privchat.malla.TuboMalla?

/** El país del sistema (ISO de dos letras), para proponer la región del nodo; null si no se sabe. */
expect fun paisDelSistema(): String?

// ---------------- Mapas (docs/diseno-lugar-en-mapa.md) ----------------

/**
 * Un MBTiles importado, **en claro y de solo lectura** (§7.1): JDBC sin clave
 * en la JVM, `pc_db_abrir_plano` en iOS. No crea ni escribe nada.
 */
expect fun abrirMbtiles(ruta: String): Almacen

/** true si los bytes decodifican a una imagen de 256×256 (después de [es.secureaudit.p2pmsg.mapa.ImagenTesela.aceptable]). */
expect fun decodificaTesela(bytes: ByteArray): Boolean

/** Donde corren las peticiones de teselas y el disco: `Dispatchers.IO` en las dos. */
expect val despachadorMapas: kotlinx.coroutines.CoroutineDispatcher

/**
 * La versión de la app para el `User-Agent` de las teselas (§3.3): la que
 * jpackage deja en `jpackage.app-version` en el PC, `CFBundleShortVersionString`
 * en el iPhone; «escritorio» si se corre sin empaquetar.
 */
expect fun versionDeLaApp(): String

// ---------------- La versión en Ajustes → PrivChat (docs/implementacion.md §4.126) ----------------

/** Por dónde llegó esta copia. La interfaz lo dice con sus palabras; aquí solo se averigua. */
enum class CanalDeLaApp { MSI, MICROSOFT_STORE, DEB, APPIMAGE, SNAP, MAC_DIRECTA, MAC_APP_STORE, APP_STORE, TESTFLIGHT, SIN_EMPAQUETAR }

/** El canal de esta copia, por señales del propio sistema (ruta de instalación, variables del contenedor, recibo). */
expect fun canalDeLaApp(): CanalDeLaApp

/** El número de compilación cuando la tienda lo usa (el del iPhone, `CFBundleVersion`); null en el PC. */
expect fun compilacionDeLaApp(): String?

/** El sistema y su versión, para pegarlo al pedir ayuda: «Windows 11 10.0», «iOS 18.2». Nada que identifique a nadie. */
expect fun sistemaDeLaApp(): String

/**
 * El monedero de Monero de esta plataforma (docs/diseno-monedero-monero.md §16),
 * o null donde no existe: en las copias de Apple (iPhone y Mac App Store)
 * está oculto, como «Donar» (D9), y donde no está la biblioteca nativa
 * (`privchat_monero`) tampoco sale. La biblioteca no se carga aquí: solo al
 * abrir el monedero.
 */
expect fun motorMonero(): es.secureaudit.p2pmsg.monero.MotorMonero?

/**
 * El motor de traducción de esta plataforma (docs/diseno-traduccion-chats.md
 * §4.5: Bergamot, MPL-2.0), o null donde no está la biblioteca nativa
 * (`privchat_traductor`): entonces la traducción sale «No disponible». La
 * biblioteca no se carga aquí: solo la primera vez que se traduce.
 */
expect fun motorTraduccion(): es.secureaudit.p2pmsg.traduccion.MotorTraduccion?

/**
 * El motor de transcribir notas de voz (§9: whisper.cpp, MIT), o null donde
 * no está la biblioteca nativa (`privchat_voz`). Tampoco se carga aquí.
 */
expect fun motorVoz(): es.secureaudit.p2pmsg.traduccion.MotorVoz?

/**
 * El motor de texto a voz para «Escuchar la traducción» (§4.3, F3): las voces
 * del sistema en Windows, macOS y el iPhone; sherpa-onnx con Supertonic-3 en
 * Linux. Null donde no está la biblioteca nativa (`privchat_habla`): entonces
 * «Escuchar» sale apagado, con «No disponible». Tampoco se carga aquí.
 */
expect fun motorHabla(): es.secureaudit.p2pmsg.traduccion.MotorHabla?

/** Hilos para transcribir: los núcleos que haya, cuatro como mucho. */
expect fun hilosDeVoz(): Int
