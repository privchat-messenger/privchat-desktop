package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.escribirBytes
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.crypto.IdentityKeyPair
import es.secureaudit.p2pmsg.monero.AlmacenMonedero
import es.secureaudit.p2pmsg.storage.ContentVault
import es.secureaudit.p2pmsg.storage.Mudanza
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ErrorDeAlmacen
import es.secureaudit.privchat.escritorio.GestorMalla
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList

/**
 * La mudanza en la común (O40 de docs/diseno-apariencia.md, MudanzaPc.kt) con
 * almacenes de verdad: se exporta de uno y se importa en otro, y lo que importa
 * es lo de docs/diseno-mudanza-identidad.md —**la misma identidad** (huella y
 * peer_id), la misma dirección, los contactos y el monedero entero— y que **el
 * aparato viejo queda parado**, también al volver a abrirlo.
 *
 * Dos sentidos: un teléfono con PIN (aparato + PIN, lo que usa el iPhone y lo
 * que trae siempre Android) hacia un PC, que no tiene modo PIN; y un PC hacia
 * un teléfono. Sin Tor: la semilla del onion se siembra a mano, cifrada como
 * la deja arti (con la clave de dirección).
 */
class MudanzaPcTest {

    /** El Llavero del iPhone, en memoria (el mismo de DefensasConPinTest). */
    private class SelladoEnMemoria : Sellado {
        private val claves = mutableMapOf<String, ByteArray>()
        override fun sellar(alias: String, claro: ByteArray): ByteArray =
            CryptoPrimitives.aeadEncrypt(claves.getOrPut(alias) { CryptoPrimitives.randomBytes(32) }, alias.encodeToByteArray(), claro)
        override fun abrir(alias: String, sellado: ByteArray): ByteArray {
            val clave = claves[alias] ?: throw VaultUnavailableException("sin clave para $alias")
            return try {
                CryptoPrimitives.aeadDecrypt(clave, alias.encodeToByteArray(), sellado)
            } catch (e: Exception) {
                throw VaultUnavailableException("no abre $alias", e)
            }
        }
        override fun existe(alias: String): Boolean = alias in claves
        override fun destruir(alias: String) { claves.remove(alias) }
    }

    private val PIN = "2468"
    private val FRASE = "frase de paso del fichero"
    private val FRASE_PC = "abeja rio nube ancla musgo lento"
    private val FRASE_NUEVA = "trigo lago vela cobre nido manso"

    private fun carpeta(nombre: String) = Fichero(Files.createTempDirectory(nombre).toFile().absolutePath)

    private inline fun <reified T : Throwable> lanza(bloque: () -> Unit): T {
        try {
            bloque()
        } catch (e: Throwable) {
            if (e is T) return e
            throw AssertionError("se esperaba ${T::class.simpleName} y salio ${e::class.simpleName}", e)
        }
        fail("se esperaba ${T::class.simpleName} y no lanzo nada")
        throw IllegalStateException()
    }

    /** Lo que el aparato viejo tiene y el nuevo tiene que traer. */
    private class Sembrado(val semilla: ByteArray, val contacto: String, val claveMonedero: ByteArray, val keysMonedero: ByteArray)

    private fun sembrar(almacen: AlmacenEscritorio, s: ServiciosEscritorio): Sembrado {
        // La semilla del onion, cifrada como la deja arti: con la clave de dirección.
        val semilla = CryptoPrimitives.randomBytes(32)
        Fichero(almacen.dir, "tor_hsid.bin").escribirBytes(ContentVault.wrap(almacen.claveDireccion(), semilla))
        val otro = IdentityKeyPair.generate()
        s.ajustes.upsertContact(otro.peerId, "Ana", null, otro.publicBundle(), false)
        // El monedero: su clave con la capa de contenido, wallet2 tal cual.
        val monedero = Fichero(almacen.dir, AlmacenMonedero.CARPETA).also { it.mkdirs() }
        val clave = CryptoPrimitives.randomBytes(32)
        Fichero(monedero, AlmacenMonedero.CLAVE).escribirBytes(ContentVault.wrap(almacen.contentKey, clave))
        val keys = CryptoPrimitives.randomBytes(1500)
        Fichero(monedero, AlmacenMonedero.MONEDERO + ".keys").escribirBytes(keys)
        return Sembrado(semilla, otro.peerId, clave, keys)
    }

