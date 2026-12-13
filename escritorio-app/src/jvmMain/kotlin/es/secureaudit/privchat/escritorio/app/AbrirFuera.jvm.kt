package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.escritorio.Rutas
import java.awt.Desktop
import java.io.File
import java.net.URI
import java.nio.file.FileAlreadyExistsException
import java.nio.file.FileSystems
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.PosixFilePermissions
import java.util.concurrent.TimeUnit

private const val TAG = "AbrirFuera"

/*
 * «Abrir fuera» y «Abrir con otra app de mapas» en el PC (ver AbrirFuera.kt).
 *
 * El temporal va a `java.io.tmpdir/privchat-fuera-<usuario>`: en Windows es
 * `%LOCALAPPDATA%\Temp` (por usuario, fuera de OneDrive y del perfil móvil),
 * en macOS `/var/folders/…` (por usuario y fuera de Time Machine) y en Linux
 * `/tmp`, compartido: por eso la carpeta se crea 0700 y se comprueba que es
 * nuestra y no un enlace antes de usarla. Cada gesto tiene su subcarpeta (el
 * fichero conserva su nombre, que es lo que el otro programa enseña) con la
 * hora en el nombre, y la limpieza borra las de más de una hora y, al salir
 * de la app, todas las de este proceso.
 *
 * En Linux no se usa `java.awt.Desktop`: carga GTK dentro del proceso, que
 * con Skia delante lo tumba (lo mismo que `FileDialog`); se usa `xdg-open`.
 */

private val esPosix: Boolean by lazy { FileSystems.getDefault().supportedFileAttributeViews().contains("posix") }

private val sistema: Rutas.Sistema by lazy { Rutas.Sistema.actual() }

private object TemporalesFuera {
    /** Las subcarpetas de este proceso: se borran al salir. */
    private val propias = mutableSetOf<File>()
    private var ganchoPuesto = false

    val raiz: File by lazy { prepararRaiz() }

    private fun prepararRaiz(): File {
        val base = File(System.getProperty("java.io.tmpdir"))
        val usuario = System.getProperty("user.name").orEmpty().filter { it.isLetterOrDigit() || it == '-' || it == '_' }.take(32)
        val dir = File(base, if (usuario.isEmpty()) "privchat-fuera" else "privchat-fuera-$usuario")
        return runCatching {
            val ruta = dir.toPath()
            if (!Files.exists(ruta, LinkOption.NOFOLLOW_LINKS)) {
                try {
                    if (esPosix) Files.createDirectory(ruta, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------")))
                    else Files.createDirectory(ruta)
                } catch (_: FileAlreadyExistsException) {
                    // Otro proceso la creó a la vez: se comprueba abajo como cualquiera.
                }
            }
            check(Files.isDirectory(ruta, LinkOption.NOFOLLOW_LINKS) && !Files.isSymbolicLink(ruta)) { "no es una carpeta" }
            if (esPosix) {
                // En un /tmp compartido otra cuenta podría haberla creado antes.
                check(Files.getOwner(ruta, LinkOption.NOFOLLOW_LINKS).name == System.getProperty("user.name")) { "no es nuestra" }
                Files.setPosixFilePermissions(ruta, PosixFilePermissions.fromString("rwx------"))
            }
            dir
        }.getOrElse {
            Registro.w(TAG, "Carpeta de temporales sospechosa; se usa una al azar", it)
            Files.createTempDirectory("privchat-fuera").toFile().also { otra -> synchronized(this) { propias += otra } }
        }
    }

    /** Escribe [bytes] en una subcarpeta nueva con [nombre]; null si no se pudo. */
    @Synchronized
    fun escribir(bytes: ByteArray, nombre: String): File? = runCatching {
        purgar()
        if (!ganchoPuesto) {
            ganchoPuesto = true
            Runtime.getRuntime().addShutdownHook(Thread({ borrarPropias() }, "privchat-fuera-limpieza"))
        }
        // createTempDirectory ya la crea 0700 en POSIX.
        val sub = Files.createTempDirectory(raiz.toPath(), "f${System.currentTimeMillis()}-").toFile()
        propias += sub
        val fichero: Path = File(sub, nombreFueraSeguro(nombre)).toPath()
        if (esPosix) Files.createFile(fichero, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))
        Files.write(fichero, bytes, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)
        fichero.toFile()
    }.onFailure { Registro.w(TAG, "No se pudo escribir el temporal", it) }.getOrNull()

