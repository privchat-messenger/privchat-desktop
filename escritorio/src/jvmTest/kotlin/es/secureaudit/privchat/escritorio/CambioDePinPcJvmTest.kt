package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.storage.CambioDePin
import es.secureaudit.p2pmsg.storage.Copia
import es.secureaudit.p2pmsg.storage.DatabaseKey
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.p2pmsg.storage.SinEspacioParaCambiarElPin
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.DestinoCarpeta
import es.secureaudit.privchat.copia.FuentesCopiaDeDirectorio
import es.secureaudit.privchat.copia.GestorCopia
import es.secureaudit.privchat.copia.Restaurador
import es.secureaudit.privchat.copia.ResultadoCopia
import es.secureaudit.privchat.escritorio.PerfilDePruebaPin.PIN
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * El cambio de PIN todo o nada en el escritorio y el iPhone (fallo 124,
 * 2.24.1), con el almacén de verdad (`AlmacenEscritorio`, SQLCipher por JDBC)
 * y un sellado del aparato de prueba. Lo que se fija:
 *
 * 1. cuatro «Activar» a la vez con el mismo PIN = un solo cambio;
 * 2. un corte en cada fase, al poner y al quitar: el siguiente arranque, que
 *    primero mira si hace falta PIN como la app, deja todo legible; sin el
 *    PIN, o con uno equivocado, no toca nada;
 * 3. sin espacio, se dice y no se toca nada;
 * 4. quitar y volver a poner;
 * 5. el estado roto: la identidad abre y la base no → [ErrorDeAlmacen.BaseIlegible],
 *    nunca «PIN incorrecto», y sus salidas (apartar la base, apartar todo,
 *    recuperar adjuntos), en el teléfono y en el PC;
 * 6. la restauración de una copia con PIN en un PC, cortada a mitad del paso
 *    a modo sin PIN: el arranque la deshace entera.
 */
class CambioDePinPcJvmTest {

    private lateinit var raiz: File
    private lateinit var aparato: SelladoDePrueba
    private val ADJ = 12
    private val BYTES = 70_000

    @Before
    fun preparar() {
        raiz = Files.createTempDirectory("pinpc").toFile()
        aparato = SelladoDePrueba(File(raiz, "aparato.key"))
    }

    @After
    fun limpiar() {
        raiz.deleteRecursively()
    }

    private fun nuevo(nombre: String = "perfil", conPin: Boolean = false): File {
        val dir = File(raiz, nombre)
        AlmacenEscritorio.estrenarConDispositivo(dir, aparato).use { a ->
            PerfilDePruebaPin.sembrar(a, ADJ, BYTES)
            if (conPin) a.ponerPin(PIN)
        }
        return dir
    }

