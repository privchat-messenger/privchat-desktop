package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.transport.ArtiNative
import java.io.File
import java.util.Locale

private const val TAG = "Nativo"

/**
 * Encontrar la biblioteca de arti en un PC, que no es lo mismo que en Android.
 *
 * En Android la pone el sistema en `nativeLibraryDir` y `System.loadLibrary`
 * la encuentra sola. Aqui hay tres sitios posibles y **el orden es una
 * decision de seguridad, no de comodidad**: cargar una biblioteca es ejecutar
 * su inicializador (`DllMain`, `.init_array`) dentro del proceso que tiene
 * abiertas la clave de contenido, la identidad y la semilla del servicio
 * onion. Por eso:
 *
 * 1. **La instalada gana.** Si esto corre desde un paquete de `jpackage`, la
 *    biblioteca que viaja con el paquete es la buena y no se mira nada mas.
 * 2. Despues, la que diga el propio programa (`-Dprivchat.nativo=...`), que es
 *    como se arranca en desarrollo desde Gradle.
 * 3. Y por ultimo el arbol de desarrollo (`nativo/<plataforma>/`).
 *
 * **Lo que nunca se mira**: variables de entorno, el directorio de trabajo y
 * el `PATH`. En Windows `java.library.path` incluye los dos ultimos, asi que
 * dejar que `loadLibrary` busque por su cuenta significa que cualquiera que
 * pueda escribir un `privchat_arti.dll` en el sitio adecuado elige que codigo
 * entra en este proceso. Por eso [ArtiNative.ruta] se fija siempre y no se
 * deja respaldo.
 */
object Nativo {

    /** Propiedad con la que Gradle dice donde esta la nativa en desarrollo. */
    const val PROPIEDAD = "privchat.nativo"

    /** El nombre del fichero en esta plataforma. */
    fun nombre(): String = when (Rutas.Sistema.actual()) {
        Rutas.Sistema.WINDOWS -> "privchat_arti.dll"
        Rutas.Sistema.MAC -> "libprivchat_arti.dylib"
        Rutas.Sistema.LINUX -> "libprivchat_arti.so"
    }

    /** `windows-x86_64`, `linux-x86_64`, `macos-aarch64`… tal como se llaman los directorios de `nativo/`. */
    fun plataforma(): String {
        val arco = System.getProperty("os.arch").lowercase(Locale.ROOT).let {
            when (it) {
                "amd64", "x86_64" -> "x86_64"
                "aarch64", "arm64" -> "aarch64"
                else -> it
            }
        }
        val sistema = when (Rutas.Sistema.actual()) {
            Rutas.Sistema.WINDOWS -> "windows"
            Rutas.Sistema.MAC -> "macos"
            Rutas.Sistema.LINUX -> "linux"
        }
        return "$sistema-$arco"
    }

    /**
     * Los candidatos, en orden. Cada uno se acepta solo si es un **fichero
     * normal** y existe; lo que no, ni se nombra.
     */
    fun candidatos(cual: String = nombre()): List<File> {
        val lista = mutableListOf<File>()
        // 1. La aplicacion instalada: Compose Desktop deja aqui los recursos
        //    por plataforma del paquete de jpackage.
        System.getProperty("compose.application.resources.dir")?.takeIf { it.isNotBlank() }?.let {
            lista += File(it, cual)
        }
        // 2. Lo que diga el propio arranque (Gradle en desarrollo).
        System.getProperty(PROPIEDAD)?.takeIf { it.isNotBlank() }?.let { lista += File(it, cual) }
        // 3. El arbol de desarrollo, por si se ejecuta a mano desde la raiz.
        lista += File("nativo/${plataforma()}/$cual")
        lista += File("../nativo/${plataforma()}/$cual")
        return lista
    }

    /**
     * Fija [ArtiNative.ruta] con el primer candidato que exista y carga.
     *
     * @return true si la biblioteca quedo cargada. Si devuelve false, el
     *   escritorio puede seguir abriendo el almacen y leyendo lo que ya tiene,
     *   pero **no hay red**: eso se dice en la pantalla, no se disimula.
     */
    fun cargar(): Boolean {
        prepararSqlite()
        val elegida = candidatos().firstOrNull { it.isFile }
        if (elegida == null) {
            Registro.w(TAG, "No se encuentra ${nombre()} para ${plataforma()}: sin red")
            return false
        }
        ArtiNative.ruta = elegida.canonicalFile.absolutePath
        val ok = ArtiNative.load()
        if (!ok) Registro.w(TAG, "No se pudo cargar ${elegida.absolutePath}")
        return ok
    }

    /** El nombre de la nativa del driver de SQLite (sqlite-jdbc) en esta plataforma. */
    fun nombreSqlite(): String = when (Rutas.Sistema.actual()) {
        Rutas.Sistema.WINDOWS -> "sqlitejdbc.dll"
        Rutas.Sistema.MAC -> "libsqlitejdbc.dylib"
        Rutas.Sistema.LINUX -> "libsqlitejdbc.so"
    }

    /**
     * Que el driver de SQLite cargue su nativa **desde el paquete**, no desde
     * una carpeta temporal.
     *
     * sqlite-jdbc lleva `libsqlitejdbc` dentro del jar y, si no se le dice
     * otra cosa, la extrae a `java.io.tmpdir` y la carga desde ahi. En macOS
     * ese fichero queda fuera del `.app`: sin sello de notarizacion que
     * Gatekeeper pueda comprobar, y en macOS 27 lo bloquea con «Apple could
     * not verify … is free of malware» antes de que la ventana exista. Es lo
     * que Apple vio al revisar la 1.1.1 de la Mac App Store (30-09-2026,
     * pauta 2.1(a)), con captura. En macOS 15 todavia pasaba.
     *
     * Con `org.sqlite.lib.path` y `org.sqlite.lib.name` el driver hace
     * `System.load` de esa ruta y no extrae nada. La biblioteca la copia el
     * empaquetado a los recursos de la aplicacion (`extraerSqlite` en
     * escritorio-app), donde la firma y la notarizacion la cubren como a las
     * demas nativas. Tiene que fijarse **antes** de que se toque el driver:
     * por eso va en [cargar], que es lo primero que hace el arranque.
     *
     * Solo si el fichero esta en los recursos del paquete: en desarrollo, o
     * si falta, el driver sigue como siempre. Y solo desde ahi, por la misma
     * regla que arriba: la ruta de una biblioteca que entra en este proceso
     * no la elige nadie mas.
     */
    fun prepararSqlite() {
        if (System.getProperty("org.sqlite.lib.path") != null) return
        val dir = System.getProperty("compose.application.resources.dir")?.takeIf { it.isNotBlank() } ?: return
        val fichero = File(dir, nombreSqlite())
        if (!fichero.isFile) return
        System.setProperty("org.sqlite.lib.path", fichero.canonicalFile.parent)
        System.setProperty("org.sqlite.lib.name", fichero.name)
        Registro.i(TAG, "SQLite: nativa del paquete, ${fichero.name}")
    }
}
