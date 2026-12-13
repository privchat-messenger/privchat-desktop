package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.Nativo
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/*
 * Las capturas de la Mac App Store, dibujadas SIN PANTALLA.
 *
 * Apple exige capturas de la app corriendo en macOS, y el Mac de alquiler no
 * da sesion grafica nuestra (la consola es de otro usuario) ni permiso de
 * administrador. La salida no es un montaje: es la interfaz de verdad,
 * compuesta y rasterizada por el mismo skia que pinta la ventana, en el propio
 * Mac. Lo unico que no sale es el marco de la ventana, que lo pone el sistema.
 *
 *   PrivChat --capturas <carpeta> [idioma]
 *
 * Usa el mismo modo de demostracion que las capturas del iPhone (Demo.kt):
 * contactos y conversacion de ejemplo en un perfil de prueba.
 */

/** 2880x1800 es el tamano grande que acepta la Mac App Store (1440x900 a 2x). */
private const val ANCHO = 2880
private const val ALTO = 1800

/**
 * Las de las demás tiendas (23-11-2026) usan lo mismo con más opciones, todas
 * con valor por defecto para que la orden de siempre dé lo de siempre:
 * `--tamano 2560x1600`, `--escala 2`, `--pantallas lista,abrir:Bob,ajustes-almacenamiento`
 * y `--fotos <carpeta>` (fotos CC0: la demostración pasa a ser la de las tiendas, Demo.kt).
 */
internal fun capturasEscritorio(
    dir: File,
    salida: File,
    idioma: String,
    ancho: Int = ANCHO,
    alto: Int = ALTO,
    escala: Float = 2f,
    pantallas: List<String> = listOf("lista", "chat", "identidad", "ajustes", "presentacion"),
    fotos: File? = null,
) {
    salida.mkdirs()
    Imagenes.desactivarFicherosTemporales()
    val hayNativa = Nativo.cargar()
    println("capturas: perfil en $dir, nativa=$hayNativa")
    fotos?.listFiles { f -> f.isFile && f.name.lowercase().endsWith(".jpg") }?.let { lista ->
        ModoCapturas.fotos = lista.associate { it.name to it.readBytes() }
        ModoCapturas.idioma = idioma
        println("capturas: ${lista.size} fotos de ${fotos}")
    }
    val pantalla = mutableStateOf<String?>("lista")
    val escena = ImageComposeScene(width = ancho, height = alto, density = Density(escala)) {
        Raiz(
            dir, hayNativa = hayNativa, estrenarDePrueba = true,
            demoDePrueba = idioma, pantallaDePrueba = pantalla.value,
        )
    }
    var reloj = 0L
    fun dibujar(segundos: Double) {
        val pasos = (segundos * 10).toInt().coerceAtLeast(1)
        repeat(pasos) {
            reloj += 100_000_000L
            escena.render(reloj)
            Thread.sleep(100)
        }
    }
    // El primer dibujo abre el almacen, siembra la demostracion y arranca Tor;
    // se le dan 25 s para que la cabecera no salga «conectando».
    dibujar(25.0)
    var n = 1
    for (cual in pantallas) {
        // «abrir:@grupo» → «abrir:<nombre del grupo en este idioma>» (ver [tituloTienda]).
        pantalla.value = if (cual.startsWith("abrir:@")) {
            "abrir:" + (tituloTienda(cual.removePrefix("abrir:@")) ?: cual.removePrefix("abrir:"))
        } else cual
        println("  pantalla: ${pantalla.value}")
        dibujar(if (cual == "lista") 1.5 else 3.0)
        val imagen = escena.render(reloj)
        val png = imagen.encodeToData(EncodedImageFormat.PNG) ?: error("no se pudo codificar $cual")
        val nombre = cual.replace(Regex("[^A-Za-z0-9-]"), "-").trim('-')
        val f = File(salida, "%02d-%s.png".format(n, nombre))
        f.writeBytes(png.bytes)
        println("  ${f.name}: ${f.length() / 1024} KiB")
        n++
        // Volver a la lista entre pantallas, para que la siguiente se abra sola.
        pantalla.value = null
        dibujar(1.0)
    }
    escena.close()
    kotlin.system.exitProcess(0)
}

/*
 * El VIDEO que pide la revision de Apple (guideline 2.1, cuenta nueva): la app
 * de macOS en uso, de principio a fin. Como el Mac de alquiler no da sesion
 * grafica nuestra, se dibuja igual que las capturas —el mismo skia que pinta
 * la ventana— pero fotograma a fotograma, y luego `montar-video.swift` los
 * junta en un `.mp4` con AVFoundation. Lo que se ve es la interfaz de verdad.
 */

/** 1440x900 a 12 fotogramas: suficiente para que se lea todo y no pesa. */
private const val VIDEO_ANCHO = 1440
private const val VIDEO_ALTO = 900
private const val VIDEO_FPS = 12

internal fun videoEscritorio(dir: File, salida: File, idioma: String) {
    salida.mkdirs()
    Imagenes.desactivarFicherosTemporales()
    val hayNativa = Nativo.cargar()
    println("video: perfil en $dir, nativa=$hayNativa")
    val pantalla = mutableStateOf<String?>(null)
    val escena = ImageComposeScene(width = VIDEO_ANCHO, height = VIDEO_ALTO, density = Density(1f)) {
        Raiz(
            dir, hayNativa = hayNativa, estrenarDePrueba = true,
            demoDePrueba = idioma, pantallaDePrueba = pantalla.value,
        )
    }
    var reloj = 0L
    var n = 0
    val paso = 1_000_000_000L / VIDEO_FPS
    fun grabar(segundos: Double) {
        repeat((segundos * VIDEO_FPS).toInt().coerceAtLeast(1)) {
            reloj += paso
            val imagen = escena.render(reloj)
            val png = imagen.encodeToData(EncodedImageFormat.PNG) ?: return@repeat
            n++
            File(salida, "%05d.png".format(n)).writeBytes(png.bytes)
            Thread.sleep(1000L / VIDEO_FPS)
        }
    }
    // El guion: arranque (crea la identidad y conecta con Tor), la lista de
    // conversaciones, una conversacion, la identidad con la huella, los ajustes
    // y la presentacion. Es el recorrido normal de quien la abre por primera vez.
    grabar(22.0)
    for ((cual, segundos) in listOf(
        null to 3.0, "chat" to 6.0, null to 2.0, "identidad" to 5.0,
        null to 1.5, "ajustes" to 6.0, null to 1.5, "presentacion" to 5.0,
    )) {
        pantalla.value = cual
        grabar(segundos)
    }
    escena.close()
    println("fotogramas: $n en $salida")
    kotlin.system.exitProcess(0)
}