    /** El aparato nuevo es el mismo: identidad, dirección, contactos y monedero. */
    private fun comprobarTraido(nuevo: AlmacenEscritorio, huella: String, peerId: String, sembrado: Sembrado) {
        assertEquals("la huella", huella, nuevo.identity.publicBundle().fingerprint())
        assertEquals("el peer_id", peerId, nuevo.identity.peerId)
        assertArrayEquals(
            "la semilla del onion abre con la clave de dirección del aparato nuevo: la misma dirección",
            sembrado.semilla, ContentVault.unwrap(nuevo.claveDireccion(), Fichero(nuevo.dir, "tor_hsid.bin").leerBytes()),
        )
        assertTrue("los contactos", nuevo.storage.listContacts().any { it.peerId == sembrado.contacto })
        assertArrayEquals(
            "la clave del monedero abre con la clave de contenido del aparato nuevo",
            sembrado.claveMonedero, ContentVault.unwrap(nuevo.contentKey, Fichero(nuevo.dir, "monero/monedero.clave").leerBytes()),
        )
        assertArrayEquals("wallet2 tal cual", sembrado.keysMonedero, Fichero(nuevo.dir, "monero/monedero.keys").leerBytes())
    }

    @Test
    fun deUnTelefonoConPinAUnPc() {
        val dirA = carpeta("mudanza-tel")
        val aparato = SelladoEnMemoria()
        val almacenA = AlmacenEscritorio.estrenarConDispositivo(dirA, aparato)
        val viejo = ServiciosEscritorio(almacenA)
        viejo.ponerPin(PIN)
        val sembrado = sembrar(almacenA, viejo)
        val huella = viejo.miHuella()
        val peerId = viejo.engine.peerId
        val fichero = Fichero(carpeta("mudanza-fichero"), "privchat.privchat-mudanza")

        // Un PIN equivocado no exporta, no escribe nada y no para nada.
        lanza<ErrorDeAlmacen.PinIncorrecto> { exportarMudanza(viejo, "1357", FRASE.toCharArray(), true, fichero) }
        assertFalse(fichero.exists())
        assertFalse(viejo.paradoPorMudanza)
        assertNull(viejo.mudanzaExportadaEn())

        val bytes = exportarMudanza(viejo, PIN, FRASE.toCharArray(), true, fichero)
        assertTrue(bytes > 0)
        assertTrue(fichero.isFile())
        assertFalse("la instantánea de la base no se queda", Fichero(dirA, "mudanza_base.tmp").exists())

        // El viejo SE PARA: ni Tor, ni «En persona», y lo recuerda.
        assertTrue("parado", viejo.paradoPorMudanza)
        assertNotNull("marca de mudanza exportada", viejo.mudanzaExportadaEn())
        assertTrue(viejo.estadoTor.value is TorStatus.Stopped)
        assertFalse("«En persona» no se enciende", viejo.encenderEnPersona(sembrado.contacto, "cerca", 5))
        viejo.close()
        // Y sigue parado al volver a abrirlo: el arranque no enciende la red.
        val reabierto = ServiciosEscritorio(AlmacenEscritorio.abrirConDispositivo(dirA, aparato, PIN))
        try {
            assertTrue("sigue parado al reabrir", reabierto.paradoPorMudanza)
        } finally {
            reabierto.close()
        }

        // Lo que hay dentro, sin escribir nada; con otra frase, no abre.
        val m = mirarMudanza(fichero, FRASE)
        assertEquals(peerId.take(8), m.peerId)
        assertTrue(m.conMensajes)
        val nombres = m.ficheros.map { it.nombre }.toSet()
        for (n in listOf("identity.bin", "prekeys.bin", "db_key.material", "tor_hsid.bin", "privchat.db", "monero/monedero.clave", "monero/monedero.keys")) {
            assertTrue("el fichero lleva $n", n in nombres)
        }
        lanza<Mudanza.FraseIncorrecta> { mirarMudanza(fichero, "otra frase que no es") }

        // En un PC: sin el PIN de origen no, y con uno equivocado tampoco; ninguno deja media identidad.
        val dirB = carpeta("mudanza-pc")
        val sinPin = lanza<MudanzaImposible> { importarMudanzaEnLimpio(dirB, null, fichero, FRASE, null, FRASE_NUEVA) }
        assertEquals(MotivoMudanza.FALTA_PIN, sinPin.motivo)
        assertFalse(AlmacenEscritorio.existe(dirB))
        val otroPin = lanza<MudanzaImposible> { importarMudanzaEnLimpio(dirB, null, fichero, FRASE, "1111", FRASE_NUEVA) }
        assertEquals(MotivoMudanza.PIN_NO_ABRE, otroPin.motivo)
        assertFalse(AlmacenEscritorio.existe(dirB))
        assertFalse(Fichero(dirB, "identity.bin").exists())
        // Fallaron después de extraer: lo extraído (material en claro) no se queda.
        assertFalse("sin mudanza_tmp tras fallar", Fichero(dirB, "mudanza_tmp").exists())

        val nuevo = importarMudanzaEnLimpio(dirB, null, fichero, FRASE, PIN, FRASE_NUEVA)
        assertFalse("sin mudanza_tmp tras traerla", Fichero(dirB, "mudanza_tmp").exists())
        try {
            comprobarTraido(nuevo, huella, peerId, sembrado)
            // Un PC no tiene modo PIN: lo abre la frase de desbloqueo nueva.
            assertTrue(AlmacenEscritorio.conFrase(dirB))
        } finally {
            nuevo.close()
        }
        // El nuevo no nace parado.
        val enElNuevo = ServiciosEscritorio(AlmacenEscritorio.abrir(dirB, FRASE_NUEVA.toCharArray()))
        try {
            assertFalse(enElNuevo.paradoPorMudanza)
            assertNull(enElNuevo.mudanzaExportadaEn())
            assertEquals(huella, enElNuevo.miHuella())
        } finally {
            enElNuevo.close()
        }
        // Encima de un perfil que ya existe, no.
        lanza<YaHayPerfil> { importarMudanzaEnLimpio(dirB, null, fichero, FRASE, PIN, FRASE_NUEVA) }
    }

