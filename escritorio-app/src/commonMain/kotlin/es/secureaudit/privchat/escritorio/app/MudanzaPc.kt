package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.FuenteEnMemoria
import es.secureaudit.p2pmsg.comun.abrirEscritura
import es.secureaudit.p2pmsg.comun.abrirLectura
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.p2pmsg.comun.copiarA
import es.secureaudit.p2pmsg.comun.enBufer
import es.secureaudit.p2pmsg.comun.escribirBytes
import es.secureaudit.p2pmsg.comun.hijos
import es.secureaudit.p2pmsg.comun.leerBytes
import es.secureaudit.p2pmsg.comun.name
import es.secureaudit.p2pmsg.monero.AlmacenMonedero
import es.secureaudit.p2pmsg.storage.ContentVault
import es.secureaudit.p2pmsg.storage.DatabaseKey
import es.secureaudit.p2pmsg.storage.Mudanza
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.p2pmsg.storage.SecureDelete
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.privchat.copia.CON_SELLADO
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.Restaurador
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ErrorDeAlmacen
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.abrirAlmacenCifrado
import es.secureaudit.privchat.escritorio.app.recursos.*
import es.secureaudit.privchat.escritorio.versionDeLaApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * **Mudarse a otro aparato** en la común, para el PC y el iPhone (O40 de
 * docs/diseno-apariencia.md; docs/diseno-mudanza-identidad.md). Lo que en
 * Android son `chat/MudanzaApp.kt` (los ficheros y la capa del aparato),
 * `ui/MudanzaHost.kt` (parar el aparato viejo) y `ui/Mudanza.kt` (los
 * diálogos). El sobre, el cifrado y el manifiesto son de
 * `Mudanza` del núcleo: aquí no hay cripto propia.
 *
 * El fichero lleva **lo mismo y con los mismos nombres que en Android**, así
 * que una mudanza va y viene entre plataformas:
 *
 * | dentro | de dónde |
 * |---|---|
 * | `identity.bin`, `prekeys.bin` | sin la capa del aparato (frase o Llavero), **con** la de contenido |
 * | `db_key.material` | el material de la clave tal cual (`DatabaseKey.exportarMaterial`) |
 * | `tor_hsid.bin` | la semilla de la dirección, tal cual (va con la clave de dirección) |
 * | `privchat.db` | una instantánea consistente de la base (`VACUUM INTO`), cifrada como está |
 * | `canales/…` | los ficheros de los canales propios, tal cual |
 * | `monero/…` | el monedero entero si lo hay: `monedero.clave`, `.keys` y la caché |
 *
 * Los adjuntos y los mapas no viajan, como en Android, y se dice antes.
 *
 * **Al exportar, este aparato SE PARA** (§5 del diseño): ni envía ni recibe
 * por ningún camino hasta «Seguir usando este teléfono». Aquí se para ANTES
 * de copiar la base (en Android, después): así nada avanza un ratchet entre la
 * instantánea y la parada.
 *
 * **La diferencia con Android que hay que decir**: en el teléfono el fichero
 * necesita dos secretos (la frase de paso y el PIN, que va dentro de la clave
 * de contenido). Un PC no tiene modo PIN —su almacén lo abre la frase de
 * desbloqueo—, así que una mudanza hecha en un PC la abre **solo** su frase de
 * paso. Para exportar se pide la frase de desbloqueo (lo que el PIN impide en
 * el teléfono: que quien encuentre la sesión abierta se lleve la identidad), y
 * el diálogo lo dice con su propio aviso (`mudanza_frase_aviso_pc`).
 */

/**
 * La instantánea de la base mientras se escribe la mudanza; se tritura al
 * acabar o fallar y, si el proceso murió a mitad, al abrir el almacén (O89:
 * `AlmacenEscritorio.limpiarTemporales`, que conoce el mismo nombre).
 */
private const val INSTANTANEA = AlmacenEscritorio.INSTANTANEA_MUDANZA

/**
 * Donde se extrae una mudanza al importarla, dentro del perfil y con la marca
 * de restauración puesta. Lleva la identidad y el material en claro: se
 * tritura al acabar o fallar y, si el proceso murió a mitad, al arrancar.
 */
private const val TEMPORAL = AlmacenEscritorio.TEMPORAL_MUDANZA

private const val TAG = "Mudanza"

// ---------------- Exportar ----------------

