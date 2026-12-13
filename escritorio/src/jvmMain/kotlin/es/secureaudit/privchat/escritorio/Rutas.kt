package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.attribute.UserDefinedFileAttributeView
import java.util.Locale

private const val TAG = "Rutas"

/**
 * Donde vive el perfil de PrivChat en un PC, y donde **no** debe vivir.
 *
 * En Android la respuesta es `/data/data/<paquete>`, que Android aisla de las
 * demas aplicaciones y nadie sincroniza. En un PC no hay nada de eso: el
 * directorio lo elige uno, cualquier programa del mismo usuario puede leerlo,
 * y encima media docena de servicios de nube estan deseando copiarlo a un
 * servidor ajeno. Las dos cosas se dicen en la pantalla; esta clase se ocupa
 * de la segunda, que si se puede evitar.
 */
object Rutas {

    /** Variable de entorno para llevar el perfil a otro sitio, como `--datos` en el bot. */
    const val VARIABLE = "PRIVCHAT_DATOS"

    /**
     * Los tres sistemas en los que corre el escritorio. Se pasa como parametro
     * en vez de leerse dentro para que las pruebas puedan ejercitar las ramas
     * de los otros dos sistemas desde cualquiera de ellos.
     */
    enum class Sistema {
        WINDOWS, MAC, LINUX;

        companion object {
            fun actual(): Sistema {
                val nombre = System.getProperty("os.name").lowercase(Locale.ROOT)
                return when {
                    nombre.startsWith("windows") -> WINDOWS
                    nombre.startsWith("mac") || nombre.contains("darwin") -> MAC
                    else -> LINUX
                }
            }
        }
    }

    /**
     * El directorio por defecto:
     *
     * - **Windows**: `%LOCALAPPDATA%\PrivChat`. `LOCALAPPDATA` y no `APPDATA`
     *   a proposito: `APPDATA` es el perfil **movil**, que en un dominio se
     *   copia al servidor al cerrar sesion. Y nunca Documentos ni Escritorio,
     *   que es justo lo que la «copia de seguridad» de OneDrive redirige.
     * - **macOS**: `~/Library/Application Support/PrivChat`, que es donde Apple
     *   manda guardar los datos de una aplicacion. Nunca Escritorio ni
     *   Documentos: con «Escritorio y Documentos» de iCloud activado, esas dos
     *   carpetas viven en iCloud enteras. Application Support entra en Time
     *   Machine por defecto, y por eso [marcarFueraDeCopias] se aplica al
     *   crear el perfil (docs/diseno-apple.md §6.1).
     * - **Linux**: `$XDG_DATA_HOME/privchat` o `~/.local/share/privchat`.
     */
    fun porDefecto(
        entorno: Map<String, String> = System.getenv(),
        inicio: String? = null,
        sistema: Sistema = Sistema.actual(),
    ): File {
        entorno[VARIABLE]?.takeIf { it.isNotBlank() }?.let { return File(it) }
        val casa = inicio ?: System.getProperty("user.home")
        return when (sistema) {
            Sistema.WINDOWS -> {
                val local = entorno["LOCALAPPDATA"]?.takeIf { it.isNotBlank() }
                    ?: File(casa, "AppData\\Local").absolutePath
                File(local, "PrivChat")
            }
            Sistema.MAC -> File(casa, "Library/Application Support/PrivChat")
            Sistema.LINUX -> {
                val datos = entorno["XDG_DATA_HOME"]?.takeIf { it.isNotBlank() }
                    ?: File(casa, ".local/share").absolutePath
                File(datos, "privchat")
            }
        }
    }

    fun esWindows(): Boolean = Sistema.actual() == Sistema.WINDOWS

    fun esMac(): Boolean = Sistema.actual() == Sistema.MAC

    /**
     * En macOS, marca el directorio para que **Time Machine no lo copie**: el
     * atributo extendido `com.apple.metadata:com_apple_backup_excludeItem`,
     * que es el mismo que pone `tmutil addexclusion`. Una copia de Time
     * Machine en un disco externo o en un NAS es una copia del perfil entero
     * —base cifrada, sello, semilla del onion— fuera de este PC, que es justo
     * lo que la premisa prohibe sin decirlo.
     *
     * En los otros dos sistemas no hace nada. Si el sistema de ficheros no
     * admite atributos extendidos, se anota y se sigue: es una defensa mas, no
     * la unica (la frase sigue cifrando todo).
     *
     * @return true si el atributo esta puesto al salir.
     */
    fun marcarFueraDeCopias(dir: File, sistema: Sistema = Sistema.actual()): Boolean {
        if (sistema != Sistema.MAC) return false
        return runCatching {
            val vista = Files.getFileAttributeView(dir.toPath(), UserDefinedFileAttributeView::class.java)
                ?: return false
            if (vista.list().contains(ATRIBUTO_SIN_COPIA)) return true
            vista.write(ATRIBUTO_SIN_COPIA, ByteBuffer.wrap("com.apple.backupd".toByteArray(Charsets.UTF_8)))
            true
        }.getOrElse {
            Registro.w(TAG, "No se pudo excluir el perfil de Time Machine", it)
            false
        }
    }

    /** El atributo extendido que Time Machine respeta. */
    const val ATRIBUTO_SIN_COPIA = "com.apple.metadata:com_apple_backup_excludeItem"