    @Test
    fun deUnPcAUnTelefonoYSeguirEnElViejo() {
        val dirA = carpeta("mudanza-pc-origen")
        val almacenA = AlmacenEscritorio.estrenar(dirA, FRASE_PC.toCharArray())
        val viejo = ServiciosEscritorio(almacenA)
        // Recién creada y sin nadie: la bienvenida puede restaurar encima (O76).
        assertTrue(identidadVacia(viejo))
        val sembrado = sembrar(almacenA, viejo)
        assertFalse("con un contacto ya no está vacía", identidadVacia(viejo))
        val huella = viejo.miHuella()
        val peerId = viejo.engine.peerId
        val fichero = Fichero(carpeta("mudanza-fichero-pc"), "privchat.privchat-mudanza")

        // En un PC lo que protege exportar es la frase de desbloqueo.
        lanza<ErrorDeAlmacen.FraseIncorrecta> { exportarMudanza(viejo, "esta no es la frase de este pc", FRASE.toCharArray(), false, fichero) }
        assertFalse(viejo.paradoPorMudanza)

        exportarMudanza(viejo, FRASE_PC, FRASE.toCharArray(), false, fichero)
        assertTrue(viejo.paradoPorMudanza)
        assertNotNull(viejo.mudanzaExportadaEn())
        assertFalse(mirarMudanza(fichero, FRASE).conMensajes)

        // «Seguir usando este teléfono»: se olvida la marca y deja de estar parado.
        viejo.seguirTrasMudanza()
        assertFalse(viejo.paradoPorMudanza)
        assertNull(viejo.mudanzaExportadaEn())
        viejo.close()

        // En un teléfono (aparato, sin PIN: el de un PC no lo tiene).
        val dirB = carpeta("mudanza-tel-destino")
        val aparatoB = SelladoEnMemoria()
        val nuevo = importarMudanzaEnLimpio(dirB, aparatoB, fichero, FRASE, null, "")
        try {
            comprobarTraido(nuevo, huella, peerId, sembrado)
            assertFalse(AlmacenEscritorio.pinActivo(dirB, aparatoB))
        } finally {
            nuevo.close()
        }
    }