/** true si [secreto] abre este perfil: el PIN en un teléfono, la frase de desbloqueo en un PC. Bloquea (Argon2id): desde IO. */
internal fun comprobarSecretoMudanza(servicios: ServiciosEscritorio, secreto: String): Boolean {
    if (servicios.conDispositivo) return servicios.comprobarPin(secreto)
    val c = secreto.toCharArray()
    try {
        return servicios.comprobarFrase(c)
    } finally {
        c.fill(' ')
    }
}

/**
 * Escribe la mudanza en [destino]. Bloquea (Argon2id de 128 MiB y la base
 * entera): **solo desde IO**.
 *
 * [secreto] es el PIN en un teléfono —obligatorio, como en Android: sin PIN
 * no se exporta— y la frase de desbloqueo en un PC. Se comprueba aquí aunque
 * la pantalla ya lo hizo.
 *
 * El orden: el secreto; **parar este aparato**; dentro de una operación de
 * claves (no se cruza con un cambio de PIN ni con una copia), quitar la capa
 * del aparato, borrar los borradores, cerrar el monedero, sacar la
 * instantánea de la base y escribir; y al final recordar la mudanza, que es lo
 * que deja el aparato parado también en el siguiente arranque. Si algo falla,
 * el fichero a medias se borra y la red vuelve (salvo que ya estuviera parado
 * por una mudanza anterior).
 *
 * @return los bytes de lo que viaja, como Android.
 */
internal fun exportarMudanza(
    servicios: ServiciosEscritorio,
    secreto: String,
    frase: CharArray,
    conMensajes: Boolean,
    destino: Fichero,
): Long {
    require(frase.size >= Mudanza.MIN_FRASE) { "La frase de paso necesita al menos ${Mudanza.MIN_FRASE} caracteres" }
    val pin: String? = if (servicios.conDispositivo) {
        // El PIN no es burocracia: es lo que impide que esto sea una puerta
        // nueva para quien tenga el teléfono desbloqueado en la mano (§2).
        if (!servicios.pinActivo()) throw MudanzaImposible(MotivoMudanza.SIN_PIN, "Para mudarse hace falta un PIN")
        if (!comprobarSecretoMudanza(servicios, secreto)) throw ErrorDeAlmacen.PinIncorrecto()
        secreto
    } else {
        if (!comprobarSecretoMudanza(servicios, secreto)) throw ErrorDeAlmacen.FraseIncorrecta()
        null
    }
    val yaParado = servicios.paradoPorMudanza
    servicios.pararParaMudanza()
    try {
        val bytes = OperacionDeClaves.ejecutar(OperacionDeClaves.Tipo.MUDANZA) { _ ->
            escribirMudanza(servicios, pin, frase, conMensajes, destino)
        }
        servicios.marcarMudanzaExportada(ahoraMs() / 1000)
        return bytes
    } catch (e: Throwable) {
        runCatching { if (destino.exists()) destino.delete() }
        if (!yaParado) runCatching { servicios.seguirTrasMudanza() }
        throw e
    }
}