    /** Como arranca la app: si el material pide PIN, con el PIN; si no, sin él. */
    private fun abrirComoLaApp(dir: File): AlmacenEscritorio =
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, if (AlmacenEscritorio.pinActivo(dir, aparato)) PIN else null)

    // ---------------- 1. La persona impaciente ----------------

    @Test
    fun cuatroPonerPinALaVezConElMismoPinHacenUnSoloCambio() {
        val dir = nuevo()
        val peer: String
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).use { a ->
            peer = a.identity.peerId
            val rechazados = CountDownLatch(3)
            // El que entra espera dentro (tras el diario) a que los otros tres lleguen y sean rechazados.
            val ganchos = object : CambioDePin.Ganchos {
                override fun trasDiario() { rechazados.await(30, TimeUnit.SECONDS) }
            }
            val bien = AtomicInteger()
            val enCurso = AtomicInteger()
            val otros = ConcurrentLinkedQueue<Throwable>()
            val salida = CountDownLatch(1)
            val hilos = (1..4).map {
                Thread {
                    salida.await()
                    try {
                        a.ponerPin(PIN, ganchos = ganchos)
                        bien.incrementAndGet()
                    } catch (e: OperacionDeClaves.OperacionEnCurso) {
                        assertEquals(OperacionDeClaves.Tipo.PONER_PIN, e.tipo)
                        enCurso.incrementAndGet()
                        rechazados.countDown()
                    } catch (e: Throwable) {
                        otros.add(e)
                    }
                }
            }
            hilos.forEach { it.start() }
            salida.countDown()
            hilos.forEach { it.join(120_000) }
            assertEquals(emptyList<Throwable>(), otros.toList())
            assertEquals("un solo cambio", 1, bien.get())
            assertEquals("los otros tres, rechazados con OperacionEnCurso", 3, enCurso.get())
            assertTrue(a.comprobarPin(PIN))
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
        }
        assertTrue(AlmacenEscritorio.pinActivo(dir, aparato))
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a ->
            assertEquals(peer, a.identity.peerId)
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
        }
    }

    // ---------------- 2. Un corte en cada fase ----------------

    @Test
    fun ponerElPinCortadoEnCadaFaseSeRecuperaAlArrancar() {
        for (fase in FaseDeCorte.AL_PONER) cortarYRecuperar(poner = true, fase = fase)
    }

    @Test
    fun quitarElPinCortadoEnCadaFaseSeRecuperaAlArrancar() {
        for (fase in FaseDeCorte.AL_QUITAR) cortarYRecuperar(poner = false, fase = fase)
    }

    private fun cortarYRecuperar(poner: Boolean, fase: FaseDeCorte) {
        val nombre = (if (poner) "poner-" else "quitar-") + fase.name.lowercase()
        val dir = nuevo(nombre, conPin = !poner)
        val peer: String
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, if (poner) null else PIN).use { a ->
            peer = a.identity.peerId
            val ganchos = ganchosQueMuerenEn(fase) { donde -> throw CambioDePin.Muerte(donde) }
            try {
                if (poner) a.ponerPin(PIN, ganchos = ganchos) else a.quitarPin(ganchos = ganchos)
                fail("$nombre: tenia que morir")
            } catch (e: CambioDePin.Muerte) {
            }
        }
        assertTrue("$nombre: el diario sigue ahi tras la muerte", File(dir, "pin_cambio.bin").exists())

        // El lado que manda es el del material: el nuevo solo si se llego a conmutar.
        val conPinAhora = if (fase.conmutado) poner else !poner
        assertEquals("$nombre: el material pide PIN", conPinAhora, AlmacenEscritorio.pinActivo(dir, aparato))
        if (conPinAhora) {
            // Sin el PIN, o con otro, el arranque NO toca nada: ni la recuperacion corre.
            val antes = PerfilDePruebaPin.huella(dir)
            try {
                AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).close()
                fail("$nombre: sin PIN no puede abrir")
            } catch (e: ErrorDeAlmacen.HaceFaltaPin) {
            }
            try {
                AlmacenEscritorio.abrirConDispositivo(dir, aparato, "1111").close()
                fail("$nombre: con otro PIN no puede abrir")
            } catch (e: ErrorDeAlmacen.PinIncorrecto) {
            }
            assertEquals("$nombre: sin PIN o con otro no se toca nada", antes, PerfilDePruebaPin.huella(dir))
        }
        abrirComoLaApp(dir).use { a ->
            assertEquals("$nombre: misma identidad", peer, a.identity.peerId)
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
            if (conPinAhora) assertTrue(a.comprobarPin(PIN))
        }
        // Y el siguiente cambio funciona (el diario quedo cerrado).
        abrirComoLaApp(dir).use { a ->
            if (conPinAhora) a.quitarPin() else a.ponerPin(PIN)
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
        }
        abrirComoLaApp(dir).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
    }

    /**
     * La muerte a mitad de la copia previa de la base (09-11, autoprueba con
     * muerte real): lo escrito hasta entonces no puede acabar encima de la base
     * buena. Con 0 bytes, la restauración dejaba una base vacía sin ningún error.
     */
    @Test
    fun unaCopiaPreviaDeLaBaseSinTerminarSeTiraYLaBaseQuedaIntacta() {
        for (poner in listOf(true, false)) for (bytes in listOf(0, 65_536)) {
            val nombre = "copia-previa-" + (if (poner) "poner-" else "quitar-") + bytes
            val dir = nuevo(nombre, conPin = !poner)
            val entera = File(dir, "privchat.db").readBytes()
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, if (poner) null else PIN).use { a ->
                val ganchos = ganchosQueMuerenEn(FaseDeCorte.DIARIO) { donde -> throw CambioDePin.Muerte(donde) }
                try {
                    if (poner) a.ponerPin(PIN, ganchos = ganchos) else a.quitarPin(ganchos = ganchos)
                    fail("$nombre: tenia que morir")
                } catch (e: CambioDePin.Muerte) {
                }
            }
            File(dir, "privchat.db.antes.tmp").writeBytes(entera.copyOf(bytes))
            abrirComoLaApp(dir).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
        }
    }

    /** La clave del monedero se recifra como la identidad: sus `.rewrap` cortados tampoco se quedan. */
    @Test
    fun losRestosDelRecifradoDeLaClaveDelMonederoSeRecogenAlArrancar() {
        val dir = nuevo("monedero-restos", conPin = true)
        for (sufijo in listOf(".rewrap", ".tmp.rewrap")) File(dir, "monero/monedero.clave$sufijo").writeBytes(byteArrayOf(1, 2, 3))
        abrirComoLaApp(dir).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
    }

    // ---------------- 3. Sin espacio ----------------

    @Test
    fun sinEspacioSeDiceYNoSeTocaNada() {
        val dir = nuevo()
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).use { a ->
            a.espacioLibrePrueba = { 1L }
            val antes = PerfilDePruebaPin.huella(dir)
            try {
                a.ponerPin(PIN)
                fail("sin espacio no puede poner el PIN")
            } catch (e: SinEspacioParaCambiarElPin) {
                assertTrue("dice cuanto falta", e.faltanBytes > 0)
            }
            assertEquals("no se toco ni un byte", antes.filterKeys { !it.startsWith(AlmacenEscritorio.BASE) }, PerfilDePruebaPin.huella(dir).filterKeys { !it.startsWith(AlmacenEscritorio.BASE) })
            assertFalse(File(dir, "pin_cambio.bin").exists())
            assertFalse(a.material().pinEnabled())
            assertEquals("la operacion se solto", null, OperacionDeClaves.enCurso())
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
        }
        assertFalse(AlmacenEscritorio.pinActivo(dir, aparato))
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
    }

    // ---------------- 4. Quitar y volver a poner ----------------

    @Test
    fun quitarYVolverAPonerElPin() {
        val dir = nuevo()
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, null).use { a ->
            a.ponerPin(PIN)
            a.material().setPanicPin("9999")
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
        }
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a ->
            assertTrue(a.material().hasPanicPin())
            a.quitarPin()
            assertFalse("el de panico se va con el PIN", a.material().hasPanicPin())
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
            // Sin cerrar la sesion: las prekeys ya escriben con la clave nueva.
            a.ponerPin("1357")
            PerfilDePruebaPin.comprobar(a, ADJ, BYTES)
            assertTrue(a.comprobarPin("1357"))
            assertFalse(a.comprobarPin(PIN))
        }
        try {
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).close()
            fail("el PIN viejo ya no abre")
        } catch (e: ErrorDeAlmacen.PinIncorrecto) {
        }
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, "1357").use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
    }

    // ---------------- 5. El estado roto ----------------

    /** La base pasa a estar cifrada con una clave que nadie sabe derivar: lo que dejaba el fallo 124. */
    private fun romperLaBase(dir: File, passphraseActual: CharArray) {
        val ruta = File(dir, AlmacenEscritorio.BASE)
        SecureStorageDePrueba.recifrar(ruta, passphraseActual, "una clave que nadie sabe".toCharArray())
    }

    @Test
    fun telefonoConElPinBuenoYLaBaseIlegibleEsElEstadoRotoNoPinIncorrecto() {
        val dir = nuevo(conPin = true)
        val peer = AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { it.identity.peerId }
        romperLaBase(dir, DatabaseKey(dir, aparato).derive(PIN).databasePassphrase)
        try {
            AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).close()
            fail("con la base ilegible no puede abrir")
        } catch (e: ErrorDeAlmacen.BaseIlegible) {
            assertTrue(e.conPin)
        }
        // «Recuperar los archivos que se puedan»: abren todos, con su nombre.
        val destino = File(raiz, "recuperados")
        val r = AlmacenEscritorio.recuperarArchivos(dir, aparato, PIN, destino)
        assertEquals(AlmacenEscritorio.Recuperados(ADJ, 0), r)
        assertTrue(File(destino, "foto-0.jpg").readBytes().contentEquals(PerfilDePruebaPin.contenido(0, BYTES)))
        // Dos veces: nunca encima de lo que ya hay.
        AlmacenEscritorio.recuperarArchivos(dir, aparato, PIN, destino)
        assertTrue(File(destino, "foto-0-2.jpg").exists())
        // «Conservar mi identidad»: la base se aparta (no se borra) y nace una vacia.
        val apartada = AlmacenEscritorio.apartarBase(dir)!!
        assertTrue(File(dir, apartada).exists())
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a ->
            assertEquals("la misma identidad", peer, a.identity.peerId)
            assertEquals("la base es nueva", null, a.storage.getSetting("prueba_pin"))
        }
    }

    @Test
    fun pcConLaFraseBuenaYLaBaseIlegibleEsElEstadoRotoYRestaurarApartaTodo() {
        val dir = File(raiz, "pc")
        val frase = "una frase larga de prueba para el estado roto".toCharArray()
        AlmacenEscritorio.estrenar(dir, frase.copyOf()).use { a -> PerfilDePruebaPin.sembrar(a, ADJ, BYTES) }
        val sellado = SelladoPassphrase.abrir(dir, frase.copyOf())
        romperLaBase(dir, DatabaseKey(dir, sellado).derive(null).databasePassphrase)
        try {
            AlmacenEscritorio.abrir(dir, frase.copyOf()).close()
            fail("con la base ilegible no puede abrir")
        } catch (e: ErrorDeAlmacen.BaseIlegible) {
            assertFalse(e.conPin)
        }
        assertEquals(AlmacenEscritorio.Recuperados(ADJ, 0), AlmacenEscritorio.recuperarArchivos(dir, sellado, null, File(raiz, "rec-pc")))
        // «Restaurar una copia»: todo a un lado, nada borrado, y la carpeta queda para estrenar o restaurar.
        val carpeta = AlmacenEscritorio.apartarParaRestaurar(dir)
        assertFalse(AlmacenEscritorio.existe(dir))
        for (n in listOf("identity.bin", "prekeys.bin", "db_key.bin", "sello.bin", AlmacenEscritorio.BASE, "attachments")) {
            assertTrue("$n apartado", File(File(dir, carpeta), n).exists())
        }
        AlmacenEscritorio.estrenar(dir, "otra frase larga para empezar de nuevo aqui".toCharArray()).close()
    }

    @Test
    fun unQuitarPinViejoCortadoTrasElRekeySeTerminaAlAbrir() {
        // Base con la derivada SIN PIN y material CON PIN: lo que dejaba un
        // «quitar el PIN» de la 2.24.0 o anterior cortado tras el `rekey`.
        val dir = nuevo(conPin = true)
        val material = DatabaseKey(dir, aparato)
        SecureStorageDePrueba.recifrar(File(dir, AlmacenEscritorio.BASE), material.derive(PIN).databasePassphrase, material.prepareWithoutPin().databasePassphrase)
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a -> PerfilDePruebaPin.comprobar(a, ADJ, BYTES) }
    }

    // ---------------- 6. La restauración cortada en un PC ----------------

    private val FRASE_COPIA = "abeja abril acero agua ala alba alto ambar ancla arbol arena arroz avena"

    /** Una copia de un teléfono con PIN, hecha por su `GestorCopia`. */
    private fun copiaDeUnTelefonoConPin(): File {
        val dir = nuevo("telefono-origen", conPin = true)
        val carpeta = File(raiz, "pendrive").also { it.mkdirs() }
        // Sin direccion no hay copia (`SinDireccionAun`): una semilla del onion de mentira.
        File(dir, "tor_hsid.bin").writeBytes(ByteArray(64) { 9 })
        AlmacenEscritorio.abrirConDispositivo(dir, aparato, PIN).use { a ->
            val gestor = GestorCopia(
                a.storage,
                FuentesCopiaDeDirectorio(dir, a.sellado, a.storage, { a.claves }, a.identity.peerId, "iphone", "prueba", ::abrirAlmacenCifrado),
                File(dir, "copia_cache"),
            )
            gestor.ajustes.publica = Copia.derivar(FRASE_COPIA, ByteArray(16) { 1 }, Copia.ParametrosKdf(8 * 1024, 1, 1)).publica
            gestor.ajustes.carpeta = carpeta.absolutePath
            val r = gestor.hacer(DestinoCarpeta(carpeta), forzar = true)
            assertTrue("$r", r is ResultadoCopia.Hecha)
            return File(carpeta, (r as ResultadoCopia.Hecha).nombre)
        }
    }

    @Test
    fun unaRestauracionEnUnPcCortadaAMitadDelPasoSinPinSeDeshaceAlArrancar() {
        val copia = copiaDeUnTelefonoConPin()
        for (fase in listOf(FaseDeCorte.ADJUNTOS_PREVIOS, FaseDeCorte.BASES, FaseDeCorte.TRAS_CONMUTAR)) {
            val dir = File(raiz, "pc-restaurado-${fase.name.lowercase()}").also { it.mkdirs() }
            val fraseNueva = "la frase nueva del pc restaurado de prueba".toCharArray()
            // Lo que hace `restaurarEnLimpio`, sin el `catch` que deshace: aqui el proceso «muere».
            ColocadorDeDirectorio.marcarRestaurando(dir)
            val temporal = File(dir, "copia_tmp")
            val manifiesto = copia.inputStream().use { Restaurador.extraer(it, FRASE_COPIA, temporal) }
            val sellado = SelladoPassphrase.crear(dir, fraseNueva.copyOf(), 32 * 1024, 1)
            ColocadorDeDirectorio.colocar(dir, temporal, manifiesto, sellado, PIN, ::abrirAlmacenCifrado)
            try {
                ColocadorDeDirectorio.quitarPinTrasColocar(dir, sellado, PIN, ganchosQueMuerenEn(fase) { throw CambioDePin.Muerte(it) }, ::abrirAlmacenCifrado)
                fail("tenia que morir en $fase")
            } catch (e: CambioDePin.Muerte) {
            }
            Restaurador.triturar(temporal)
            assertTrue(ColocadorDeDirectorio.restauracionCortada(dir))
            // El arranque: la pantalla de entrada lo deshace antes de mirar si hay perfil.
            assertTrue(AlmacenEscritorio.limpiarRestauracionCortada(dir))
            assertFalse("$fase: no queda perfil", AlmacenEscritorio.existe(dir))
            for (n in listOf("identity.bin", "prekeys.bin", "db_key.bin", "pin_cambio.bin", "sello.bin", AlmacenEscritorio.BASE, AlmacenEscritorio.BASE + ".antes", "identity.bin.tmp")) {
                assertFalse("$fase: $n no queda", File(dir, n).exists())
            }
            assertFalse(ColocadorDeDirectorio.restauracionCortada(dir))
        }
        // Si quien abre es `abrir` (sin pasar por la pantalla), tambien lo deshace y lo dice.
        val dir = File(raiz, "pc-restaurado-abrir").also { it.mkdirs() }
        val frase = "la frase nueva del pc restaurado de prueba".toCharArray()
        ColocadorDeDirectorio.marcarRestaurando(dir)
        SelladoPassphrase.crear(dir, frase.copyOf(), 32 * 1024, 1)
        try {
            AlmacenEscritorio.abrir(dir, frase.copyOf()).close()
            fail("una restauracion cortada no se abre")
        } catch (e: ErrorDeAlmacen.RestauracionCortada) {
        }
        assertFalse(AlmacenEscritorio.existe(dir))
    }

    @Test
    fun unaRestauracionConMarcaQueTerminaBienSeAbreConLaFraseNueva() {
        val copia = copiaDeUnTelefonoConPin()
        val dir = File(raiz, "pc-restaurado").also { it.mkdirs() }
        val fraseNueva = "la frase nueva del pc restaurado de prueba".toCharArray()
        val temporal = File(dir, "copia_tmp")
        AlmacenEscritorio.restaurando(dir) {
            val manifiesto = copia.inputStream().use { Restaurador.extraer(it, FRASE_COPIA, temporal) }
            val sellado = SelladoPassphrase.crear(dir, fraseNueva.copyOf(), 32 * 1024, 1)
            ColocadorDeDirectorio.colocar(dir, temporal, manifiesto, sellado, PIN, ::abrirAlmacenCifrado)
            ColocadorDeDirectorio.quitarPinTrasColocar(dir, sellado, PIN, ::abrirAlmacenCifrado)
        }
        Restaurador.triturar(temporal)
        assertFalse(ColocadorDeDirectorio.restauracionCortada(dir))
        AlmacenEscritorio.abrir(dir, fraseNueva.copyOf()).use { a ->
            assertFalse("el PC no tiene modo PIN", a.material().pinEnabled())
            assertEquals("vale", a.storage.getSetting("prueba_pin"))
            // El monedero de la copia abre en el PC aunque la clave de contenido cambió
            // al quitar el PIN (docs/diseno-monedero-monero.md §16, hueco 1).
            PerfilDePruebaPin.comprobarMonedero(a)
            PerfilDePruebaPin.assertSinRestos(dir)
        }
        // Y si el bloque lanza, se deshace en el acto.
        val otro = File(raiz, "pc-restaurado-falla").also { it.mkdirs() }
        try {
            AlmacenEscritorio.restaurando(otro) {
                SelladoPassphrase.crear(otro, fraseNueva.copyOf(), 32 * 1024, 1)
                error("algo falla a mitad")
            }
            fail("tenia que lanzar")
        } catch (e: IllegalStateException) {
        }
        assertFalse(AlmacenEscritorio.existe(otro))
        assertFalse(ColocadorDeDirectorio.restauracionCortada(otro))
    }
}

/** Recifrar un fichero de base cerrado, para fabricar los estados que se prueban. */
object SecureStorageDePrueba {
    fun recifrar(ruta: File, de: CharArray, a: CharArray) {
        es.secureaudit.p2pmsg.storage.SecureStorage.borrarAuxiliares(ruta)
        val al = abrirAlmacenCifrado(ruta.absolutePath, de)
        try {
            al.cambiarPassphrase(a)
        } finally {
            al.cerrar()
        }
    }
}