    // ---------------- O89: la barrera de la mudanza y los temporales ----------------

    /** Lo que se registra, para saber POR QUÉ no se encendió un medio (la barrera y no otra cosa). */
    private class Captura : Registro.Sumidero {
        val lineas = CopyOnWriteArrayList<String>()
        override fun escribir(nivel: Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
            lineas.add("$tag: $mensaje ${error?.message.orEmpty()}")
        }
    }

    /** Un nodo TCP que no existe: conexión rechazada al momento, así que intentarlo deja `NO_SE_ABRE` (MallaFalloPcTest). */
    private val nodoInexistente = GestorMalla.NodoVisto("127.0.0.1:1", "127.0.0.1:1")

    /** Con [s] parado por una mudanza, nada de lo que enciende red lo hace. Sin Tor de verdad ni radio. */
    private fun comprobarSinRed(s: ServiciosEscritorio, contacto: String, captura: Captura) {
        // Tor: el «Aplicar» de los puentes arranca por aquí y no arranca. Si
        // arrancara, el estado dejaría de ser Stopped (Unavailable sin la
        // biblioteca, Bootstrapping u Online con ella).
        assertTrue(s.arrancarTorAMano() is TorStatus.Stopped)
        assertTrue("Tor sigue parado", s.estadoTor.value is TorStatus.Stopped)

        // La malla a mano: emparejar, encender y buscar no intentan nada.
        s.malla.emparejar(nodoInexistente)
        s.malla.encender(true)
        s.malla.buscar(1)
        s.malla.mantenimiento()
        val m = s.malla.estado.value
        assertNull("no se intentó abrir el nodo", m.fallo)
        assertEquals(GestorMalla.Conexion.DESCONECTADO, m.conexion)
        assertFalse("no se buscan nodos", m.buscando)

        // «En persona» y las invitaciones cercanas, por el servicio.
        assertFalse(s.encenderEnPersona(contacto, "cerca", 5))
        s.mostrandoInvitacion("invitacion-de-prueba")
        assertTrue(s.cerca.estado.value.objetivos.isEmpty())

        // Lo que una pantalla pide a `cerca` directamente (Mi Buzón busca así
        // su invitación): la barrera está debajo, en cada medio.
        captura.lineas.clear()
        s.cerca.buscarInvitacion("invitacion-de-prueba", "x".repeat(56) + ".onion", ahoraMs() + 60_000)
        assertTrue("ningún medio en marcha", s.cerca.estado.value.mediosEnMarcha.isEmpty())
        assertTrue(
            "lo rechaza la barrera, no un puerto ocupado: ${captura.lineas}",
            captura.lineas.any { "Parado por una mudanza" in it },
        )
        s.cerca.parar()
    }