private fun escribirMudanza(
    servicios: ServiciosEscritorio,
    pin: String?,
    frase: CharArray,
    conMensajes: Boolean,
    destino: Fichero,
): Long {
    val dir = servicios.carpeta
    val sellado = servicios.sellado
    val material = DatabaseKey(dir, sellado)
    val claves = material.derive(pin)
    val instantanea = Fichero(dir, INSTANTANEA)
    val piezas = LinkedHashMap<String, ByteArray>()
    try {
        // Lo que dejara un intento anterior cortado se tritura: `instantaneaEn`
        // solo lo desenlazaría antes de escribir encima.
        triturarInstantanea(dir)
        for ((nombre, alias) in CON_SELLADO) {
            val f = Fichero(dir, nombre)
            if (!f.isFile()) {
                // Sin identidad no hay nada que mudar (en Android se salta; aquí
                // el almacén está abierto, así que faltar es un destrozo).
                if (nombre == Restaurador.IDENTIDAD) throw MudanzaImposible(MotivoMudanza.ABRIR_PIEZA, "Falta $nombre", pieza = nombre)
                continue
            }
            val interior = try {
                sellado.abrir(alias, ContentVault.unwrap(claves.contentKey, f.leerBytes()))
            } catch (e: Exception) {
                throw MudanzaImposible(MotivoMudanza.ABRIR_PIEZA, "No se pudo abrir $nombre para mudarlo", e, nombre)
            }
            // Se vuelve a envolver con la clave de contenido: dentro del sobre
            // sigue haciendo falta lo que la abre (el PIN en un teléfono).
            piezas[nombre] = ContentVault.wrap(claves.contentKey, interior)
            interior.fill(0)
        }
        piezas[Restaurador.MATERIAL] = try {
            material.exportarMaterial()
        } catch (e: Exception) {
            throw MudanzaImposible(MotivoMudanza.MATERIAL, "No se pudo abrir el material de la clave", e)
        }
        val hsid = Fichero(dir, Restaurador.HSID)
        if (!hsid.isFile()) throw MudanzaImposible(MotivoMudanza.SIN_ONION, "Todavía no hay dirección onion")

        // Lo no enviado se queda (los borradores no viajan, 2.22.1 §4.125) y
        // el monedero viaja cerrado, con su caché ya en disco: como Android.
        servicios.estadoChats.borrarBorradores()
        if (Fichero(dir, AlmacenMonedero.CARPETA).isDirectory()) runBlocking { servicios.monedero?.cerrar() }

        // La base viva no se copia a pelo: una instantánea consistente, cifrada
        // con la misma clave (`VACUUM INTO`, como la copia periódica).
        servicios.ajustes.instantaneaEn(instantanea)
        if (!instantanea.isFile()) throw MudanzaImposible(MotivoMudanza.SIN_BASE, "No hay base de datos que mudar")

        val ficheros = LinkedHashMap<String, Fichero>()
        ficheros[Restaurador.HSID] = hsid
        ficheros[Restaurador.BASE] = instantanea
        Fichero(dir, "canales").hijos()?.filter { it.isFile() }?.sortedBy { it.name }?.forEach {
            ficheros[Restaurador.CANALES + it.name] = it
        }
        // Los ficheros de wallet2 y su clave, tal cual (la clave lleva la capa de
        // contenido, que el material de la mudanza reproduce en el aparato nuevo).
        Fichero(dir, AlmacenMonedero.CARPETA).hijos()
            ?.filter { it.isFile() && it.name in AlmacenMonedero.FICHEROS }
            ?.sortedBy { it.name }
            ?.forEach { ficheros[Restaurador.MONEDERO + it.name] = it }

        val manifiesto = Mudanza.Manifiesto(
            versionApp = versionDeLaApp(),
            fechaSegundos = ahoraMs() / 1000,
            // Abreviado, solo para que se reconozca el fichero al importarlo.
            peerId = servicios.engine.peerId.take(8),
            conMensajes = conMensajes,
            ficheros = piezas.map { Mudanza.Entrada(it.key, it.value.size.toLong()) } +
                ficheros.map { Mudanza.Entrada(it.key, it.value.length()) },
        )
        destino.abrirEscritura().enBufer().use { salida ->
            Mudanza.escribir(salida, frase, manifiesto) { nombre ->
                piezas[nombre]?.let { FuenteEnMemoria(it) } ?: ficheros.getValue(nombre).abrirLectura()
            }
        }
        Registro.i(TAG, "Mudanza exportada: ${manifiesto.ficheros.size} ficheros, ${manifiesto.bytesTotales} bytes")
        return manifiesto.bytesTotales
    } finally {
        claves.borrar()
        piezas.values.forEach { it.fill(0) }
        // Una copia de la base: no vale con borrarla. Acabe bien o mal.
        triturarInstantanea(dir)
    }
}

/** La instantánea de la base y sus auxiliares de SQLite, si los hay: triturados. */
private fun triturarInstantanea(dir: Fichero) {
    for (sufijo in listOf("", "-journal", "-wal", "-shm")) {
        val f = Fichero(dir, INSTANTANEA + sufijo)
        if (f.exists()) runCatching { SecureDelete.wipe(f) }.onFailure { Registro.w(TAG, "No se pudo triturar ${f.name}", it) }
    }
}

// ---------------- Importar ----------------

/**
 * Abre la mudanza y devuelve lo que hay dentro, **sin escribir nada**: la
 * pantalla lo enseña antes de traerla. Paga un Argon2id de 128 MiB.
 */
internal fun mirarMudanza(fichero: Fichero, frase: String): Mudanza.Manifiesto {
    val c = frase.toCharArray()
    try {
        return fichero.abrirLectura().use { Mudanza.Lector(it, c).manifiesto }
    } finally {
        c.fill(' ')
    }
}

