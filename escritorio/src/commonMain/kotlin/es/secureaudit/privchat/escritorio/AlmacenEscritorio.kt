package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.protocol.AttachmentPayload
import es.secureaudit.p2pmsg.storage.Almacen
import es.secureaudit.p2pmsg.storage.CambioDePin
import es.secureaudit.p2pmsg.storage.ContentVault
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.PinRequiredException
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.storage.ClaveBaseDerivada
import es.secureaudit.p2pmsg.storage.DatabaseKey
import es.secureaudit.p2pmsg.storage.IdentityStore
import es.secureaudit.p2pmsg.storage.PrekeyStore
import es.secureaudit.p2pmsg.storage.SecureDelete
import es.secureaudit.p2pmsg.monero.AlmacenMonedero
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.HiloUnico
import es.secureaudit.p2pmsg.comun.absolutePath
import es.secureaudit.p2pmsg.comun.borrarRecursivo
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.copiarA
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.comun.leerTodo
import es.secureaudit.p2pmsg.comun.name
import es.secureaudit.p2pmsg.comun.usableSpace
import es.secureaudit.privchat.copia.ColocadorDeDirectorio

private const val TAG = "Escritorio"

/**
 * Lo que puede salir mal al abrir el almacen de un PC, con un caso por cosa
 * distinta.
 *
 * Es una clase sellada y no un `Exception` con texto porque la pantalla tiene
 * que decir cosas **distintas**: «esa frase no es» no se parece en nada a «ya
 * lo tienes abierto en otra ventana», y confundirlas es como se acaba
 * mandando a alguien a borrar sus datos porque creyo que se habian corrompido.
 */
sealed class ErrorDeAlmacen(mensaje: String) : Exception(mensaje) {
    /** La frase no llega al minimo; ni se intenta derivar nada. */
    class FraseCorta(val minimo: Int) : ErrorDeAlmacen("La frase necesita al menos $minimo caracteres")

    /** La frase no abre el sello. Es lo unico que significa «te has equivocado». */
    class FraseIncorrecta : ErrorDeAlmacen("La frase no abre este almacen")

    /** No hay nada que abrir todavia en este directorio. */
    class NoHayAlmacen(val dir: Fichero) : ErrorDeAlmacen("No hay un almacen en $dir")

    /** Ya hay uno: estrenar encima borraria una identidad. */
    class YaHayAlmacen(val dir: Fichero) : ErrorDeAlmacen("Ya hay un almacen en $dir")

    /**
     * Otro proceso lo tiene abierto. Importa mas en un PC que en un movil:
     * dos ventanas avanzando el mismo ratchet rompen la conversacion con
     * **todos** los contactos, que es lo que explica §8.4 del diseno.
     */
    class YaAbiertoEnOtraVentana(val dir: Fichero) : ErrorDeAlmacen("PrivChat ya esta abierto con estos datos")

    /**
     * El estado roto (fallo 124; docs/diagnostico-fluidez-calculadora.md
     * §1.5.f y §7.9): la identidad abre —con la frase en un PC, con el PIN
     * en el telefono— y la base no descifra con la clave del material. Solo
     * despues de agotar la recuperacion del diario y la derivada sin PIN.
     * La pantalla lo pinta como lo que es y ofrece apartar la base, nunca
     * «PIN incorrecto» ni «frase incorrecta». Sustituye a `BaseConOtraClave`
     * (hasta la 2.24.0), que decia lo mismo sin dar salida.
     */
    class BaseIlegible(val conPin: Boolean) : ErrorDeAlmacen("La identidad abre, pero la base no descifra con la clave del material")

    /**
     * Una restauracion de copia se quedo a medias (el proceso murio) y se ha
     * deshecho al arrancar: la carpeta vuelve a estar vacia y hay que
     * restaurar otra vez (ver `ColocadorDeDirectorio.MARCA_RESTAURANDO`).
     */
    class RestauracionCortada : ErrorDeAlmacen("Una restauracion de copia se quedo a medias y se ha deshecho")

    /** Cualquier otro destrozo del directorio, con la causa dentro. */
    /** [causa] se guarda: la pantalla distingue el Llavero que ya no abre (O63) del resto. */
    class AlmacenDanado(val causa: Throwable) : ErrorDeAlmacen("El almacen no se puede abrir: ${causa.message}")

    /** (Telefono) Hay PIN y no se ha dado. */
    class HaceFaltaPin : ErrorDeAlmacen("Hace falta el PIN para abrir este almacen")

    /** (Telefono) El PIN no es el que cifro la identidad y la base. */
    class PinIncorrecto : ErrorDeAlmacen("El PIN no abre este almacen")
}

/**
 * El almacen de PrivChat en un PC: **lo que el Keystore y `/data` son en
 * Android**, hecho con lo que un PC tiene (docs/diseno-multiplataforma.md
 * §4.4).
 *
 * Dos diferencias con el movil, y las dos se dicen en la pantalla:
 *
 * 1. **Se abre con una frase, no con un PIN.** No hay TEE que aporte un
 *    secreto no exportable, asi que la frase es toda la defensa contra quien
 *    copie la carpeta. Ver [Frase] para los numeros.
 * 2. **Un PC no aisla programas.** Cualquier cosa que corra con tu usuario
 *    puede leer estos ficheros mientras esten descifrados en memoria. El PIN
 *    del movil tampoco protege de eso, pero alli Android si aisla el
 *    directorio.
 *
 * Y una que no es del modelo sino de la realidad de los PC: **el cerrojo**. En
 * un movil no hay dos instancias de la app; en un PC se abre dos veces con dos
 * clics. Dos procesos avanzando el mismo ratchet rompen la conversacion con
 * todos los contactos **en los dos lados** y ademas corrompen la base. Por eso
 * lo primero que hace [abrir] es coger un cerrojo de fichero, antes incluso de
 * derivar la clave: asi falla en un milisegundo y con el mensaje correcto, en
 * vez de a los 400 y diciendo cualquier cosa.
 */