    @Test
    fun paradoPorLaMudanzaNadaVuelveAEncenderLaRed() {
        val dir = carpeta("mudanza-barrera")
        val almacen = AlmacenEscritorio.estrenar(dir, FRASE_PC.toCharArray())
        val viejo = ServiciosEscritorio(almacen)
        val sembrado = sembrar(almacen, viejo)
        val fichero = Fichero(carpeta("mudanza-barrera-fichero"), "privchat.privchat-mudanza")
        val antes = Registro.sumidero
        val captura = Captura()
        Registro.sumidero = captura
        try {
            assertTrue("hay medio cercano en esta plataforma", viejo.cerca.tieneMedios)
            exportarMudanza(viejo, FRASE_PC, FRASE.toCharArray(), true, fichero)
            assertTrue(viejo.paradoPorMudanza)
            comprobarSinRed(viejo, sembrado.contacto, captura)
            viejo.close()

            // Al volver a abrir: la barrera ya está antes que nada de lo que la mira.
            val reabierto = ServiciosEscritorio(AlmacenEscritorio.abrir(dir, FRASE_PC.toCharArray()))
            try {
                assertTrue(reabierto.paradoPorMudanza)
                comprobarSinRed(reabierto, sembrado.contacto, captura)

                // El control: «Seguir usando este aparato» quita la barrera y lo
                // mismo SÍ se intenta (sin `arrancar`, Tor sigue sin arrancar).
                reabierto.seguirTrasMudanza()
                assertFalse(reabierto.paradoPorMudanza)
                reabierto.malla.emparejar(nodoInexistente)
                assertEquals("sin la barrera, se intenta abrir el nodo", GestorMalla.Fallo.NO_SE_ABRE, reabierto.malla.estado.value.fallo)
            } finally {
                runCatching { reabierto.malla.parar() }
                reabierto.close()
            }
        } finally {
            Registro.sumidero = antes
        }
    }

    /** Lo que deja una mudanza o una copia si el proceso muere a mitad: identidad y material en claro. */
    private fun sembrarTemporales(dir: File) {
        File(dir, "mudanza_tmp").mkdirs()
        File(dir, "mudanza_tmp/db_key.material").writeBytes(CryptoPrimitives.randomBytes(64))
        File(dir, "mudanza_tmp/canales").mkdirs()
        File(dir, "mudanza_tmp/canales/uno").writeBytes(CryptoPrimitives.randomBytes(64))
        File(dir, "mudanza_base.tmp").writeBytes(CryptoPrimitives.randomBytes(256))
        File(dir, "mudanza_base.tmp-journal").writeBytes(CryptoPrimitives.randomBytes(32))
        File(dir, "copia_tmp").mkdirs()
        File(dir, "copia_tmp/identity.bin").writeBytes(CryptoPrimitives.randomBytes(64))
        File(dir, "copia_completar/clave").mkdirs()
        File(dir, "copia_completar/clave/db_key.bin").writeBytes(CryptoPrimitives.randomBytes(64))
        File(dir, "copia_cache/copia_tmp").mkdirs()
        File(dir, "copia_cache/copia_tmp/privchat.db").writeBytes(CryptoPrimitives.randomBytes(256))
    }

    private fun comprobarSinTemporales(dir: File) {
        for (n in listOf("mudanza_tmp", "mudanza_base.tmp", "mudanza_base.tmp-journal", "copia_tmp", "copia_completar", "copia_cache/copia_tmp")) {
            assertFalse("queda $n", File(dir, n).exists())
        }
        assertFalse(AlmacenEscritorio.hayTemporales(dir))
    }

