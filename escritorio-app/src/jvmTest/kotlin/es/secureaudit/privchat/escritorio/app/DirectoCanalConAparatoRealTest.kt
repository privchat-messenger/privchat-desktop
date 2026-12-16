package es.secureaudit.privchat.escritorio.app

import androidx.compose.ui.graphics.toAwtImage
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.DirectosCanal
import es.secureaudit.privchat.chat.EstadoDirectoCanal
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * **El otro lado de un teléfono (o un emulador) en un directo de canal, por
 * Tor de verdad**: un escritorio entero, Ana, que tiene un canal y emite en él
 * un directo de voz (un tono, con el Opus de la aplicación), para probar a
 * mano en la pantalla de un aparato la fase 5 de
 * docs/diseno-llamadas-grupo-y-directos.md (§9): quien mira, el aviso de la
 * primera vez y lo guardado. Y al revés: Ana sigue el canal del aparato y
 * entra en el directo que emita él.
 *
 * Como `SalaConAparatoRealTest`: no afirma casi nada, **acompaña**. Quien
 * conduce el aparato hace lo que haría una persona y esta prueba deja escrito
 * lo que ve el escritorio.
 *
 * ```
 * PRIVCHAT_DIRECTO_APARATO=<carpeta> gradlew :escritorio-app:jvmTest --tests "*DirectoCanalConAparatoRealTest*"
 * ```
 *
 * En la carpeta:
 * - `invitacion-canal-ana.txt`: la invitación del canal de Ana, en texto
 *   pegable (la que se teclea en el aparato con `adb`).
 * - `eventos.txt`: lo que pasa, línea a línea.
 * - Órdenes (las crea quien conduce; cada una se borra al obedecerla):
 *   `orden-emitir` (Ana emite un directo que se guarda 24 h),
 *   `orden-terminar` (lo termina), `orden-publicar` (Ana publica un texto),
 *   `orden-seguir` (Ana se suscribe al canal cuya invitación esté en
 *   `invitacion-canal-aparato.txt`), `orden-entrar` (Ana entra en el directo
 *   en vivo del canal del aparato), `orden-oir-guardado` (Ana oye el último
 *   directo guardado del canal del aparato) y `orden-salir` (deja de oír).
 *   Fase 6: `orden-reaccionar-1` … `orden-reaccionar-4` (Ana, mirando el
 *   directo del aparato, manda esa reacción). Lo que Ana ve de las cuatro
 *   cuentas —emitiendo o mirando— va en su línea de estado.
 *   Fase 7, el vídeo: `orden-emitir-video` (Ana emite con vídeo; su cámara
 *   es [VideoPcDePrueba], un dibujo que se mueve codificado con el H.264 de
 *   la app), `orden-camara` (la apaga o la enciende sin terminar) y
 *   `orden-foto` (guarda en `ana-ve-<n>.png` la imagen que Ana tiene ahora
 *   en pantalla del directo que mira: lo que manda la cámara del aparato,
 *   ya descodificado aquí). Si lleva vídeo, la línea de estado lo dice.
 * - `fin`: se acaba.
 */
class DirectoCanalConAparatoRealTest {