class AlmacenEscritorio private constructor(
    val dir: Fichero,
    private val cerrojo: Cerrojo,
    /** Quien sella el material: la frase en un PC, el Secure Enclave o el llavero en un iPhone. */
    val sellado: Sellado,
    /** Cambian al poner o quitar el PIN, en el punto de no retorno ([adoptar]). */
    internal var claves: DatabaseKey.Keys,
    val identity: IdentityKeyPair,
    val prekeys: PrekeyStore,
    val storage: SecureStorage,
    /** La nube que sincroniza esta carpeta, si se detecto alguna. */
    val nube: String?,
) : AutoCloseable {

    /** La clave con la que se cifran adjuntos y la semilla del onion. */
    val contentKey: ByteArray get() = claves.contentKey

    /**
     * La clave con la que se abre `tor_hsid.bin`, la semilla del servicio
     * onion. En la app es [DatabaseKey.claveDireccion] y NO depende del PIN, a
     * proposito: su salt es vacio para que poner o quitar el PIN no cambie la
     * direccion `.onion` (docs/diseno-buzon-bloqueado.md §2.1). Aqui se pide
     * igual, para que un fichero de mudanza traido de un telefono siga
     * abriendo su semilla y **la direccion no cambie en silencio**.
     */
    fun claveDireccion(): ByteArray = DatabaseKey(dir, sellado).claveDireccion()

    /** true si la clave maestra la custodia el aparato (iPhone) y no una frase (PC). */
    val conDispositivo: Boolean get() = sellado !is SelladoPassphrase

    /** El material de clave, para poner o quitar el PIN y para el PIN de panico. */
    internal fun material(): DatabaseKey = DatabaseKey(dir, sellado)

    // ---------------- El PIN del telefono (docs/diseno-apple.md, B2) ----------------
    //
    // Desde la 2.24.1 con el molde del fallo 124, el mismo que Android
    // (`PrivChatServices.enablePin`): una sola operacion de claves a la vez
    // ([OperacionDeClaves]) y el cambio todo o nada de [CambioDePin] (diario
    // con las dos sales, identidad y prekeys recifradas al lado, la base en
    // sitio con copia `.antes`, adjuntos, canales y mapas fichero a fichero, y
    // el material como unico punto de no retorno). Hasta la 2.24.0 esto era
    // un recifrado sin vuelta atras: un corte tras el `rekey` perdia la base,
    // y dos «Activar» seguidos tambien.
    //
    // Las prekeys ya se enteran del cambio (`PrekeyStore.actualizarContentKey`),
    // asi que ya no hace falta cerrar la sesion y volver a entrar.

    /**
     * Solo pruebas: el espacio libre que ve el cambio de PIN (null = el del
     * disco). Para fijar que sin sitio se dice y no se toca nada.
     */
    internal var espacioLibrePrueba: (() -> Long)? = null

    /**
     * (Telefono) Activa el PIN. Bloquea (Argon2id + recifrado): desde IO.
     *
     * [pararEscritores] ejecuta su bloque sin escritores de adjuntos dentro
     * (la puerta de ficheros del motor; las prekeys se paran aqui).
     * [alConmutar] recibe la clave de contenido nueva justo despues del punto
     * de no retorno, con los escritores parados: es donde el motor y los
     * canales cambian de clave. Devuelve la clave de contenido nueva.
     *
     * @throws OperacionDeClaves.OperacionEnCurso si ya hay un cambio de claves en marcha.
     * @throws es.secureaudit.p2pmsg.storage.SinEspacioParaCambiarElPin sin sitio para hacerlo sin tocar nada vivo.
     * @throws es.secureaudit.p2pmsg.storage.WrongPinException si algo del almacen no abre con la clave actual (nada cambia).
     */
    fun ponerPin(
        pin: String,
        pararEscritores: ((bloque: () -> Unit) -> Unit)? = null,
        alConmutar: (ByteArray) -> Unit = {},
        ganchos: CambioDePin.Ganchos = CambioDePin.Ganchos.NINGUNO,
    ): ByteArray {
        require(conDispositivo) { "El PIN es del telefono; en un PC el almacen se abre con la frase" }
        return OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.PONER_PIN) { progreso ->
            val viejas = claves
            val nuevas = cambioDePin(pararEscritores).poner(pin, viejas, progreso, ganchos) { n -> adoptar(n, alConmutar) }
            viejas.borrar()
            nuevas.contentKey
        }
    }

    /**
     * (Telefono) true si [pin] es el PIN actual, en tiempo constante. Bloquea
     * medio segundo: desde IO. Espera a que termine un cambio de claves en
     * marcha: en la ventana entre conmutar el material y asignar las claves
     * nuevas, el PIN bueno no coincidiria.
     */
    fun comprobarPin(pin: String): Boolean = OperacionDeClaves.leer {
        val derivada = material().derivePassphrase(pin) ?: return@leer false
        val actual = claves.databasePassphrase
        var diferencia = if (derivada.size == actual.size) 0 else 1
        for (i in derivada.indices) {
            if (i < actual.size) diferencia = diferencia or (derivada[i].code xor actual[i].code)
        }
        derivada.fill(' ')
        diferencia == 0
    }

    /**
     * (Telefono) Quita el PIN (quien llama ya lo comprobo con [comprobarPin]).
     * El conmutador se lleva tambien el PIN de panico: sin PIN normal no hay
     * donde teclearlo. Mismos parametros y excepciones que [ponerPin].
     */
    fun quitarPin(
        pararEscritores: ((bloque: () -> Unit) -> Unit)? = null,
        alConmutar: (ByteArray) -> Unit = {},
        ganchos: CambioDePin.Ganchos = CambioDePin.Ganchos.NINGUNO,
    ): ByteArray = OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.QUITAR_PIN) { progreso ->
        val viejas = claves
        val nuevas = cambioDePin(pararEscritores).quitar(viejas, progreso, ganchos) { n -> adoptar(n, alConmutar) }
        viejas.borrar()
        nuevas.contentKey
    }

    /**
     * Justo despues del punto de no retorno, con los escritores parados: todo
     * lo que tiene la clave de contenido en memoria pasa a la nueva. Las
     * viejas NO se borran aqui: el cambio las sigue usando para los adjuntos
     * (al poner el PIN van despues de conmutar); las borra quien llama.
     */
    private fun adoptar(nuevas: DatabaseKey.Keys, alConmutar: (ByteArray) -> Unit) {
        prekeys.actualizarContentKey(nuevas.contentKey)
        alConmutar(nuevas.contentKey)
        // Los mapas y la copia leen `claves` por lambda: se enteran aqui.
        claves = nuevas
    }

    private fun cambioDePin(pararEscritores: ((bloque: () -> Unit) -> Unit)?): CambioDePin {
        val ruta = Fichero(dir, BASE)
        val pausa: (() -> Unit) -> Unit = pararEscritores ?: { bloque -> bloque() }
        return CambioDePin(
            material = material(),
            ficherosCriticos = ficherosCriticos(dir),
            directorios = directoriosCifrados(dir),
            bases = listOf(CambioDePin.Base(ruta, storage) { pass -> abrirAlmacenCifrado(ruta.absolutePath, pass) }),
            // El cerrojo de las prekeys (ninguna rotacion se cuela entre el
            // recifrado al lado y el renombrado) y despues el del motor.
            pararEscritores = { bloque -> prekeys.conCerrojo { pausa(bloque) } },
            espacioLibre = espacioLibrePrueba ?: { runCatching { dir.usableSpace }.getOrDefault(0L) },
            registro = { Registro.i(TAG, it) },
        )
    }

    override fun close() {
        runCatching { storage.close() }
        // Cero sobre la passphrase y la clave de contenido (lote de
        // endurecimiento, punto 5; aqui ya se hacia a mano desde la 1.0).
        claves.borrar()
        cerrojo.soltar()
    }

    /** Lo que dejo «Recuperar los archivos que se puedan» ([recuperarArchivos]). */
    data class Recuperados(val recuperados: Int, val fallidos: Int)

    /** El cerrojo de instancia, para que no haya dos ventanas sobre los mismos datos. */
    class Cerrojo(private val real: CerrojoDeCarpeta) {
        fun soltar() = real.soltar()
    }

    companion object {
        const val BASE = "privchat.db"
        const val CERROJO = "abierto.lock"

        /** El fichero del material de clave (`DatabaseKey`); en el telefono es lo que marca que hay almacen. */
        const val MATERIAL = "db_key.bin"

        /** El alias del sellado del material, el mismo que en Android (`DatabaseKey.KEY_ALIAS`). */
        const val ALIAS_MATERIAL = "privchat_db_master_v1"

        /** Los alias que el sellado del aparato custodia: material, identidad y prekeys, como en Android. */
        val ALIAS_DEL_DISPOSITIVO = listOf(ALIAS_MATERIAL, "privchat_identity_master_v1", "privchat_prekeys_master_v1")

        /** true si en este directorio ya hay un almacen estrenado, con frase (PC) o con el aparato (telefono). */
        fun existe(dir: Fichero): Boolean = conFrase(dir) || Fichero(dir, MATERIAL).exists()

        /** true si el almacen de [dir] se abre con frase (tiene `sello.bin`). */
        fun conFrase(dir: Fichero): Boolean = SelladoPassphrase.existe(dir)

        /** (Telefono) true si el almacen pide PIN. Abre el material con el sellado del aparato. */
        fun pinActivo(dir: Fichero, dispositivo: Sellado): Boolean = DatabaseKey(dir, dispositivo).pinEnabled()

        /** (Telefono) true si [pin] es el PIN de panico. Bloquea medio segundo (Argon2id): desde IO. */
        fun esPinDePanico(dir: Fichero, dispositivo: Sellado, pin: String): Boolean =
            DatabaseKey(dir, dispositivo).isPanicPin(pin)

        /**
         * (Telefono) Estrena un almacen sin frase: el material de clave nace
         * sellado por el aparato ([selladoDelDispositivo]), sin PIN, como en
         * Android por defecto. Falla si ya hay uno.
         */
        fun estrenarConDispositivo(dir: Fichero, dispositivo: Sellado): AlmacenEscritorio {
            if (existe(dir)) throw ErrorDeAlmacen.YaHayAlmacen(dir)
            dir.mkdirs()
            marcarFueraDeCopias(dir)
            return abrirDispositivo(dir, dispositivo, pin = null, estrenando = true)
        }

        /**
         * (Telefono) Abre lo que ya hay con el sellado del aparato y, si lo
         * pide, el PIN. Los errores propios: [ErrorDeAlmacen.HaceFaltaPin] si hay
         * PIN y no se dio, [ErrorDeAlmacen.PinIncorrecto] si no es el suyo.
         */
        fun abrirConDispositivo(dir: Fichero, dispositivo: Sellado, pin: String?): AlmacenEscritorio {
            if (!existe(dir)) throw ErrorDeAlmacen.NoHayAlmacen(dir)
            return abrirDispositivo(dir, dispositivo, pin, estrenando = false)
        }

        private fun abrirDispositivo(dir: Fichero, dispositivo: Sellado, pin: String?, estrenando: Boolean): AlmacenEscritorio {
            val cerrojo = tomarCerrojo(dir)
            marcarFueraDeCopias(dir)
            try {
                // Lo primero con el cerrojo tomado: lo que una mudanza o una
                // copia cortadas dejaron en claro (O89).
                triturarTemporalesSinCerrojo(dir)
                deshacerSiRestauracionCortada(dir)
                val material = DatabaseKey(dir, dispositivo)
                val claves = try {
                    material.derive(pin)
                } catch (e: PinRequiredException) {
                    throw ErrorDeAlmacen.HaceFaltaPin()
                }
                // ANTES de la recuperacion: con un PIN equivocado, la
                // recuperacion de un cambio a medias pasaria la base y los
                // adjuntos a una clave que nadie sabe derivar (el fallo 124
                // otra vez). La identidad dice si el PIN es el suyo.
                if (!pin.isNullOrEmpty() && !pinAbreLaIdentidad(dir, claves)) {
                    claves.borrar()
                    throw ErrorDeAlmacen.PinIncorrecto()
                }
                // ANTES de abrir nada (fallo 124): si un cambio de PIN se quedo
                // a medias, el diario dice que hacer y con que claves.
                recuperarCambioDePin(dir, dispositivo, pin)
                // Una identidad traida por mudanza desde un telefono con 2.3 puede
                // venir con la base cifrada con la cruda: se recifra una vez.
                OperacionDeClaves.ejecutarEsperando(OperacionDeClaves.Tipo.MIGRAR_B6) { _ ->
                    migrarBaseALaClaveDerivada(dir, material, claves.databasePassphrase)
                }
                val almacenIdentidad = IdentityStore(dir, dispositivo, contentKey = claves.contentKey)
                val habia = almacenIdentidad.exists()
                val identidad = try {
                    almacenIdentidad.loadOrCreate()
                } catch (e: Exception) {
                    // La identidad lleva la capa del PIN por fuera (ContentVault):
                    // con PIN, es lo primero que no abre si el PIN no es el suyo.
                    if (habia && !pin.isNullOrEmpty()) throw ErrorDeAlmacen.PinIncorrecto()
                    throw e
                }
                val prekeys = PrekeyStore(dir, dispositivo, contentKey = claves.contentKey).cargar(identidad)
                val storage = abrirBaseOEstadoRoto(dir, material, claves, conPin = !pin.isNullOrEmpty())
                if (estrenando) Registro.i(TAG, "Almacen estrenado con el sellado del aparato")
                return AlmacenEscritorio(dir, cerrojo, dispositivo, claves, identidad, prekeys, storage, nube = null)
            } catch (e: ErrorDeAlmacen) {
                cerrojo.soltar()
                throw e
            } catch (e: Throwable) {
                cerrojo.soltar()
                throw ErrorDeAlmacen.AlmacenDanado(e)
            }
        }

        /**
         * Estrena un almacen: sello con la frase, material de clave v3,
         * identidad y prekeys nuevas. Falla si ya hay uno.
         *
         * Los parametros de Argon2id son los del escritorio (128 MiB / t=4 /
         * p=2, 402 ms medidos), no los del bot: un PC tiene memoria de sobra y
         * su perfil se copia con mas facilidad que el `/data` de un telefono.
         */
        fun estrenar(dir: Fichero, frase: CharArray): AlmacenEscritorio {
            if (existe(dir)) throw ErrorDeAlmacen.YaHayAlmacen(dir)
            if (frase.size < SelladoPassphrase.MINIMO_CARACTERES) {
                throw ErrorDeAlmacen.FraseCorta(SelladoPassphrase.MINIMO_CARACTERES)
            }
            dir.mkdirs()
            // En macOS, fuera de Time Machine desde antes del primer byte
            // (docs/diseno-apple.md §6.1); en los demas sistemas no hace nada.
            marcarFueraDeCopias(dir)
            val cerrojo = tomarCerrojo(dir)
            try {
                SelladoPassphrase.crear(
                    dir = dir,
                    passphrase = frase,
                    memoriaKib = SelladoPassphrase.MEMORIA_KIB_ESCRITORIO,
                    iteraciones = SelladoPassphrase.ITERACIONES_ESCRITORIO,
                )
            } catch (e: Throwable) {
                cerrojo.soltar()
                throw e
            }
            cerrojo.soltar()
            // Se abre por el camino normal: asi estrenar y abrir no pueden
            // divergir nunca, que es como se acaba teniendo un almacen recien
            // creado que el siguiente arranque no sabe abrir.
            return abrir(dir, frase)
        }

        /**
         * Abre lo que ya hay. El orden **es** la seguridad:
         *
         * 1. el cerrojo, que falla en un milisegundo;
         * 2. la ubicacion, por si alguien ha puesto una nube encima;
         * 3. el sello, **el unico sitio** donde se puede decir «frase incorrecta»;
         * 4. el material de clave, con la migracion de B-6 si viene de una 2.3;
         * 5. identidad y prekeys, que nunca se regeneran solas;
         * 6. la base.
         */
        fun abrir(dir: Fichero, frase: CharArray): AlmacenEscritorio {
            if (!existe(dir)) throw ErrorDeAlmacen.NoHayAlmacen(dir)
            if (frase.size < SelladoPassphrase.MINIMO_CARACTERES) {
                throw ErrorDeAlmacen.FraseCorta(SelladoPassphrase.MINIMO_CARACTERES)
            }
            val cerrojo = tomarCerrojo(dir)
            // Idempotente: si el perfil viene de una version que no lo ponia,
            // o alguien lo quito, se vuelve a poner.
            marcarFueraDeCopias(dir)
            val nube = nubeQueLaSincroniza(dir)
            if (nube != null) {
                Registro.w(TAG, "El perfil esta dentro de una carpeta de $nube: se sincroniza fuera de este PC")
            }
            try {
                // Lo primero con el cerrojo tomado: lo que una mudanza o una
                // copia cortadas dejaron en claro (O89).
                triturarTemporalesSinCerrojo(dir)
                // Una restauracion cortada no deja un perfil que abrir: antes
                // incluso de la frase, que puede ser la que se puso a mitad.
                deshacerSiRestauracionCortada(dir)
                val sellado = try {
                    SelladoPassphrase.abrir(dir, frase)
                } catch (e: SelladoPassphrase.PassphraseIncorrecta) {
                    throw ErrorDeAlmacen.FraseIncorrecta()
                }
                val material = DatabaseKey(dir, sellado)
                val claves = material.derive(null)
                // Un PC no pone PIN, pero la recuperacion tambien tira los
                // restos huerfanos (`.tmp`, `.antes`) de un cambio cortado.
                recuperarCambioDePin(dir, sellado, null)
                OperacionDeClaves.ejecutarEsperando(OperacionDeClaves.Tipo.MIGRAR_B6) { _ ->
                    migrarBaseALaClaveDerivada(dir, material, claves.databasePassphrase)
                }
                val identidad = IdentityStore(dir, sellado, contentKey = claves.contentKey).loadOrCreate()
                val prekeys = PrekeyStore(dir, sellado, contentKey = claves.contentKey).cargar(identidad)
                // El sello ya abrio, asi que la frase era buena: si la base no
                // abre, el problema es de la base y decir «frase incorrecta»
                // mandaria a la persona a dudar de lo unico que si sabia.
                val storage = abrirBaseOEstadoRoto(dir, material, claves, conPin = false)
                return AlmacenEscritorio(dir, cerrojo, sellado, claves, identidad, prekeys, storage, nube)
            } catch (e: ErrorDeAlmacen) {
                cerrojo.soltar()
                throw e
            } catch (e: Throwable) {
                cerrojo.soltar()
                throw ErrorDeAlmacen.AlmacenDanado(e)
            }
        }

        /**
         * Borrado total: tritura el sello primero, que es lo que convierte
         * todo lo demas en ruido, y despues el resto (§4.13 de la app).
         * Espera a que termine un cambio de claves en marcha (como en
         * Android): borrar a mitad de un recifrado dejaria restos legibles.
         */
        fun destruir(dir: Fichero): Unit = OperacionDeClaves.ejecutarEsperando(OperacionDeClaves.Tipo.BORRAR_TODO) { _ ->
            SelladoPassphrase.destruirTodo(dir)
            // En el telefono, lo primero es la clave del aparato: sin ella todo lo
            // sellado es ruido aunque quede un fichero sin triturar.
            selladoDelDispositivo()?.let { d -> for (alias in ALIAS_DEL_DISPOSITIVO) runCatching { d.destruir(alias) } }
            val nombres = listOf(BASE, MATERIAL, "identity.bin", "prekeys.bin", "tor_hsid.bin", "material.bin", DIARIO_PIN) +
                listOf("identity.bin.tmp", "prekeys.bin.tmp") + TEMPORALES_ATOMICOS +
                listOf("-wal", "-shm", "-journal", ".antes", ".antes.tmp").map { BASE + it }
            for (f in nombres) {
                SecureDelete.wipe(Fichero(dir, f))
            }
            Fichero(dir, "attachments").borrarRecursivo()
            Fichero(dir, "canales").borrarRecursivo()
            // Lo guardado de los directos de canal (fase 5): fuera de `canales/`. No lo cifra la clave del aparato, sino
            // la de lectura del canal, así que destruir el sello no lo vuelve ruido: hay que sobrescribirlo (O290, P1).
            // Pero puede ser mucho (un directo de cuatro horas, hasta 377 MB) y nada de lo demás debe esperarlo: aquí
            // solo se aparta, que es instantáneo, y se sobrescribe al final, en su hilo ([triturarDirectosApartados]).
            apartarDirectos(dir)
            // Los idiomas descargados (docs/diseno-traduccion-chats.md §11.3): no dicen nada sin la clave, que ya
            // no existe, pero después del pánico no debe quedar ni el rastro de cuántos había.
            Fichero(dir, es.secureaudit.p2pmsg.traduccion.GestorModelos.CARPETA).borrarRecursivo()
            Fichero(dir, "mapas").borrarRecursivo()
            // La versión nueva de PrivChat Live a medio bajar o sin instalar (ActualizacionLive): es una imagen
            // pública, pero tras el pánico no debe quedar nada de lo que hizo la app.
            Fichero(dir, ActualizacionLive.CARPETA).borrarRecursivo()
            // El monedero (docs/diseno-monedero-monero.md §3.4): triturado fichero a
            // fichero, como hace Android. Despues, el dinero solo vuelve con la semilla.
            Fichero(dir, AlmacenMonedero.CARPETA).let { m ->
                m.hijos()?.forEach { SecureDelete.wipe(it) }
                m.borrarRecursivo()
            }
            // El depósito de «Guardar desde otras apps» (docs/diseno-diario-notas.md §5.3): la privada se fue con la
            // base, así que lo sellado ya es ruido; se borra para que no quede ni cuántos había. En el iPhone y en
            // el Mac la carpeta está fuera del perfil, en el contenedor del grupo.
            runCatching { carpetaDeDeposito(dir)?.let { DepositoNotas.destruir(it) } }
            Fichero(dir, DepositoNotas.CARPETA).borrarRecursivo()
            Fichero(dir, DepositoNotas.TEMPORAL).let { t ->
                t.hijos()?.forEach { s -> s.hijos()?.forEach { n -> n.hijos()?.forEach { SecureDelete.wipe(it) } } }
                t.borrarRecursivo()
            }
            Fichero(dir, "tor_state").borrarRecursivo()
            Fichero(dir, "tor_cache").borrarRecursivo()
            Fichero(dir, ColocadorDeDirectorio.MARCA_RESTAURANDO).delete()
            Fichero(dir, CERROJO).delete()
            // Lo último, y sin hacer esperar a quien llamó: sobrescribir lo guardado de los directos.
            triturarDirectosApartados(dir, esperar = false)
        }

        /** Cómo empieza el nombre de la carpeta de directos guardados que el borrado total ha apartado para sobrescribirla. */
        internal const val DIRECTOS_APARTADOS = "directos-borrar-"

        /**
         * Aparta `directos/` con otro nombre para que el perfil que venga después estrene carpeta. Si no se deja
         * renombrar (en Windows, con un fichero abierto), se sobrescribe ya donde está: tarda, pero no se queda.
         */
        private fun apartarDirectos(dir: Fichero) {
            val directos = Fichero(dir, "directos")
            if (!directos.exists()) return
            var n = 0
            var apartada = Fichero(dir, DIRECTOS_APARTADOS + ahoraMs())
            while (apartada.exists()) apartada = Fichero(dir, DIRECTOS_APARTADOS + ahoraMs() + "-" + (++n))
            if (!runCatching { directos.renameTo(apartada) }.getOrDefault(false)) {
                Registro.w(TAG, "Los directos guardados no se pudieron apartar: se sobrescriben ahora")
                runCatching { SecureDelete.wipeDirectory(directos) }
                directos.borrarRecursivo()
            }
        }

        /** Las carpetas que ya se están sobrescribiendo en este proceso, por su ruta: ninguna entra dos veces. */
        private val triturandose = es.secureaudit.p2pmsg.comun.conjuntoConcurrente<String>()

        /**
         * Sobrescribe y borra lo que [apartarDirectos] dejó apartado en [dir] (O290, P1). Lo llama [destruir] al
         * acabar, sin esperar, **y la app al arrancar**: si el proceso murió a mitad, las carpetas siguen ahí con su
         * nombre y aquí se terminan. Con [esperar] vuelve cuando no queda nada (las pruebas); sin él, lo hace en su
         * hilo y vuelve en el acto. Devuelve cuántas carpetas había.
         *
         * **No garantiza borrado físico**: en un SSD o en un teléfono el disco escribe en otro sitio y la copia vieja
         * puede sobrevivir fuera del alcance del sistema. Cierra la recuperación por el sistema de ficheros.
         */
        fun triturarDirectosApartados(dir: Fichero, esperar: Boolean): Int {
            val restos = runCatching { dir.hijos()?.filter { it.name.startsWith(DIRECTOS_APARTADOS) } }.getOrNull().orEmpty()
            if (restos.isEmpty()) return 0
            val trabajo = {
                for (c in restos) {
                    if (!triturandose.add(c.absolutePath)) continue
                    try {
                        SecureDelete.wipeDirectory(c)
                        if (c.exists()) c.borrarRecursivo()
                    } catch (e: Throwable) {
                        Registro.w(TAG, "Los directos guardados no se pudieron sobrescribir enteros; se termina en el próximo arranque", e)
                    } finally {
                        triturandose.remove(c.absolutePath)
                    }
                }
            }
            if (esperar) {
                trabajo()
            } else {
                val h = HiloUnico("privchat-tritura-directos")
                if (!h.ejecutar(trabajo)) trabajo()
                h.apagar()
            }
            return restos.size
        }

        /** El diario de un cambio de PIN (`DatabaseKey`); aqui solo para borrarlo y apartarlo. */
        private const val DIARIO_PIN = "pin_cambio.bin"

        // ---------------- El cambio de PIN todo o nada (fallo 124) ----------------

        /** Los ficheros criticos del cambio de PIN (los que existan). */
        internal fun ficherosCriticos(dir: Fichero): List<Fichero> =
            // La contraseña de los ficheros de wallet2 (docs/diseno-monedero-monero.md
            // §3.1). La carpeta `monero` NO va en los directorios cifrados: wallet2
            // cifra sus ficheros y no llevan la capa de contenido.
            listOf("identity.bin", "prekeys.bin", "${AlmacenMonedero.CARPETA}/${AlmacenMonedero.CLAVE}").map { Fichero(dir, it) }.filter { it.exists() }

        /** Adjuntos, canales y cada fuente de mapas: fichero a fichero. */
        internal fun directoriosCifrados(dir: Fichero): List<Fichero> {
            val out = listOf("attachments", "canales").map { Fichero(dir, it) }.filter { it.isDirectory() }.toMutableList()
            // Las teselas del mapa van con la misma clave que los adjuntos
            // (docs/diseno-lugar-en-mapa.md §7.3), una carpeta por fuente: el
            // mismo camino que Android, uno solo (2.24.1).
            out.addAll(es.secureaudit.p2pmsg.mapa.GestorMapas.directoriosDeTeselas(Fichero(dir, "mapas")))
            // Los paquetes de idioma, con la misma clave (docs/diseno-traduccion-chats.md §11.1).
            Fichero(dir, es.secureaudit.p2pmsg.traduccion.GestorModelos.CARPETA).takeIf { it.isDirectory() }?.let { out.add(it) }
            return out
        }

        private fun rutasBases(dir: Fichero): List<Pair<Fichero, (CharArray) -> Almacen>> {
            val ruta = Fichero(dir, BASE)
            return listOf(ruta to { pass: CharArray -> abrirAlmacenCifrado(ruta.absolutePath, pass) })
        }

        /**
         * Los temporales de una escritura cortada: los de `escribirAtomico`
         * (el material y el diario) y los `.rewrap` de `ContentVault.rewrite`
         * sobre la identidad, las prekeys y la clave del monedero, o sobre su copia recifrada al lado
         * (`.tmp.rewrap`). Con el cerrojo tomado nadie los esta escribiendo,
         * asi que son huerfanos: el renombrado no llego y el fichero de verdad
         * sigue entero. Llevan material sellado, por eso se trituran. Los dos
         * los encontro la autoprueba con muerte real del proceso (2.24.1); la
         * recuperacion del nucleo solo tira los `.rewrap` de los directorios.
         */
        private val TEMPORALES_ATOMICOS = listOf("$MATERIAL.tmp", "$DIARIO_PIN.tmp") +
            listOf("identity.bin", "prekeys.bin", "${AlmacenMonedero.CARPETA}/${AlmacenMonedero.CLAVE}").flatMap { listOf("$it.rewrap", "$it.tmp.rewrap") }

        /** La recuperacion del arranque: termina o deshace un cambio de PIN a medias. */
        private fun recuperarCambioDePin(dir: Fichero, sellado: Sellado, pin: String?) {
            for (n in TEMPORALES_ATOMICOS) {
                val f = Fichero(dir, n)
                if (f.exists()) {
                    Registro.i(TAG, "Temporal huerfano de una escritura cortada: $n")
                    SecureDelete.wipe(f)
                }
            }
            runCatching {
                CambioDePin.recuperar(DatabaseKey(dir, sellado), ficherosCriticos(dir), directoriosCifrados(dir), rutasBases(dir), pin) {
                    Registro.i(TAG, it)
                }
            }.onFailure { Registro.w(TAG, "No se pudo recuperar un cambio de PIN a medias", it) }
        }

        /**
         * true si [claves] abren la identidad: la de ahora o, si un cambio se
         * corto despues de conmutar, la recifrada al lado (`.tmp`). Sin
         * identidad todavia (estrenando), no hay nada que comprobar.
         */
        private fun pinAbreLaIdentidad(dir: Fichero, claves: DatabaseKey.Keys): Boolean {
            val candidatos = listOf(Fichero(dir, "identity.bin.tmp"), Fichero(dir, "identity.bin")).filter { it.exists() }
            if (candidatos.isEmpty()) return true
            return candidatos.any { runCatching { ContentVault.abreCon(claves.contentKey, it) }.getOrDefault(false) }
        }

        private fun abreBase(ruta: Fichero, passphrase: CharArray): Boolean = try {
            val a = abrirAlmacenCifrado(ruta.absolutePath, passphrase)
            try {
                SecureStorage.tocarEsquema(a)
                true
            } finally {
                runCatching { a.cerrar() }
            }
        } catch (e: Exception) {
            if (ClaveBaseDerivada.esClaveQueNoAbre(e)) false else throw e
        }

        /**
         * Abre la base o dice la verdad (fallo 124, §1.5.f y §7.9 del
         * diagnostico), como `PrivChatServices.abrirBaseOEstadoRoto`. Si la
         * base no descifra con la clave del material: con PIN se prueba antes
         * la derivada sin PIN (un «quitar el PIN» de la 2.24.0 o anterior
         * cortado tras el `rekey`: base sin PIN, material con PIN) y, si abre,
         * se recifra a la del material; si no, [ErrorDeAlmacen.BaseIlegible].
         */
        private fun abrirBaseOEstadoRoto(dir: Fichero, material: DatabaseKey, claves: DatabaseKey.Keys, conPin: Boolean): SecureStorage {
            val ruta = Fichero(dir, BASE)
            try {
                return SecureStorage(abrirAlmacenCifrado(ruta.absolutePath, claves.databasePassphrase))
            } catch (e: Exception) {
                if (!ClaveBaseDerivada.esClaveQueNoAbre(e)) throw e
                if (conPin) {
                    val sinPin = runCatching { material.prepareWithoutPin() }.getOrNull()
                    if (sinPin != null) {
                        try {
                            if (abreBase(ruta, sinPin.databasePassphrase)) {
                                Registro.w(TAG, "La base estaba con la derivada sin PIN y el material con PIN: se termina aquel quitar PIN al reves")
                                SecureStorage.borrarAuxiliares(ruta)
                                val a = abrirAlmacenCifrado(ruta.absolutePath, sinPin.databasePassphrase)
                                try {
                                    a.cambiarPassphrase(claves.databasePassphrase)
                                } finally {
                                    a.cerrar()
                                }
                                return SecureStorage(abrirAlmacenCifrado(ruta.absolutePath, claves.databasePassphrase))
                            }
                        } finally {
                            sinPin.borrar()
                        }
                    }
                }
                Registro.e(TAG, "La identidad abre y la base no: estado roto (fallo 124)", e)
                throw ErrorDeAlmacen.BaseIlegible(conPin)
            }
        }

        // ---------------- Las salidas del estado roto (fallo 124, §7.9) ----------------

        private fun sello(): String = "ilegible-" + ahoraMs()

        /**
         * «Conservar mi identidad y empezar las conversaciones de cero»: la
         * base ilegible y sus auxiliares pasan a `privchat.db.ilegible-<ms>`
         * (no se borra: §7.9). La identidad, las prekeys, la direccion, el
         * material y los adjuntos se quedan; al volver a abrir nace una base
         * vacia. Devuelve el nombre al que se aparto, o null si no habia base.
         */
        fun apartarBase(dir: Fichero): String? = conCerrojo(dir) { apartarBaseSinCerrojo(dir, Fichero(dir, BASE + "." + sello())) }

        /** Mueve la base y sus auxiliares a [destino] (y `destino-wal`…). */
        private fun apartarBaseSinCerrojo(dir: Fichero, destino: Fichero): String? {
            val ruta = Fichero(dir, BASE)
            if (!ruta.exists()) return null
            for (sufijo in listOf("-wal", "-shm", "-journal")) {
                val f = Fichero(dir, BASE + sufijo)
                if (f.exists()) f.renameTo(Fichero(destino.absolutePath + sufijo))
            }
            if (!ruta.renameTo(destino)) throw IllegalStateException("No se pudo apartar la base")
            Registro.w(TAG, "Base apartada a ${destino.name}")
            return destino.name
        }

        /**
         * «Restaurar una copia»: hace falta una carpeta «sin identidad», asi
         * que TODO (base, identidad, prekeys, material, sello, semilla del
         * onion, diario, adjuntos, canales y mapas) pasa a `ilegible-<ms>/`
         * dentro de [dir], sin borrar nada. La copia trae su propia identidad.
         * Devuelve el nombre de la carpeta.
         */
        fun apartarParaRestaurar(dir: Fichero): String = conCerrojo(dir) {
            val carpeta = Fichero(dir, sello()).also { it.mkdirs() }
            apartarBaseSinCerrojo(dir, Fichero(carpeta, BASE))
            for (nombre in listOf("identity.bin", "prekeys.bin", MATERIAL, "tor_hsid.bin", "material.bin", DIARIO_PIN, SelladoPassphrase.FICHERO, "attachments", "canales", "directos", "mapas", AlmacenMonedero.CARPETA)) {
                val f = Fichero(dir, nombre)
                if (f.exists() && !f.renameTo(Fichero(carpeta, nombre))) throw IllegalStateException("No se pudo apartar $nombre")
            }
            Registro.w(TAG, "Identidad y material apartados a ${carpeta.name}")
            carpeta.name
        }

        /**
         * «Recuperar los archivos que se puedan» (el molde de Android,
         * `RecuperarArchivos`): con la base ilegible pero la clave de
         * contenido viva, los adjuntos que abren se copian a [destino]. Con el
         * nombre original si viaja dentro del adjunto; si no, `adjunto-N` con
         * la extension que diga su cabecera. Nunca escribe encima de nada.
         * Bloquea (Argon2id y lectura de todos los adjuntos): desde IO.
         */
        fun recuperarArchivos(dir: Fichero, sellado: Sellado, pin: String?, destino: Fichero): Recuperados {
            val claves = DatabaseKey(dir, sellado).derive(pin)
            try {
                destino.mkdirs()
                var n = 0
                var ok = 0
                var mal = 0
                Fichero(dir, "attachments").hijos()?.sortedBy { it.name }?.forEach { f ->
                    if (!f.isFile() || f.name.endsWith(".tmp") || f.name.endsWith(".rewrap") || f.name.endsWith(".antes")) return@forEach
                    n++
                    try {
                        if (f.length() <= EN_MEMORIA) {
                            val claro = abrirClaro(claves.contentKey, f).use { it.leerTodo() }
                            val decodificado = runCatching { AttachmentPayload.decode(claro) }.getOrNull()
                            val contenido = decodificado?.content ?: claro
                            val nombre = sanear(decodificado?.name) ?: ("adjunto-$n" + extension(contenido))
                            libre(destino, nombre).abrirEscritura().use { it.write(contenido, 0, contenido.size) }
                        } else {
                            abrirClaro(claves.contentKey, f).use { entrada ->
                                libre(destino, "adjunto-$n.bin").abrirEscritura().use { salida -> entrada.copiarA(salida) }
                            }
                        }
                        ok++
                    } catch (e: Exception) {
                        Registro.w(TAG, "Adjunto ${f.name.take(8)} no recuperado", e)
                        mal++
                    }
                }
                Registro.i(TAG, "Recuperados $ok de $n adjuntos; $mal no abren")
                return Recuperados(ok, mal)
            } finally {
                claves.borrar()
            }
        }

        private const val EN_MEMORIA = 32L * 1024 * 1024

        private fun abrirClaro(clave: ByteArray, f: Fichero) =
            if (ContentVault.esPorFragmentos(f)) ContentVault.leerV3(clave, f, 0, 0) else ContentVault.leer(clave, f)

        /** [nombre] en [dir], o `nombre-2`, `nombre-3`… si ya existe: nunca se escribe encima de nada. */
        private fun libre(dir: Fichero, nombre: String): Fichero {
            var f = Fichero(dir, nombre)
            var i = 2
            val punto = nombre.lastIndexOf('.').takeIf { it > 0 } ?: nombre.length
            while (f.exists()) {
                f = Fichero(dir, nombre.substring(0, punto) + "-" + i + nombre.substring(punto))
                i++
            }
            return f
        }

        private fun sanear(nombre: String?): String? {
            // Los controles con un rango explicito y no `\p{Cntrl}`: el mismo
            // codigo corre en el iPhone (Kotlin/Native) y alli no se ha probado.
            val limpio = nombre?.trim()?.replace(Regex("[/\\\\:*?\"<>|\u0000-\u001F\u007F]"), "_")?.take(120)
            return limpio?.takeIf { it.isNotBlank() && it != "." && it != ".." }
        }

        private fun extension(b: ByteArray): String = when {
            b.size >= 3 && b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte() && b[2] == 0xFF.toByte() -> ".jpg"
            b.size >= 8 && b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'N'.code.toByte() && b[3] == 'G'.code.toByte() -> ".png"
            b.size >= 4 && b[0] == '%'.code.toByte() && b[1] == 'P'.code.toByte() && b[2] == 'D'.code.toByte() && b[3] == 'F'.code.toByte() -> ".pdf"
            b.size >= 4 && b[0] == 'O'.code.toByte() && b[1] == 'g'.code.toByte() && b[2] == 'g'.code.toByte() && b[3] == 'S'.code.toByte() -> ".ogg"
            b.size >= 12 && b[4] == 'f'.code.toByte() && b[5] == 't'.code.toByte() && b[6] == 'y'.code.toByte() && b[7] == 'p'.code.toByte() -> ".mp4"
            else -> ".bin"
        }

        // ---------------- Los temporales con material en claro (O89) ----------------
        //
        // Una mudanza o una copia que se cortan porque el proceso muere (se
        // cierra a la fuerza, se va la luz, iOS la mata) dejan en la carpeta
        // del perfil lo que estaban extrayendo o escribiendo, y eso lleva la
        // identidad sin la capa del aparato y el material de la clave EN
        // CLARO. Quien los usa los tritura al acabar o al fallar; esto es para
        // cuando no llego a hacerlo. Se trituran al abrir el almacen (con el
        // cerrojo ya tomado, antes de nada), al entrar en la pantalla de
        // entrada del PC ([limpiarRestauracionCortada]), antes de restaurar y
        // al deshacer una restauracion. Nunca mientras otro los usa: siempre
        // con el cerrojo de la carpeta.

        /** Donde se extrae una mudanza al importarla (`MudanzaPc.kt`): identidad y material en claro. */
        const val TEMPORAL_MUDANZA = "mudanza_tmp"

        /** La instantanea de la base mientras se escribe una mudanza (`MudanzaPc.kt`). */
        const val INSTANTANEA_MUDANZA = "mudanza_base.tmp"

        /** Donde se extrae una copia al restaurarla (`restaurarEnLimpio`, CopiaPc.kt): identidad y material. */
        const val TEMPORAL_RESTAURAR = "copia_tmp"

        /** Donde se extrae una copia en el modo «completar» (CopiaPc.kt): identidad y material de la copia. */
        const val TEMPORAL_COMPLETAR = "copia_completar"

        /**
         * Todo lo que puede quedar. `copia_cache/copia_tmp` es el de la copia
         * periodica (`GestorCopia`), que lo borraba sin triturar en la
         * siguiente copia. `copia_previa.db` NO: es la instantanea para
         * deshacer un «completar» y tiene que durar.
         */
        private fun temporales(dir: Fichero): List<Fichero> =
            listOf(TEMPORAL_MUDANZA, TEMPORAL_RESTAURAR, TEMPORAL_COMPLETAR).map { Fichero(dir, it) } +
                Fichero(Fichero(dir, "copia_cache"), "copia_tmp") +
                listOf("", "-journal", "-wal", "-shm").map { Fichero(dir, INSTANTANEA_MUDANZA + it) }

        /** true si en [dir] queda alguno de los temporales de una mudanza o una copia. */
        fun hayTemporales(dir: Fichero): Boolean = temporales(dir).any { it.exists() }

        /** Con el cerrojo de la carpeta ya tomado: nadie puede estar usandolos. Devuelve cuantos habia. */
        private fun triturarTemporalesSinCerrojo(dir: Fichero): Int {
            var n = 0
            for (f in temporales(dir)) {
                if (!f.exists()) continue
                n++
                runCatching { if (f.isDirectory()) SecureDelete.wipeDirectory(f) else SecureDelete.wipe(f) }
                    .onFailure { Registro.w(TAG, "No se pudo triturar el temporal ${f.name}", it) }
            }
            if (n > 0) Registro.w(TAG, "Temporales de una mudanza o una copia cortada, triturados: $n")
            return n
        }

        /**
         * Tritura los temporales de [dir] si los hay. Toma el cerrojo de la
         * carpeta: si otra ventana la tiene abierta (y puede estar usandolos
         * ahora mismo), no toca nada y devuelve 0; los triturara quien la abra
         * despues. Devuelve cuantos habia.
         */
        fun limpiarTemporales(dir: Fichero): Int {
            if (!hayTemporales(dir)) return 0
            val real = tomarCerrojoDeCarpeta(Fichero(dir, CERROJO)) ?: return 0
            try {
                return triturarTemporalesSinCerrojo(dir)
            } finally {
                real.soltar()
            }
        }

        // ---------------- La restauracion con marca (2.24.1) ----------------

        /**
         * Restaura una copia en [dir] con la marca de «restauracion en curso»
         * ([ColocadorDeDirectorio.MARCA_RESTAURANDO]) y el cerrojo de la
         * carpeta tomados, como una operacion de claves. Si [bloque] lanza, se
         * deshace aqui; si el proceso muere, lo deshace el siguiente arranque.
         */
        fun <T> restaurando(dir: Fichero, bloque: () -> T): T = OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.RESTAURAR) { _ ->
            conCerrojo(dir) {
                triturarTemporalesSinCerrojo(dir)
                ColocadorDeDirectorio.marcarRestaurando(dir)
                val r = try {
                    bloque()
                } catch (e: Throwable) {
                    deshacerRestauracion(dir)
                    throw e
                }
                ColocadorDeDirectorio.terminarRestauracion(dir)
                r
            }
        }

        /**
         * Si en [dir] hay una restauracion cortada, la deshace y devuelve
         * true. Para la pantalla de entrada, antes de decidir si hay perfil.
         * No hace nada si otra ventana tiene la carpeta (puede estar
         * restaurando ahora mismo).
         */
        fun limpiarRestauracionCortada(dir: Fichero): Boolean {
            // Antes de nada y aunque no haya restauracion cortada: una mudanza
            // o una copia que murieron a mitad dejan material en claro (O89).
            limpiarTemporales(dir)
            if (!ColocadorDeDirectorio.restauracionCortada(dir)) return false
            val real = tomarCerrojoDeCarpeta(Fichero(dir, CERROJO)) ?: return false
            try {
                if (!ColocadorDeDirectorio.restauracionCortada(dir)) return false
                deshacerRestauracion(dir)
                return true
            } finally {
                real.soltar()
            }
        }

        /** Con el cerrojo ya tomado: si hay restauracion cortada, se deshace y se dice. */
        private fun deshacerSiRestauracionCortada(dir: Fichero) {
            if (!ColocadorDeDirectorio.restauracionCortada(dir)) return
            deshacerRestauracion(dir)
            throw ErrorDeAlmacen.RestauracionCortada()
        }

        private fun deshacerRestauracion(dir: Fichero) {
            Registro.w(TAG, "Una restauracion de copia se quedo a medias: se deshace")
            triturarTemporalesSinCerrojo(dir)
            ColocadorDeDirectorio.deshacer(dir)
            SelladoPassphrase.destruirTodo(dir)
            ColocadorDeDirectorio.terminarRestauracion(dir)
        }

        private fun <T> conCerrojo(dir: Fichero, bloque: () -> T): T {
            val cerrojo = tomarCerrojo(dir)
            try {
                return bloque()
            } finally {
                cerrojo.soltar()
            }
        }

        private fun tomarCerrojo(dir: Fichero): Cerrojo {
            dir.mkdirs()
            val real = tomarCerrojoDeCarpeta(Fichero(dir, CERROJO)) ?: throw ErrorDeAlmacen.YaAbiertoEnOtraVentana(dir)
            return Cerrojo(real)
        }

        /**
         * La migracion de B-6, igual que en el bot: si la base viene de una 2.3
         * sigue cifrada con el secreto de dispositivo en crudo y se recifra una
         * sola vez. Un escritorio recien estrenado **no paga nada**: nace en
         * v3. Esta aqui porque una identidad traida por mudanza desde un
         * telefono con 2.3 si lo necesita.
         */
        private fun migrarBaseALaClaveDerivada(dir: Fichero, claves: DatabaseKey, derivada: CharArray) {
            val cruda = claves.passphraseCruda() ?: return
            val fichero = Fichero(dir, BASE)
            try {
                if (fichero.isFile()) {
                    Registro.i(TAG, "Recifrando la base con la clave derivada (una sola vez)")
                    val (almacen, recifrada) = ClaveBaseDerivada.abrirMigrando(derivada, cruda) {
                        abrirAlmacenCifrado(fichero.absolutePath, it)
                    }
                    almacen.cerrar()
                    if (recifrada) Registro.i(TAG, "Base recifrada")
                }
                claves.commitDerivada()
            } finally {
                cruda.fill(' ')
            }
        }
    }
}