    @Test
    fun losTemporalesConMaterialEnClaroNoSobrevivenAlArranque() {
        val dir = carpeta("mudanza-temporales")
        AlmacenEscritorio.estrenar(dir, FRASE_PC.toCharArray()).close()
        // La instantánea para deshacer un «completar» y lo demás de la caché de la copia se quedan.
        val previa = File(dir, "copia_previa.db").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val otroDeLaCache = File(dir, "copia_cache/otro").apply { parentFile.mkdirs(); writeBytes(byteArrayOf(4)) }

        // 1) Al abrir el almacén (PC).
        sembrarTemporales(dir)
        assertTrue(AlmacenEscritorio.hayTemporales(dir))
        AlmacenEscritorio.abrir(dir, FRASE_PC.toCharArray()).close()
        comprobarSinTemporales(dir)
        assertTrue("copia_previa.db no es un temporal", previa.isFile())
        assertTrue("el resto de copia_cache se queda", otroDeLaCache.isFile())

        // 2) Al entrar en la pantalla de entrada del PC, sin abrir nada.
        sembrarTemporales(dir)
        assertFalse(AlmacenEscritorio.limpiarRestauracionCortada(dir))
        comprobarSinTemporales(dir)

        // 3) Nunca mientras otro tiene la carpeta (puede estar usándolos).
        val abierto = AlmacenEscritorio.abrir(dir, FRASE_PC.toCharArray())
        try {
            sembrarTemporales(dir)
            assertEquals(0, AlmacenEscritorio.limpiarTemporales(dir))
            assertTrue(File(dir, "mudanza_tmp/db_key.material").isFile())
        } finally {
            abierto.close()
        }
        assertTrue(AlmacenEscritorio.limpiarTemporales(dir) > 0)
        comprobarSinTemporales(dir)

        // 4) Una importación cortada (la marca de restauración puesta).
        val dirB = carpeta("mudanza-temporales-import")
        sembrarTemporales(dirB)
        ColocadorDeDirectorio.marcarRestaurando(dirB)
        assertTrue(AlmacenEscritorio.limpiarRestauracionCortada(dirB))
        comprobarSinTemporales(dirB)
        assertFalse(AlmacenEscritorio.existe(dirB))

        // 5) En el teléfono, al abrir con el aparato.
        val dirT = carpeta("mudanza-temporales-tel")
        val aparato = SelladoEnMemoria()
        AlmacenEscritorio.estrenarConDispositivo(dirT, aparato).close()
        sembrarTemporales(dirT)
        AlmacenEscritorio.abrirConDispositivo(dirT, aparato, null).close()
        comprobarSinTemporales(dirT)
    }

    @Test
    fun exportarNoDejaLaInstantaneaNiAlFallar() {
        val dir = carpeta("mudanza-exportar-falla")
        val almacen = AlmacenEscritorio.estrenar(dir, FRASE_PC.toCharArray())
        val s = ServiciosEscritorio(almacen)
        sembrar(almacen, s)
        try {
            // Lo que dejó un intento anterior que murió.
            File(dir, "mudanza_base.tmp").writeBytes(CryptoPrimitives.randomBytes(256))
            // Falla al escribir el fichero (su carpeta no existe), después de la instantánea.
            val imposible = Fichero(File(carpeta("mudanza-sin-carpeta"), "no/existe"), "f.privchat-mudanza")
            lanza<Throwable> { exportarMudanza(s, FRASE_PC, FRASE.toCharArray(), true, imposible) }
            assertFalse("sin instantánea tras fallar", File(dir, "mudanza_base.tmp").exists())
            assertFalse(imposible.exists())
            // Y la red vuelve: no estaba parado antes.
            assertFalse(s.paradoPorMudanza)
            assertNull(s.mudanzaExportadaEn())

            File(dir, "mudanza_base.tmp").writeBytes(CryptoPrimitives.randomBytes(256))
            val fichero = Fichero(carpeta("mudanza-exportar-bien"), "privchat.privchat-mudanza")
            exportarMudanza(s, FRASE_PC, FRASE.toCharArray(), true, fichero)
            assertTrue(fichero.isFile())
            assertFalse("sin instantánea tras acabar", File(dir, "mudanza_base.tmp").exists())
            assertFalse(AlmacenEscritorio.hayTemporales(dir))
        } finally {
            s.close()
        }
    }
}