    /** Las subcarpetas de más de [VIDA_TEMPORAL_FUERA_MS] (de esta sesión o de otras). */
    @Synchronized
    fun purgar() {
        val ahora = System.currentTimeMillis()
        raiz.listFiles()?.forEach { sub ->
            val hora = sub.name.removePrefix("f").substringBefore('-').toLongOrNull() ?: return@forEach
            if (ahora - hora > VIDA_TEMPORAL_FUERA_MS && sub.deleteRecursively()) propias -= sub
        }
    }

    @Synchronized
    private fun borrarPropias() {
        // En Windows lo que el otro programa tenga abierto no se deja borrar:
        // se queda para la limpieza de la próxima vez.
        propias.toList().forEach { if (it.deleteRecursively()) propias -= it }
    }
}

actual fun limpiarTemporalesFuera() {
    runCatching { TemporalesFuera.purgar() }.onFailure { Registro.w(TAG, "Limpieza de temporales", it) }
}

actual fun abrirFuera(bytes: ByteArray, nombre: String): Boolean {
    val fichero = TemporalesFuera.escribir(bytes, nombre) ?: return false
    return runCatching {
        when (sistema) {
            Rutas.Sistema.LINUX -> lanzar("xdg-open", fichero.absolutePath)
            else -> {
                if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
                    if (sistema == Rutas.Sistema.MAC) lanzar("/usr/bin/open", fichero.absolutePath) else false
                } else {
                    Desktop.getDesktop().open(fichero)
                    true
                }
            }
        }
    }.onFailure { Registro.w(TAG, "No se pudo abrir fuera", it) }.getOrDefault(false)
}

/** En un PC no hay hoja de compartir: «Guardar como…», y la persona decide dónde. */
actual fun compartirFichero(bytes: ByteArray, nombre: String): Boolean {
    val limpio = nombreFueraSeguro(nombre)
    var destino: Fichero? = null
    Ficheros.guardar(limpio, limpio) { destino = it }
    val f = destino ?: return false
    return runCatching {
        f.writeBytes(bytes)
        Ficheros.terminar(f)
        true
    }.onFailure { Registro.w(TAG, "No se pudo guardar el fichero", it) }.getOrDefault(false)
}

actual fun abrirLugarFuera(lat: Double, lon: Double, nombre: String?): Boolean = runCatching {
    val la = coordenadaFuera(lat, 90.0)
    val lo = coordenadaFuera(lon, 180.0)
    val geo = "geo:$la,$lo"
    val etiqueta = nombre?.trim()?.takeIf { it.isNotEmpty() }
    when (sistema) {
        Rutas.Sistema.WINDOWS -> when {
            windowsAbre("geo") -> navegar(geo)
            // La app Mapas de Windows. `collection` pone la chincheta con su
            // título; `_` y `~` separan campos, y codificarParaUrl los escapa.
            windowsAbre("bingmaps") ->
                navegar("bingmaps:?cp=$la~$lo&lvl=16&collection=point.${la}_${lo}_${codificarParaUrl(etiqueta ?: "$la, $lo")}")
            else -> false
        }
        Rutas.Sistema.MAC ->
            if (macAbre(geo)) navegar(geo)
            else navegar("maps://?ll=$la,$lo&q=${codificarParaUrl(etiqueta ?: "$la,$lo")}")
        Rutas.Sistema.LINUX -> {
            // En el snap no se ve la configuración de la casa y xdg-open pasa
            // por snapd, que rechaza los esquemas que no conoce: su código de
            // salida dice si se abrió.
            val enSnap = !System.getenv("SNAP").isNullOrBlank()
            if (!enSnap && salidaDe("xdg-mime", "query", "default", "x-scheme-handler/geo").isNullOrBlank()) false
            else lanzar("xdg-open", geo)
        }
    }
}.onFailure { Registro.w(TAG, "No se pudo abrir el lugar fuera", it) }.getOrDefault(false)