/**
 * Trae una mudanza a [dir], que tiene que estar **sin perfil**, y abre el
 * almacén. Bloquea: desde IO. El molde es `restaurarEnLimpio` (CopiaPc.kt):
 * en un PC se crea antes el sello con [fraseNueva]; en el iPhone se usa el
 * Llavero ([dispositivo]). Todo o nada: si lanza, lo deshace
 * `AlmacenEscritorio.restaurando`, y si el proceso muere a mitad, su marca
 * hace que lo deshaga el siguiente arranque. Media identidad es peor que
 * ninguna.
 *
 * A diferencia de una copia, **no** es una restauración: no hay cuarentena ni
 * sesiones que rehacer. Es el estado exacto del aparato viejo, que se paró al
 * exportar, y los contactos no tienen que hacer nada.
 *
 * [pin] es el del aparato de origen. Hace falta si aquel tenía PIN (todo
 * Android, un iPhone con PIN); si no lo tenía (un PC), se ignora. En un PC,
 * que no tiene modo PIN, el material se pasa después a modo sin PIN
 * (`quitarPinTrasColocar`): lo protege la frase de desbloqueo nueva.
 */
internal fun importarMudanzaEnLimpio(
    dir: Fichero,
    dispositivo: Sellado?,
    fichero: Fichero,
    frase: String,
    pin: String?,
    fraseNueva: String,
): AlmacenEscritorio {
    if (AlmacenEscritorio.existe(dir)) throw YaHayPerfil()
    dir.mkdirs()
    val temporal = Fichero(dir, TEMPORAL)
    val c = frase.toCharArray()
    var conPin = false
    try {
        AlmacenEscritorio.restaurando(dir) {
            val manifiesto = extraerMudanza(fichero, c, temporal)
            val sellado: Sellado = dispositivo ?: SelladoPassphrase.crear(
                dir, fraseNueva.toCharArray(), SelladoPassphrase.MEMORIA_KIB_ESCRITORIO, SelladoPassphrase.ITERACIONES_ESCRITORIO,
            )
            conPin = colocarMudanza(dir, temporal, manifiesto, sellado, pin)
            if (dispositivo == null && conPin) {
                ColocadorDeDirectorio.quitarPinTrasColocar(dir, sellado, pin.orEmpty(), ganchosRestauracion, ::abrirAlmacenCifrado)
            }
            Unit
        }
    } finally {
        c.fill(' ')
        Restaurador.triturar(temporal)
    }
    val almacen = if (dispositivo != null) {
        AlmacenEscritorio.abrirConDispositivo(dir, dispositivo, pin?.takeIf { conPin })
    } else {
        AlmacenEscritorio.abrir(dir, fraseNueva.toCharArray())
    }
    // Si la base llegó con la marca de «exportada» (se exportó dos veces desde
    // un aparato ya parado), el aparato nuevo no nace parado.
    runCatching { almacen.storage.setSetting(ServiciosEscritorio.AJUSTE_MUDANZA, "0") }
        .onFailure { Registro.w(TAG, "No se pudo quitar la marca de mudanza exportada", it) }
    Registro.i(TAG, "Mudanza importada")
    return almacen
}

private fun extraerMudanza(fichero: Fichero, frase: CharArray, temporal: Fichero): Mudanza.Manifiesto {
    // Lo que dejara una importación cortada lleva el material en claro: se tritura.
    Restaurador.triturar(temporal)
    temporal.mkdirs()
    return fichero.abrirLectura().use { entrada ->
        val lector = Mudanza.Lector(entrada, frase)
        // `Restaurador.pieza` quita «..» y rutas absolutas: el manifiesto viene de fuera.
        lector.extraer { nombre ->
            val destino = Restaurador.pieza(temporal, nombre)
            destino.getParentFile()?.mkdirs()
            destino.abrirEscritura()
        }
        lector.manifiesto
    }
}

/**
 * `MudanzaApp.colocar` de Android sobre un directorio: el material primero
 * (de él sale la clave de contenido), identidad y prekeys con la capa de
 * [sellado], y lo demás tal cual. Devuelve si el material venía con PIN.
 */
