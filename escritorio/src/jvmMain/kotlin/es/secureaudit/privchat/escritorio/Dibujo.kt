package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.Registro
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * **Cómo se dibuja la ventana**: con la tarjeta gráfica o por software.
 *
 * Compose Desktop dibuja con skiko, que en Windows usa Direct3D. En una máquina
 * virtual la tarjeta es de mentira, y ahí se vio (17-09-2026, VM Windows 10 en
 * VMware): textos de la barra que desaparecían al pasar el ratón, fondos más
 * claros de lo que son y avatares sin círculo. Con `SKIKO_RENDER_API=SOFTWARE`
 * todo salía bien. Nadie que instale PrivChat en una VM va a saber eso, así
 * que se decide aquí, **antes de abrir la ventana**, porque skiko lo lee una
 * sola vez:
 *
 * En Linux pasa algo parecido con OpenGL sobre la tarjeta de VMware
 * (`vmwgfx`; 08-11-2026, Kali en VMware): en cuanto algo lee la ventana desde
 * X —un capturador o un grabador de pantalla, `import -window root`—, la
 * tarjeta se queda con esa imagen y la alterna con la de verdad. Se veía una
 * llamada parpadear entre el presente y el fotograma del momento de la
 * captura, y una pantalla ya aceptada volver a salir. Por software, no.
 *
 * 1. Si ya viene pedido desde fuera (`-Dskiko.renderApi` o
 *    `SKIKO_RENDER_API`), manda eso y no se toca.
 * 2. Si la persona lo pidió en Ajustes, por software.
 * 3. Si la tarjeta es virtual (en Windows por su nombre, en Linux por su
 *    controlador), por software.
 * 4. Si no, lo que skiko elija, que en una máquina de verdad va más fluido.
 *
 * **La excepción a la regla de [Preferencias]**: lo que se elige en Ajustes se
 * guarda en un fichero suelto ([FICHERO]) en la carpeta de datos y **no**
 * dentro del almacén cifrado, porque hay que leerlo antes de la frase. Solo
 * dice que esta máquina dibuja sin aceleración; nada de quién la usa. Que la
 * carpeta existe ya lo cuenta la carpeta.
 */
object Dibujo {

    /** Por qué se dibuja como se dibuja. Lo enseña Ajustes. */
    enum class Motivo {
        /** Venía pedido desde fuera: propiedad o variable de entorno. */
        DE_FUERA,

        /** Lo pidió la persona en Ajustes. */
        PEDIDO,

        /** Windows o Linux con una tarjeta virtual. */
        MAQUINA_VIRTUAL,

        /** Con la tarjeta gráfica, lo normal. */
        ACELERADO,
    }

    /** Marca vacía: si existe, se dibuja por software. */
    const val FICHERO = "dibujo-software"

    private const val TAG = "Dibujo"
    private const val PROPIEDAD = "skiko.renderApi"
    private const val VARIABLE = "SKIKO_RENDER_API"

    /**
     * Nombres de tarjetas virtuales, tal como los da el controlador. Basta con
     * que el nombre **contenga** uno de estos.
     *
     * «Microsoft Basic Display Adapter» **no** está a propósito: el registro
     * lo conserva en muchos PC de verdad desde la instalación de Windows, y
     * con él se quitaría la aceleración a quien no le hace falta.
     */
    val VIRTUALES = listOf(
        "VMware SVGA",
        "VirtualBox",
        "Hyper-V",
        "Parallels",
        "QXL",
        "Red Hat VirtIO",
        "Citrix",
    )

    /**
     * Controladores de vídeo de Linux que son de una máquina virtual, tal como
     * los da `/sys/class/drm/card<N>/device/driver`. Se mira el **controlador**
     * y no el fabricante de la máquina: una VM con la tarjeta de verdad pasada
     * por dentro da el controlador de esa tarjeta y conserva la aceleración.
     *
     * Visto fallar: `vmwgfx` (VMware). Los demás son las tarjetas emuladas de
     * VirtualBox, QEMU/KVM y Hyper-V, que tampoco son una GPU de verdad.
     * `simpledrm` **no** está: lo usan PC de verdad mientras arrancan.
     */
    val VIRTUALES_LINUX = setOf(
        "vmwgfx",
        "vboxvideo",
        "qxl",
        "virtio_gpu",
        "bochs",
        "bochs-drm",
        "cirrus",
        "cirrus-qemu",
        "hyperv_drm",
    )

    /** Lo que se decidió al arrancar; Ajustes lo lee para explicarlo. */
    @Volatile
    var motivo: Motivo = Motivo.ACELERADO
        private set

    /** La carpeta de datos del arranque, para que Ajustes guarde la marca. */
    @Volatile
    var carpeta: File? = null
        private set

    /** Si la persona pidió en Ajustes dibujar por software. */
    fun pedido(dir: File): Boolean = File(dir, FICHERO).isFile