    /**
     * Si esta ruta cae dentro de una carpeta que alguien sincroniza con una
     * nube. Se comprueba **en cada apertura** y no solo al estrenar: esa
     * copia de seguridad se activa meses despues, y entonces el perfil entero
     * —base cifrada, sello, semilla del onion— empieza a viajar a un servidor
     * ajeno sin que nadie diga nada.
     *
     * Lo que se detecta es la **raiz**: se compara la ruta real (resueltos los
     * enlaces) componente a componente contra las carpetas que cada servicio
     * declara. Comparar por nombre («¿tiene "OneDrive" dentro?») daria falsos
     * positivos con cualquier carpeta que se llame asi.
     *
     * @return el nombre del servicio, o null si no se detecta ninguno.
     */
    fun nubeQueLaSincroniza(
        dir: File,
        entorno: Map<String, String> = System.getenv(),
        inicio: String? = null,
        sistema: Sistema = Sistema.actual(),
    ): String? {
        val real = runCatching { dir.canonicalFile }.getOrElse { dir.absoluteFile }
        for ((nombre, raiz) in raicesDeNube(entorno, inicio, sistema)) {
            val raizReal = runCatching { raiz.canonicalFile }.getOrElse { raiz.absoluteFile }
            if (dentroDe(real, raizReal)) return nombre
        }
        return null
    }

    /** true si [hijo] esta dentro de [padre], comparando por componentes. */
    fun dentroDe(hijo: File, padre: File): Boolean {
        var actual: File? = hijo
        while (actual != null) {
            if (actual == padre) return true
            actual = actual.parentFile
        }
        return false
    }

    /**
     * Las raices que declaran los servicios de nube, no una lista de nombres.
     * Lo que cada uno deja en el entorno o en su configuracion:
     *
     * - OneDrive: `%OneDrive%`, `%OneDriveCommercial%`, `%OneDriveConsumer%`.
     * - Dropbox: `info.json` con la ruta de cada cuenta.
     * - Google Drive: la letra que monta DriveFS, y `~/Google Drive`.
     * - iCloud: `~/iCloudDrive` (Windows con iCloud instalado).
     * - Nextcloud/ownCloud y Mega, por su carpeta por defecto.
     * - **macOS**: `~/Library/Mobile Documents` es iCloud Drive entero; si
     *   «Escritorio y Documentos» esta activado, `~/Desktop` y `~/Documents`
     *   tambien son iCloud (se sabe porque existe `com~apple~CloudDocs/Desktop`);
     *   y desde macOS 12.1 **todas** las nubes de terceros montan en
     *   `~/Library/CloudStorage/<Servicio>-<cuenta>`, asi que el nombre del
     *   servicio sale del propio directorio.
     */
    fun raicesDeNube(
        entorno: Map<String, String> = System.getenv(),
        inicio: String? = null,
        sistema: Sistema = Sistema.actual(),
    ): List<Pair<String, File>> {
        val casa = File(inicio ?: System.getProperty("user.home"))
        val raices = mutableListOf<Pair<String, File>>()
        if (sistema == Sistema.MAC) {
            val movil = File(casa, "Library/Mobile Documents")
            raices += "iCloud" to movil
            if (File(movil, "com~apple~CloudDocs/Desktop").isDirectory) {
                raices += "iCloud" to File(casa, "Desktop")
                raices += "iCloud" to File(casa, "Documents")
            }
            File(casa, "Library/CloudStorage").listFiles()?.filter { it.isDirectory }?.forEach {
                raices += nombreDeServicio(it.name) to it
            }
        }
        for (clave in listOf("OneDrive", "OneDriveCommercial", "OneDriveConsumer")) {
            entorno[clave]?.takeIf { it.isNotBlank() }?.let { raices += "OneDrive" to File(it) }
        }
        // Dropbox declara sus cuentas en info.json; basta con la ruta de cada una.
        for (base in listOfNotNull(entorno["LOCALAPPDATA"], entorno["APPDATA"])) {
            val info = File(File(base), "Dropbox/info.json")
            if (info.isFile) {
                Regex("\"path\"\\s*:\\s*\"(.*?)\"").findAll(runCatching { info.readText() }.getOrDefault(""))
                    .forEach { raices += "Dropbox" to File(it.groupValues[1].replace("\\\\", "\\")) }
            }
        }
        val info = File(casa, ".dropbox/info.json")
        if (info.isFile) {
            Regex("\"path\"\\s*:\\s*\"(.*?)\"").findAll(runCatching { info.readText() }.getOrDefault(""))
                .forEach { raices += "Dropbox" to File(it.groupValues[1]) }
        }
        raices += "Google Drive" to File(casa, "Google Drive")
        raices += "Google Drive" to File(casa, "GoogleDrive")
        raices += "iCloud" to File(casa, "iCloudDrive")
        raices += "Nextcloud" to File(casa, "Nextcloud")
        raices += "ownCloud" to File(casa, "ownCloud")
        raices += "MEGA" to File(casa, "MEGA")
        raices += "Dropbox" to File(casa, "Dropbox")
        raices += "OneDrive" to File(casa, "OneDrive")
        return raices.filter { it.second.path.isNotBlank() }
    }

    /**
     * `OneDrive-Personal` → «OneDrive», `GoogleDrive-alguien@gmail.com` →
     * «Google Drive», `Dropbox` → «Dropbox». Lo que hay antes del primer guion
     * es el proveedor, tal como macOS lo monta en `CloudStorage`.
     */
    internal fun nombreDeServicio(carpeta: String): String =
        when (val proveedor = carpeta.substringBefore('-')) {
            "GoogleDrive" -> "Google Drive"
            "" -> carpeta
            else -> proveedor
        }
}