private fun colocarMudanza(dir: Fichero, temporal: Fichero, manifiesto: Mudanza.Manifiesto, sellado: Sellado, pin: String?): Boolean {
    val pieza = { nombre: String -> Restaurador.pieza(temporal, nombre) }
    fun copiar(origen: Fichero, destino: Fichero) {
        destino.getParentFile()?.mkdirs()
        origen.abrirLectura().use { e -> destino.abrirEscritura().use { s -> e.copiarA(s) } }
    }

    val material = pieza(Restaurador.MATERIAL)
    if (!material.isFile()) throw MudanzaImposible(MotivoMudanza.FALTA_MATERIAL, "La mudanza no trae el material de la clave")
    val claves = DatabaseKey(dir, sellado)
    claves.importarMaterial(material.leerBytes())
    val conPin = claves.pinEnabled()
    if (conPin && pin.isNullOrEmpty()) throw MudanzaImposible(MotivoMudanza.FALTA_PIN, "Esta mudanza necesita el PIN del aparato de origen")
    val keys = try {
        claves.derive(if (conPin) pin else null)
    } catch (e: Exception) {
        throw MudanzaImposible(MotivoMudanza.PIN_NO_ABRE, "El PIN no abre esta mudanza", e)
    }
    try {
        for ((nombre, alias) in CON_SELLADO) {
            val f = pieza(nombre)
            if (!f.isFile()) {
                // Sin identidad, abrir el almacén crearía una nueva sin decir nada.
                if (nombre == Restaurador.IDENTIDAD) throw MudanzaImposible(MotivoMudanza.FALTA_PIEZA, "La mudanza no trae $nombre", pieza = nombre)
                continue
            }
            // Si el PIN no es el de aquel aparato, la clave de contenido no abre
            // la identidad, y se dice con esas palabras.
            val interior = try {
                ContentVault.unwrap(keys.contentKey, f.leerBytes())
            } catch (e: Exception) {
                throw MudanzaImposible(MotivoMudanza.PIN_NO_ABRE, "El PIN no abre esta mudanza", e)
            }
            Fichero(dir, nombre).escribirBytes(ContentVault.wrap(keys.contentKey, sellado.sellar(alias, interior)))
            interior.fill(0)
        }
        pieza(Restaurador.HSID).takeIf { it.isFile() }?.let { copiar(it, Fichero(dir, Restaurador.HSID)) }
        val base = pieza(Restaurador.BASE)
        if (!base.isFile()) throw MudanzaImposible(MotivoMudanza.FALTA_BASE, "La mudanza no trae la base de datos")
        copiar(base, Fichero(dir, Restaurador.BASE))
        // Una mudanza de Android puede traer el diario de la base (`-wal`).
        pieza(Restaurador.BASE + "-wal").takeIf { it.isFile() }?.let { copiar(it, Fichero(dir, Restaurador.BASE + "-wal")) }
        val canales = Fichero(dir, "canales")
        val monedero = Fichero(dir, AlmacenMonedero.CARPETA)
        for (e in manifiesto.ficheros) {
            when {
                // Con `Restaurador.pieza` también el destino: un «canales/../identity.bin» no sale de su carpeta.
                e.nombre.startsWith(Restaurador.CANALES) ->
                    copiar(pieza(e.nombre), Restaurador.pieza(canales, e.nombre.removePrefix(Restaurador.CANALES)))
                e.nombre.startsWith(Restaurador.MONEDERO) && e.nombre.removePrefix(Restaurador.MONEDERO) in AlmacenMonedero.FICHEROS ->
                    copiar(pieza(e.nombre), Fichero(monedero, e.nombre.removePrefix(Restaurador.MONEDERO)))
            }
        }
    } finally {
        keys.borrar()
    }
    Registro.i(TAG, "Mudanza colocada: ${manifiesto.ficheros.size} ficheros, con PIN: $conPin")
    return conPin
}

/**
 * O89: los textos de Android hablan del «teléfono». En el iPhone se quedan
 * así; en un PC, donde hablan de ESTE aparato o del otro, la variante `_pc`
 * («este ordenador», «el equipo nuevo»).
 */
@Composable
private fun textoDelAparato(telefono: StringResource, pc: StringResource, vararg args: Any): String =
    stringResource(if (enTelefono) telefono else pc, *args)