    @Test
    fun unEscritorioAcompanaAUnAparatoEnUnDirectoDeCanal() {
        val carpeta = System.getenv("PRIVCHAT_DIRECTO_APARATO")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_DIRECTO_APARATO=<carpeta>", carpeta != null)
        carpeta!!.mkdirs()
        val minutos = System.getenv("PRIVCHAT_DIRECTO_MINUTOS")?.toLongOrNull() ?: 60L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val t0 = System.currentTimeMillis()
        val eventos = File(carpeta, "eventos.txt")
        fun apuntar(linea: String) {
            val l = "[t=${(System.currentTimeMillis() - t0) / 1000} s] $linea"
            println(">>> $l")
            eventos.appendText(l + "\n")
        }
        fun fin() = File(carpeta, "fin").exists() || System.currentTimeMillis() - t0 > minutos * 60_000
        fun orden(nombre: String): Boolean = File(carpeta, nombre).let { it.exists() && it.delete() }

        val sumideroAntes = es.secureaudit.p2pmsg.Registro.sumidero
        val registro = File(carpeta, "registro.txt")
        es.secureaudit.p2pmsg.Registro.sumidero = object : es.secureaudit.p2pmsg.Registro.Sumidero {
            override fun escribir(nivel: es.secureaudit.p2pmsg.Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
                if (nivel.ordinal < es.secureaudit.p2pmsg.Registro.Nivel.INFO.ordinal) return
                val cola = error?.let { " (${it::class.simpleName}: ${it.message})" }.orEmpty()
                runCatching { synchronized(registro) { registro.appendText("[t=${(System.currentTimeMillis() - t0) / 1000} s] ${nivel.name.first()} $tag: $mensaje$cola\n") } }
            }
        }

        val raiz = Files.createTempDirectory("privchat-directo-aparato").toFile()
        val almacen = AlmacenEscritorio.estrenar(File(raiz, "ana").apply { mkdirs() }, "una frase larga de prueba para el directo con aparato".toCharArray())
        val ana = ServiciosEscritorio(almacen, displayName = "Ana")
        ana.preferencias.condicionesAceptadas = true
        // Con PRIVCHAT_DIRECTO_WAV=<voz.wav> (PCM de 16 bits, mono, 16 kHz, cabecera de 44 bytes) Ana habla con ese audio en vez del tono: para los subtítulos.
        val wav = System.getenv("PRIVCHAT_DIRECTO_WAV")?.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.isFile }
        val medios: es.secureaudit.privchat.llamada.MediosLlamada = if (wav == null) MediosTono(TONOS_SALA[0]) else {
            val b = wav.readBytes()
            SubtitulosDirectoTorRealTest.MediosWav(ShortArray((b.size - 44) / 2) { ((b[44 + it * 2].toInt() and 0xFF) or (b[45 + it * 2].toInt() shl 8)).toShort() })
        }
        ana.mediosLlamada = { medios }
        // El vídeo del directo (fase 7): sin webcam, con el H.264 de la app en los dos sentidos.
        ana.mediosVideoSala = { MediosVideoSalaPc({ VideoPcDePrueba("Ana") }) }
        var fotos = 0
        var imagenesVistas = 0
        var ultimaImagen: androidx.compose.ui.graphics.ImageBitmap? = null
        try {
            ana.arrancar()
            while (!fin() && ana.tor.status.value !is TorStatus.Online) Thread.sleep(500)
            if (fin()) return
            apuntar("Tor en línea")
            val mio = ana.canales.crearCanal("Radio de Ana", "Un canal para probar el directo")
            ana.canales.publicar(mio, "Buenos días. Hoy emito en directo a las doce.")
            ana.canales.publicar(mio, "Traed preguntas.")
            var inv = ana.canales.invitacionDe(mio)
            while (!fin() && inv == null) {
                Thread.sleep(2_000)
                ana.canales.arrancarServicios()
                inv = ana.canales.invitacionDe(mio)
            }
            if (inv == null) return
            val texto = Canal.encodeInvitacion(inv)
            File(carpeta, "invitacion-canal-ana.txt").writeText(texto)
            apuntar("invitación del canal de Ana escrita (${texto.length} caracteres)")

            var suyo: String? = null
            var ultimo = ""
            var vuelta = 0
            while (!fin()) {
                Thread.sleep(1_000)
                vuelta++
                runCatching {
                    if (orden("orden-emitir")) apuntar("Ana emite: " + ana.directosCanal.empezar(mio, true, "🔴 Directo. Hace falta una versión más nueva de PrivChat para verlo."))
                    if (orden("orden-emitir-video")) {
                        apuntar("Ana emite con vídeo: " + ana.directosCanal.empezar(mio, true, "🔴 Directo. Hace falta una versión más nueva de PrivChat para verlo.", conVideo = true))
                    }
                    if (orden("orden-camara")) {
                        val encendida = (ana.directosCanal.estado.value as? EstadoDirectoCanal.Emitiendo)?.camara == true
                        apuntar("Ana ${if (encendida) "apaga" else "enciende"} la cámara: " + ana.directosCanal.camara(!encendida))
                    }
                    // Lo que Ana ve del directo que mira: cuántas imágenes distintas le han llegado, y una foto si se pide.
                    val imagen = (ana.directosCanal.mediosVideoActivos() as? MediosVideoSalaPc)?.de(DirectosCanal.ID_PANTALLA)?.value
                    if (imagen != null && imagen !== ultimaImagen) {
                        ultimaImagen = imagen
                        imagenesVistas++
                    }
                    if (orden("orden-foto")) {
                        if (imagen == null) apuntar("Ana no tiene ninguna imagen que guardar") else {
                            val f = File(carpeta, "ana-ve-${++fotos}.png")
                            javax.imageio.ImageIO.write(imagen.toAwtImage(), "png", f)
                            apuntar("Ana guarda lo que ve: ${f.name} (${imagen.width}×${imagen.height})")
                        }
                    }
                    if (orden("orden-terminar")) { ana.directosCanal.terminar(); apuntar("Ana termina") }
                    if (orden("orden-publicar")) { ana.canales.publicar(mio, "Publicado durante la prueba."); apuntar("Ana publica") }
                    if (orden("orden-seguir")) {
                        suyo = ana.canales.suscribirse(File(carpeta, "invitacion-canal-aparato.txt").readText().trim())
                        apuntar("Ana sigue el canal del aparato: sondeo=" + ana.canales.sondear(suyo!!))
                    }
                    fun registros() = suyo?.let { id -> ana.canales.state.value.suscrito(id)?.posts.orEmpty().mapNotNull { DirectosCanal.registroDe(it) } }.orEmpty()
                    if (orden("orden-entrar")) {
                        suyo?.let { ana.canales.sondear(it) }
                        val r = registros().lastOrNull { DirectosCanal.enVivo(it, System.currentTimeMillis()) }
                        apuntar("Ana entra en el directo del aparato: " + (r?.let { ana.directosCanal.entrar(suyo!!, it) } ?: "no hay ninguno en vivo"))
                    }
                    if (orden("orden-oir-guardado")) {
                        suyo?.let { ana.canales.sondear(it) }
                        val r = registros().lastOrNull { it.terminado && it.nSegmentos > 0 }
                        apuntar("Ana oye el guardado del aparato: " + (r?.let { ana.directosCanal.verGuardado(suyo!!, it) } ?: "no hay ninguno guardado"))
                    }
                    if (orden("orden-salir")) { ana.directosCanal.salir(); apuntar("Ana sale") }
                    for (cual in 1..4) if (orden("orden-reaccionar-$cual")) apuntar("Ana reacciona con la $cual: " + ana.directosCanal.reaccionar(cual))
                    if (vuelta % 15 == 0) suyo?.let { ana.canales.sondear(it) }
                    val ahora = when (val e = ana.directosCanal.estado.value) {
                        is EstadoDirectoCanal.Libre -> "libre" + (e.fin?.let { " (fin: $it)" } ?: "")
                        is EstadoDirectoCanal.Emitiendo -> "EMITE preparando=${e.preparando} mirando=${e.mirando} máx=${e.maxMirando} segmentos=${e.segmentos} reacciones=${e.reacciones}" +
                            (if (e.conVideo) " · vídeo, cámara=${e.camara}" else "")
                        is EstadoDirectoCanal.Viendo -> "VE ${e.fase} guardado=${e.guardado} segmento=${e.segmento}/${e.total} rechazados=${e.rechazados} reacciones=${e.reacciones} pendiente=${e.pendiente}" +
                            (if (e.conVideo) " · vídeo, noDisponible=${e.videoNoDisponible} cámaraApagada=${e.camaraApagada} imagen=${if (imagen != null) "sí" else "no"}" else "")
                    }
                    if (ahora != ultimo) { ultimo = ahora; apuntar("Ana: $ahora") }
                    if (vuelta % 20 == 0) {
                        val p = ana.canales.state.value.propio(mio)
                        apuntar("Ana: canal con ${p?.publicaciones?.size} publicaciones, sondeos servidos=${p?.sondeos}" +
                            (if (ana.directosCanal.estado.value is EstadoDirectoCanal.Viendo) " · segundos oídos=${(medios as? MediosTono)?.segundos?.get()} · imágenes distintas vistas (una mirada por segundo)=$imagenesVistas" else ""))
                    }
                }.onFailure { apuntar("ERROR ${it::class.simpleName}: ${it.message}") }
            }
            apuntar("fin")
        } finally {
            runCatching { ana.directosCanal.cerrar() }
            runCatching { ana.close() }
            es.secureaudit.p2pmsg.Registro.sumidero = sumideroAntes
            raiz.deleteRecursively()
        }
    }
}
