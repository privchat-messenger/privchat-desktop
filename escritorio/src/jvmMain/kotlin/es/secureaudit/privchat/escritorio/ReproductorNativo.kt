package es.secureaudit.privchat.escritorio

/**
 * Los vídeos de los chats y las historias con el GStreamer del sistema, en la
 * misma biblioteca nativa que la cámara y el H.264 (`privchat_camara`,
 * `camara-jni/src/h264_gst.rs`). **Solo Linux**.
 *
 * En un proceso no caben dos GStreamer: el de JavaFX Media y el del sistema
 * (el de [H264Nativo]) registran los mismos tipos en la GLib y el segundo se
 * rompe: JavaFX deja el visor en negro, o la cámara de una llamada se cuelga
 * (docs/diseno-privchat-live.md L46). Así que en Linux con GStreamer del
 * sistema los vídeos van por aquí y JavaFX Media no se carga. En Windows y
 * macOS, y en un Linux sin GStreamer (el snap), JavaFX como siempre.
 *
 * El vídeo descifrado va a un fichero anónimo en memoria: no toca el disco.
 */
object ReproductorNativo {

    /** Si en este equipo los vídeos van por el GStreamer del sistema (se mira una vez). */
    val disponible: Boolean by lazy {
        System.getProperty("os.name").orEmpty().lowercase().contains("linux") &&
            CamaraNativa.cargar() &&
            // Throwable: una nativa anterior (sin estas funciones) da UnsatisfiedLinkError.
            runCatching { disponibleNativo() }.getOrDefault(false)
    }

    private external fun disponibleNativo(): Boolean

    /** Un reproductor en pausa con el vídeo [datos]. 0 si no se puede. */
    external fun abrir(datos: ByteArray): Long

    /** Sonar o pausa; si había acabado, vuelve a empezar. */
    external fun sonar(handle: Long, si: Boolean)

    /** `[posición ms, duración ms, acabado 0/1, fallo 0/1]`, o null. */
    external fun estado(handle: Long): LongArray?

    /** `ancho(4) | alto(4) | RGBA` del fotograma más reciente, o null si no ha salido otro. */
    external fun fotograma(handle: Long): ByteArray?

    external fun cerrar(handle: Long)
}