/** El texto de un fallo al abrir o traer una mudanza, como el diálogo de Android (`MudanzaHost`). */
@Composable
internal fun textoDeErrorDeMudanza(e: Throwable): String = when (e) {
    is Mudanza.FraseIncorrecta -> stringResource(Res.string.mudanza_frase_incorrecta)
    is Mudanza.MudanzaDeVersionAnterior -> textoDelAparato(Res.string.mudanza_version_anterior, Res.string.mudanza_version_anterior_pc)
    else -> stringResource(Res.string.mudanza_error, textoDeErrorOGenerico(e))
}

// ---------------- Las tarjetas de «Mi identidad» ----------------

/**
 * La tarjeta «Mudarte a otro teléfono» de Android (`IdentityScreen.kt`): qué
 * es, y «Crear el fichero de mudanza»; en el teléfono sin PIN, por qué hace
 * falta y «Poner un PIN». [alCambio] tras exportar o poner el PIN, para que
 * la pantalla relea (la tarjeta de «Exportaste esta identidad»).
 */
@Composable
internal fun TarjetaMudanzaPc(servicios: ServiciosEscritorio, version: Int, alMensaje: (String) -> Unit, alCambio: () -> Unit) {
    var exportando by remember { mutableStateOf(false) }
    var poniendoPin by remember { mutableStateOf(false) }
    // En un PC lo que protege exportar es la frase de desbloqueo, que siempre hay.
    val puede = remember(version, poniendoPin) { !servicios.conDispositivo || runCatching { servicios.pinActivo() }.getOrDefault(false) }
    Tarjeta {
        // Con su icono, como las demás tarjetas de Mi perfil (el usuario, 17-11).
        EtiquetaSeccion(textoDelAparato(Res.string.mudanza_titulo, Res.string.mudanza_titulo_pc), Res.drawable.ic_movil)
        Spacer(Modifier.height(6.dp))
        Pista(textoDelAparato(Res.string.mudanza_body, Res.string.mudanza_body_pc))
        Spacer(Modifier.height(6.dp))
        if (puede) {
            TextButton(onClick = { exportando = true }) { Text(stringResource(Res.string.mudanza_exportar)) }
        } else {
            // El PIN no es burocracia: es lo que impide que esto sea una puerta
            // nueva para quien coja el teléfono desbloqueado.
            Text(
                stringResource(Res.string.mudanza_necesita_pin),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = { poniendoPin = true }) { Text(stringResource(Res.string.mudanza_poner_pin)) }
        }
    }
    if (exportando) {
        DialogoExportarMudanza(servicios, alCerrar = { exportando = false }) { texto ->
            exportando = false
            alMensaje(texto)
            alCambio()
        }
    }
    if (poniendoPin) DialogoOfertaPin(servicios) { poniendoPin = false; alCambio() }
}

/**
 * «Exportaste esta identidad» (§5 del diseño), en rojo, mientras este aparato
 * está parado por una mudanza: por qué, y «Seguir usando este teléfono», que
 * vuelve a encender la red (y deja sin valor el fichero que se hizo).
 */
@Composable
internal fun TarjetaMudanzaExportada(servicios: ServiciosEscritorio, version: Int, alCambio: () -> Unit) {
    val en = remember(version) { servicios.mudanzaExportadaEn() } ?: return
    val ambito = rememberCoroutineScope()
    var siguiendo by remember { mutableStateOf(false) }
    EspacioEntreTarjetas()
    Tarjeta {
        Text(
            stringResource(Res.string.mudanza_aviso_dos_titulo),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.error,
        )
        Spacer(Modifier.height(6.dp))
        Pista(textoDelAparato(Res.string.mudanza_aviso_dos, Res.string.mudanza_aviso_dos_pc, formatearDia(diaDe(en.toDouble()))))
        TextButton(enabled = !siguiendo, onClick = {
            siguiendo = true
            ambito.launch {
                withContext(Dispatchers.IO) {
                    runCatching { servicios.seguirTrasMudanza() }.onFailure { Registro.w(TAG, "No se pudo seguir tras la mudanza", it) }
                }
                siguiendo = false
                alCambio()
            }
        }) { Text(textoDelAparato(Res.string.mudanza_aviso_dos_ok, Res.string.mudanza_aviso_dos_ok_pc)) }
    }
}

/**
 * El diálogo de exportar de Android (`ExportarMudanzaDialog`): primero lo que
 * hay que saber y luego los campos. El secreto (PIN o frase de desbloqueo) se
 * comprueba **antes** de elegir dónde guardar; después, el selector del
 * sistema (`Ficheros.guardar`): la app no manda el fichero a ningún sitio.
 */