    /**
     * Guarda o quita la marca. Se aplica **al volver a abrir** el programa:
     * skiko ya eligió al arrancar.
     */
    fun pedir(dir: File, software: Boolean) {
        val marca = File(dir, FICHERO)
        runCatching {
            if (software) {
                dir.mkdirs()
                marca.writeText("")
            } else {
                marca.delete()
            }
        }.onFailure { Registro.w(TAG, "No se pudo guardar la preferencia de dibujo", it) }
    }

    /** Si alguno de estos nombres de tarjeta es de una máquina virtual. */
    fun esVirtual(tarjetas: List<String>): Boolean =
        tarjetas.any { t -> VIRTUALES.any { t.contains(it, ignoreCase = true) } }

    /** Si alguno de estos controladores de Linux es de una máquina virtual. */
    fun esVirtualLinux(controladores: List<String>): Boolean =
        controladores.any { it.lowercase() in VIRTUALES_LINUX }

    /**
     * Qué hacer, sin efectos: la lógica entera, para poder probarla.
     * [maquinaVirtual] solo se consulta si no viene decidido antes.
     */
    fun decidir(
        deFuera: Boolean,
        pedido: Boolean,
        maquinaVirtual: () -> Boolean,
    ): Motivo = when {
        deFuera -> Motivo.DE_FUERA
        pedido -> Motivo.PEDIDO
        maquinaVirtual() -> Motivo.MAQUINA_VIRTUAL
        else -> Motivo.ACELERADO
    }

    /** Si la tarjeta de este sistema es virtual; en otros sistemas, no. */
    internal fun esMaquinaVirtual(sistema: String): Boolean = when {
        sistema.startsWith("Windows") -> esVirtual(tarjetasWindows())
        sistema.startsWith("Linux") -> esVirtualLinux(controladoresLinux())
        else -> false
    }

    /** Decide y lo aplica. Llamar **antes** de `application {}`. */
    fun aplicar(dir: File) {
        carpeta = dir
        val deFuera = !System.getProperty(PROPIEDAD).isNullOrBlank() ||
            !System.getenv(VARIABLE).isNullOrBlank()
        val sistema = System.getProperty("os.name").orEmpty()
        motivo = decidir(deFuera, pedido(dir)) { esMaquinaVirtual(sistema) }
        if (motivo == Motivo.PEDIDO || motivo == Motivo.MAQUINA_VIRTUAL) {
            System.setProperty(PROPIEDAD, "SOFTWARE")
        }
        Registro.i(TAG, "Dibujo: $motivo")
    }

    /**
     * Los nombres de las tarjetas gráficas de Windows, del registro.
     *
     * `reg query` y no WMI: tarda decenas de milisegundos en vez de segundos,
     * y viene en todas las versiones. Con plazo: si no contesta, se sigue como
     * siempre.
     */
    internal fun tarjetasWindows(): List<String> = runCatching {
        val proceso = ProcessBuilder(
            "reg", "query",
            "HKLM\\SYSTEM\\CurrentControlSet\\Control\\Class\\{4d36e968-e325-11ce-bfc1-08002be10318}",
            "/s", "/v", "DriverDesc",
        ).redirectErrorStream(true).start()
        // Primero el plazo y luego leer: leer antes esperaria sin limite a un
        // `reg` colgado. La salida son unas pocas lineas, caben en la tuberia.
        if (!proceso.waitFor(3, TimeUnit.SECONDS)) {
            proceso.destroyForcibly()
            emptyList()
        } else {
            leerDriverDesc(proceso.inputStream.bufferedReader().readText())
        }
    }.getOrElse {
        Registro.w(TAG, "No se pudieron leer las tarjetas graficas", it)
        emptyList()
    }

    /**
     * Los controladores de las tarjetas de Linux: el nombre del enlace
     * `/sys/class/drm/card<N>/device/driver` (en la Kali de VMware, `vmwgfx`).
     * Solo `card<N>`, no sus salidas (`card0-Virtual-1`…). Sin `/sys`, nada.
     */
    internal fun controladoresLinux(drm: File = File("/sys/class/drm")): List<String> = runCatching {
        drm.listFiles().orEmpty()
            .filter { Regex("card\\d+").matches(it.name) }
            .mapNotNull { tarjeta ->
                // Sin enlace, canonicalFile devolvería la propia ruta («driver»).
                val enlace = File(tarjeta, "device/driver")
                if (enlace.exists()) enlace.canonicalFile.name.ifEmpty { null } else null
            }
    }.getOrElse {
        Registro.w(TAG, "No se pudieron leer los controladores de video", it)
        emptyList()
    }

    /** Saca los valores de `DriverDesc` de la salida de `reg query`. */
    internal fun leerDriverDesc(salida: String): List<String> =
        salida.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("DriverDesc") }
            .mapNotNull { linea ->
                val i = linea.indexOf("REG_SZ")
                if (i < 0) null else linea.substring(i + "REG_SZ".length).trim().ifEmpty { null }
            }
            .toList()
}