/** `Desktop.browse` con un esquema que no es http: en Windows y macOS lo entrega el sistema a su app. */
private fun navegar(url: String): Boolean {
    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
        Desktop.getDesktop().browse(URI(url))
        return true
    }
    return if (sistema == Rutas.Sistema.MAC) lanzar("/usr/bin/open", url) else false
}

/**
 * Si Windows tiene quien abra [esquema] SIN preguntar a la Tienda: un
 * programa clásico (`HKCR\<esquema>\shell\open\command`) o la app que la
 * persona eligió (`UserChoice`) con su clase registrada. `HKCR\bingmaps`
 * existe aunque se haya quitado Mapas (es un esbozo del sistema), así que
 * no basta con mirar que la clave esté.
 */
private fun windowsAbre(esquema: String): Boolean {
    val reg = File(System.getenv("SystemRoot") ?: "C:\\Windows", "System32\\reg.exe").path
    if (codigoDe(reg, "query", "HKCR\\$esquema\\shell\\open\\command") == 0) return true
    val eleccion = salidaDe(reg, "query", "HKCU\\Software\\Microsoft\\Windows\\Shell\\Associations\\UrlAssociations\\$esquema\\UserChoice", "/v", "ProgId")
        ?: return false
    val progId = eleccion.lineSequence().firstOrNull { it.contains("ProgId") && it.contains("REG_SZ") }
        ?.trim()?.split(Regex("\\s+"))?.lastOrNull()
        ?.takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c in "._-" } }
        ?: return false
    return codigoDe(reg, "query", "HKCR\\$progId\\shell\\open") == 0
}

/**
 * Si macOS tiene una app para [url] (`NSWorkspace URLForApplicationToOpenURL`
 * por JXA): abrir un esquema sin dueño saca el aviso «no hay aplicación» del
 * sistema, y eso es justo lo que no se quiere.
 */
private fun macAbre(url: String): Boolean {
    val js = "ObjC.import('AppKit'); var u = $.NSWorkspace.sharedWorkspace.URLForApplicationToOpenURL(" +
        "$.NSURL.URLWithString('" + url.replace("'", "") + "')); (u === undefined || u.isNil()) ? 'no' : 'si'"
    return salidaDe("/usr/bin/osascript", "-l", "JavaScript", "-e", js)?.trim() == "si"
}

/** Lanza [orden]: true si salió con 0 o sigue viva a los 5 s (ya ha lanzado el programa). */
private fun lanzar(vararg orden: String): Boolean = runCatching {
    val p = ProcessBuilder(*orden).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    if (p.waitFor(5, TimeUnit.SECONDS)) p.exitValue() == 0 else true
}.onFailure { Registro.w(TAG, "No se pudo lanzar ${orden.first()}", it) }.getOrDefault(false)

/** El código de salida de [orden], o null si no terminó en 5 s o no se pudo lanzar. */
private fun codigoDe(vararg orden: String): Int? = runCatching {
    val p = ProcessBuilder(*orden).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    if (p.waitFor(5, TimeUnit.SECONDS)) p.exitValue() else { p.destroyForcibly(); null }
}.getOrNull()

/** Lo que escribe [orden] si sale con 0 en 5 s; null en cualquier otro caso. */
private fun salidaDe(vararg orden: String): String? = runCatching {
    val p = ProcessBuilder(*orden).redirectErrorStream(true).start()
    // La salida se lee en otro hilo: si no, un proceso que escribe mucho se
    // bloquea con la tubería llena y el plazo no serviría de nada.
    var texto = ""
    val hilo = Thread({ texto = runCatching { p.inputStream.bufferedReader().readText() }.getOrDefault("") }, "privchat-fuera-salida")
    hilo.isDaemon = true
    hilo.start()
    if (!p.waitFor(5, TimeUnit.SECONDS)) {
        p.destroyForcibly()
        return@runCatching null
    }
    hilo.join(1_000)
    if (p.exitValue() == 0) texto else null
}.getOrNull()