@Composable
private fun DialogoExportarMudanza(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alHecho: (String) -> Unit) {
    val ambito = rememberCoroutineScope()
    val telefono = servicios.conDispositivo
    var secreto by remember { mutableStateOf("") }
    // En el PC la frase la elige la app (O89, decisión del usuario del 14-11):
    // sin PIN, la frase es lo único que abre el fichero, y 13 palabras al azar
    // (`Frase.proponer`, ~91 bits, la de la copia) no se adivinan como una
    // inventada. En el teléfono, la de siempre: la escribe la persona y el PIN
    // es el segundo secreto.
    var frase by remember { mutableStateOf(if (telefono) "" else es.secureaudit.p2pmsg.storage.Frase.proponer()) }
    var repetida by remember { mutableStateOf("") }
    var apuntada by remember { mutableStateOf(false) }
    var conMensajes by remember { mutableStateOf(true) }
    var trabajando by remember { mutableStateOf(false) }
    var secretoMal by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var hecho by remember { mutableStateOf<Long?>(null) }
    hecho?.let { b -> alHecho(textoDelAparato(Res.string.mudanza_hecha, Res.string.mudanza_hecha_pc, tamano(b))); hecho = null }

    val corta = frase.length < Mudanza.MIN_FRASE
    val distintas = telefono && frase.isNotEmpty() && repetida.isNotEmpty() && frase != repetida
    val listo = secreto.isNotEmpty() && !corta && !trabajando && (if (telefono) frase == repetida else apuntada)
    val tituloGuardar = stringResource(Res.string.mudanza_exportar)
    val sugerido = "privchat-${servicios.engine.peerId.take(8)}.privchat-mudanza"
    val gris = MaterialTheme.colorScheme.onSurfaceVariant

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(textoDelAparato(Res.string.mudanza_titulo, Res.string.mudanza_titulo_pc)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    stringResource(if (telefono) Res.string.mudanza_frase_aviso else Res.string.mudanza_frase_aviso_pc),
                    style = MaterialTheme.typography.bodySmall,
                    color = gris,
                )
                Spacer(Modifier.height(10.dp))
                if (telefono) {
                    CampoPin(secreto, stringResource(Res.string.mudanza_pin_label), { secreto = it; secretoMal = false }, enabled = !trabajando)
                } else {
                    OutlinedTextField(
                        value = secreto, onValueChange = { secreto = it; secretoMal = false }, singleLine = true, enabled = !trabajando,
                        label = { Text(stringResource(Res.string.mudanza_desbloqueo_label)) },
                        visualTransformation = PasswordVisualTransformation(), isError = secretoMal,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (secretoMal) {
                    Text(
                        if (telefono) stringResource(Res.string.pin_wrong) else mensajeDeAlmacen(ErrorDeAlmacen.FraseIncorrecta()),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (!telefono) {
                    // La frase elegida por la app, a la vista para apuntarla; sin
                    // copiar al portapapeles, que se quedaría allí.
                    Text(stringResource(Res.string.mudanza_frase_label), style = MaterialTheme.typography.labelMedium, color = gris)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        frase,
                        style = MaterialTheme.typography.bodyLarge,
                        fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(enabled = !trabajando, onClick = { frase = es.secureaudit.p2pmsg.storage.Frase.proponer(); apuntada = false }) {
                            Text(stringResource(Res.string.mudanza_frase_otra))
                        }
                    }
                    // Toda la fila marca, no solo el cuadrado.
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable(enabled = !trabajando) { apuntada = !apuntada },
                    ) {
                        Checkbox(checked = apuntada, onCheckedChange = { apuntada = it }, enabled = !trabajando)
                        Text(stringResource(Res.string.mudanza_frase_apuntada), style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                OutlinedTextField(
                    value = frase, onValueChange = { frase = it }, singleLine = true, enabled = !trabajando,
                    label = { Text(stringResource(Res.string.mudanza_frase_label)) },
                    visualTransformation = PasswordVisualTransformation(), isError = frase.isNotEmpty() && corta,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (frase.isNotEmpty() && corta) {
                    Text(
                        stringResource(Res.string.mudanza_frase_corta, Mudanza.MIN_FRASE),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = repetida, onValueChange = { repetida = it }, singleLine = true, enabled = !trabajando,
                    label = { Text(stringResource(Res.string.mudanza_frase_repetir)) },
                    visualTransformation = PasswordVisualTransformation(), isError = distintas,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (distintas) {
                    Text(
                        stringResource(Res.string.mudanza_frases_no_coinciden),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                }
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = conMensajes, onCheckedChange = { conMensajes = it }, enabled = !trabajando)
                    Text(stringResource(Res.string.mudanza_incluir_mensajes), style = MaterialTheme.typography.bodyMedium)
                }
                Text(textoDelAparato(Res.string.mudanza_sin_adjuntos, Res.string.mudanza_sin_adjuntos_pc), style = MaterialTheme.typography.labelSmall, color = gris)
                // Los mapas no viajan, como los adjuntos (docs/diseno-lugar-en-mapa.md §7.3).
                Text(stringResource(Res.string.mudanza_sin_mapas), style = MaterialTheme.typography.labelSmall, color = gris)
                // El material es v3 desde la 2.4: una versión anterior lo rechaza.
                Text(textoDelAparato(Res.string.mudanza_version_destino, Res.string.mudanza_version_destino_pc), style = MaterialTheme.typography.labelSmall, color = gris)
                fallo?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(textoDeErrorDeMudanza(it), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (trabajando) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(Res.string.mudanza_creando), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = listo, onClick = {
                trabajando = true
                fallo = null
                secretoMal = false
                val elSecreto = secreto
                ambito.launch {
                    // El secreto antes que el selector: con uno equivocado no se
                    // elige dónde guardar nada.
                    val ok = withContext(Dispatchers.IO) { runCatching { comprobarSecretoMudanza(servicios, elSecreto) }.getOrDefault(false) }
                    if (!ok) {
                        trabajando = false
                        secretoMal = true
                        return@launch
                    }
                    Ficheros.guardar(tituloGuardar, sugerido) { destino ->
                        if (destino == null) {
                            trabajando = false
                        } else {
                            val f = frase.toCharArray()
                            ambito.launch {
                                val r = withContext(NonCancellable + Dispatchers.IO) {
                                    try {
                                        runCatching { exportarMudanza(servicios, elSecreto, f, conMensajes, destino) }
                                    } finally {
                                        f.fill(' ')
                                    }
                                }
                                trabajando = false
                                r.onSuccess { b ->
                                    // En el iPhone, ahora se ofrece el fichero (Archivos, AirDrop…).
                                    Ficheros.terminar(destino)
                                    hecho = b
                                }.onFailure { e ->
                                    Registro.w(TAG, "Exportar la mudanza fallo", e)
                                    if (e is ErrorDeAlmacen.PinIncorrecto || e is ErrorDeAlmacen.FraseIncorrecta) secretoMal = true else fallo = e
                                }
                            }
                        }
                    }
                }
            }) { Text(stringResource(Res.string.mudanza_exportar)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

// ---------------- Restaurar en un paso desde la bienvenida (O76) ----------------

/**
 * true si la identidad abierta no tiene nada que perder: ni contactos, ni
 * grupos, ni canales, ni notas, ni monedero. Es la condición para que
 * «Restaurar» desde la bienvenida la sustituya sin preguntar, como Android
 * desde la lista vacía (`AppServices.factoryReset` antes de colocar).
 */
internal fun identidadVacia(servicios: ServiciosEscritorio): Boolean = runCatching {
    val e = servicios.engine.state.value
    if (e.contacts.isNotEmpty() || e.grupos.isNotEmpty()) return@runCatching false
    // La base también, por si el estado aún no se refrescó.
    if (servicios.ajustes.listContacts().isNotEmpty()) return@runCatching false
    val c = servicios.canales.state.value
    if (c.propios.isNotEmpty() || c.suscritos.isNotEmpty()) return@runCatching false
    if (servicios.ajustes.listCanalesPropios().isNotEmpty() || servicios.ajustes.listSuscripciones().isNotEmpty()) return@runCatching false
    e.notas?.let { n -> if (!e.conversations[n.peerId].isNullOrEmpty()) return@runCatching false }
    // Un monedero creado es dinero: se recupera con su semilla, pero no se tira sin preguntar.
    if (Fichero(servicios.carpeta, AlmacenMonedero.CARPETA).hijos()?.any { it.name in AlmacenMonedero.FICHEROS } == true) return@runCatching false
    true
}.getOrDefault(false)
