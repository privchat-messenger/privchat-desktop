package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.protocol.Invitation
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.llamada.EstadoSala
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.unit.dp
import java.nio.file.Files

/**
 * **El otro lado de un teléfono (o un emulador, o un simulador de iPhone) en
 * una llamada de grupo, por Tor de verdad**: dos escritorios enteros que hacen
 * de Ana (la que crea el grupo, y por tanto su admin) y de Bruno, para probar
 * a mano la sala de la fase 2 en la pantalla de un aparato
 * (docs/diseno-llamadas-grupo-y-directos.md §17, «sala mixta»).
 *
 * No afirma casi nada: **acompaña**. Quien conduce el aparato hace lo que
 * haría una persona (añadir a Ana con su invitación, aceptar el grupo,
 * activar las llamadas, pulsar «Unirse») y esta prueba deja escrito lo que
 * ven los escritorios. Ana y Bruno «hablan» cada uno un tono, con el Opus de
 * la aplicación: en el aparato tienen que verse hablando.
 *
 * ```
 * PRIVCHAT_SALA_APARATO=<carpeta> gradlew :escritorio-app:jvmTest --tests "*SalaConAparatoRealTest*"
 * ```
 *
 * En la carpeta:
 * - `invitacion-ana.txt`: la invitación **compacta** de Ana, la que se puede
 *   teclear en un aparato con `adb`.
 * - `eventos.txt`: lo que pasa, línea a línea: las tarjetas de llamada que
 *   aparecen y se cierran, quién está en la sala de cada escritorio y cómo, si
 *   suena el timbre, y a quién se oye.
 * - Órdenes (las crea quien conduce; cada una se borra al obedecerla):
 *   `orden-empezar` (Ana empieza y timbra al aparato), `orden-unirse-ana` y
 *   `orden-unirse-bruno` (se unen por la última tarjeta viva),
 *   `orden-salir-ana`, `orden-salir-bruno`, `orden-quitar` (Ana quita al
 *   aparato de la llamada) y `orden-texto` (Ana escribe en el grupo).
 * - Fase 3 (oyentes y directo): `orden-directo` (Ana emite un directo para el
 *   grupo y timbra al aparato), `orden-dar-palabra`, `orden-quitar-palabra` y
 *   `orden-ahora-no` (Ana, al aparato), `orden-escuchar-bruno` (Bruno pasa a
 *   escuchar), `orden-palabra-bruno` (Bruno pide la palabra o la toma),
 *   `orden-solo-lectura` y `orden-lectura-no` (Ana pone y quita al aparato en
 *   solo lectura), `orden-llamadas` (Ana activa las llamadas 1:1 con el
 *   aparato), `orden-directo-contactos` (Ana emite un directo para contactos:
 *   Bruno y el aparato), `orden-entrar-bruno` (Bruno entra en el directo para
 *   contactos de Ana) y `orden-entrar-ana` (Ana entra en el directo para
 *   contactos del aparato).
 * - `fin`: se acaba.
 */
class SalaConAparatoRealTest {

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio, val medios: MediosTono, val video: VideoSintetico?) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
    }

    private fun escritorio(raiz: File, nombre: String, hz: Double): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la sala con aparato".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        val medios = MediosTono(hz)
        // La 1:1 usa empezar(): el mismo tono por la mezcla, y lo que llega se vacía (aquí no se analiza).
        servicios.mediosLlamada = {
            object : es.secureaudit.privchat.llamada.MediosLlamada by medios {
                override fun empezar(distorsion: Boolean, alTrama: (ByteArray) -> Unit, sacarTrama: () -> ByteArray?) {
                    medios.empezarMezcla(distorsion, alTrama) { sacarTrama(); ShortArray(320) }
                }
            }
        }
        // Fase 4: vídeo con el H.264 del sistema y una «cámara» dibujada (sin webcam). Si este PC no lo tiene, sin vídeo.
        val video = if (VideoSintetico.disponible) VideoSintetico(hz.toInt() / 100) else null
        servicios.mediosVideoSala = video?.let { v -> { v } }
        // O333 (04-12): con PRIVCHAT_SALA_VENTANA=<nombre>, ese escritorio pinta su sala en una VENTANA de verdad con los
        // medios de vídeo de la app (H.264 del sistema). Solo mira: se une con la cámara apagada y nunca la enciende.
        if (nombre == System.getenv("PRIVCHAT_SALA_VENTANA")) {
            servicios.mediosVideoSala = mediosDeVideo()?.let { fabrica -> { MediosVideoSalaPc(fabrica) } }
        }
        // La videollamada 1:1 (carrera de Android del 30-11): la misma cámara dibujada, como medios de la 1:1.
        servicios.mediosVideo = video?.let { v ->
            {
                object : es.secureaudit.privchat.llamada.MediosVideo {
                    override fun empezarCamara(alFotograma: (datos: ByteArray, clave: Boolean, giro: Int) -> Unit) = v.empezarCamara(alFotograma)
                    // Cada «pide clave» que llega del otro, con la hora, para la medida del 30-11 (girar Android).
                    override fun pedirClave() {
                        System.getenv("PRIVCHAT_SALA_APARATO")?.takeIf { it.isNotBlank() }?.let {
                            File(it, "claves-pedidas-$nombre.txt").appendText(System.currentTimeMillis().toString() + "\n")
                        }
                        v.pedirClave()
                    }
                    override fun pararCamara() = v.pararCamara()
                    override fun pintar(f: es.secureaudit.privchat.llamada.EncuadreVideo.Fotograma) { v.pintar("1a1", f) }
                    override fun parar() = v.pararCamara()
                }
            }
        }
        servicios.recibirLlamadas(true)
        return Escritorio(nombre, servicios, medios, video)
    }

    @Test
    fun dosEscritoriosAcompananAUnAparatoEnUnaLlamadaDeGrupo() {
        val carpeta = System.getenv("PRIVCHAT_SALA_APARATO")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_SALA_APARATO=<carpeta>", carpeta != null)
        carpeta!!.mkdirs()
        val minutos = System.getenv("PRIVCHAT_SALA_MINUTOS")?.toLongOrNull() ?: 90L
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val t0 = System.currentTimeMillis()
        val eventos = File(carpeta, "eventos.txt")
        fun apuntar(linea: String) {
            val l = "[t=${(System.currentTimeMillis() - t0) / 1000} s] $linea"
            println(">>> $l")
            eventos.appendText(l + "\n")
        }
        fun fin() = File(carpeta, "fin").exists() || System.currentTimeMillis() - t0 > minutos * 60_000
        fun espera(que: String, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
            var ultimo = 0L
            while (!fin()) {
                if (runCatching(condicion).getOrDefault(false)) {
                    apuntar("OK: $que")
                    return true
                }
                if (System.currentTimeMillis() - ultimo > 10_000) {
                    runCatching(paso)
                    ultimo = System.currentTimeMillis()
                }
                Thread.sleep(500)
            }
            apuntar("SIN LLEGAR: $que")
            return false
        }
        /** Si existe la orden, la borra y devuelve true. */
        fun orden(nombre: String): Boolean = File(carpeta, nombre).let { it.exists() && it.delete() }

        // Lo que apuntan los motores de los dos escritorios (nivel INFO), a un fichero que se puede leer
        // mientras corre: el stderr de la prueba no sale hasta que acaba, y lo que se descarta en silencio
        // (un sobre que no abre, un anuncio sin permiso) solo se ve aquí.
        val sumideroAntes = es.secureaudit.p2pmsg.Registro.sumidero
        val registro = File(carpeta, "registro.txt")
        es.secureaudit.p2pmsg.Registro.sumidero = object : es.secureaudit.p2pmsg.Registro.Sumidero {
            override fun escribir(nivel: es.secureaudit.p2pmsg.Registro.Nivel, tag: String, mensaje: String, error: Throwable?) {
                if (nivel.ordinal < es.secureaudit.p2pmsg.Registro.Nivel.INFO.ordinal) return
                val cola = error?.let { " (${it::class.simpleName}: ${it.message})" }.orEmpty()
                val linea = "[t=${(System.currentTimeMillis() - t0) / 1000} s] ${nivel.name.first()} $tag [${Thread.currentThread().name}]: $mensaje$cola\n"
                runCatching { synchronized(registro) { registro.appendText(linea) } }
            }
        }

        val raiz = Files.createTempDirectory("privchat-sala-aparato").toFile()
        val ana = escritorio(raiz, "ana", TONOS_SALA[0])
        val bruno = escritorio(raiz, "bruno", TONOS_SALA[1])
        // Fase 4: con PRIVCHAT_SALA_EXTRAS=2 entran además Carla y Dani (para llegar a cuatro cámaras sin la del aparato).
        val extras = (System.getenv("PRIVCHAT_SALA_EXTRAS")?.toIntOrNull() ?: 0).coerceIn(0, 6)
        // 01-12: hasta seis más (nueve con Ana, Bruno y el aparato), para tener más cámaras que el tope de cuatro y
        // páginas en el teléfono. Los que no son de la medida de voz, con tonos que nadie busca.
        val masGente = listOf(
            "carla" to TONOS_SALA[2], "dani" to TONOS_SALA[3], "eva" to 1490.0, "fran" to 1930.0, "gema" to 2210.0, "hugo" to 2470.0,
        ).take(extras).map { (n, hz) -> escritorio(raiz, n, hz) }
        val todos = listOf(ana, bruno) + masGente
        try {
            for (e in todos) e.servicios.arrancar()
            if (!espera("Tor en los escritorios (${todos.size})") { todos.all { it.servicios.tor.status.value is TorStatus.Online } }) return
            bruno.engine.addContactFromInvitation(ana.engine.createInvitation("bruno"), "Ana")
            bruno.engine.sendText(ana.peerId, "hola ana, soy bruno")
            if (!espera("Ana recibe a Bruno", { bruno.engine.retryNow(ana.peerId) }) {
                    ana.engine.state.value.messages(bruno.peerId).any { it.body.startsWith("hola ana") }
                }
            ) return
            ana.engine.sendText(bruno.peerId, "hola bruno")
            for (m in masGente) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            if (masGente.isNotEmpty()) {
                if (!espera("Ana recibe a ${masGente.map { it.nombre }}", { for (m in masGente) m.engine.retryNow(ana.peerId) }) {
                        masGente.all { m -> ana.engine.state.value.messages(m.peerId).any { it.body.startsWith("hola ana") } }
                    }
                ) return
                for (m in masGente) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            }

            // La invitación para el aparato: la compacta, que se puede teclear.
            val antes = ana.engine.state.value.invitations.map { it.inviteId }.toSet()
            ana.engine.createInvitation("aparato")
            val inviteId = ana.engine.state.value.invitations.first { it.inviteId !in antes }.inviteId
            val compacta = Invitation.asPastableText(ana.engine.invitationQrPayload(inviteId))
            File(carpeta, "invitacion-ana.txt").writeText(compacta)
            apuntar("invitacion compacta escrita (${compacta.length} caracteres)")
            // O333 (04-12): con PRIVCHAT_SALA_APARATOS=2, un segundo aparato (otro emulador) que mira lo que comparte el primero.
            val aparatos = (System.getenv("PRIVCHAT_SALA_APARATOS")?.toIntOrNull() ?: 1).coerceIn(1, 2)
            if (aparatos == 2) {
                val antes2 = ana.engine.state.value.invitations.map { it.inviteId }.toSet()
                ana.engine.createInvitation("aparato2")
                val id2 = ana.engine.state.value.invitations.first { it.inviteId !in antes2 }.inviteId
                File(carpeta, "invitacion-ana-2.txt").writeText(Invitation.asPastableText(ana.engine.invitationQrPayload(id2)))
                apuntar("segunda invitacion compacta escrita")
            }

            // El aparato añade a Ana y le escribe: su contacto aparece aquí.
            var aparato: String? = null
            if (!espera("el aparato escribe a Ana") {
                    aparato = ana.engine.state.value.contacts.firstOrNull { c ->
                        c.peerId != bruno.peerId && masGente.none { it.peerId == c.peerId } && ana.engine.state.value.messages(c.peerId).any { !it.outgoing }
                    }?.peerId
                    aparato != null
                }
            ) return
            val elAparato = aparato!!
            apuntar("aparato=$elAparato")
            var segundo: String? = null
            if (aparatos == 2 && !espera("el segundo aparato escribe a Ana") {
                    segundo = ana.engine.state.value.contacts.firstOrNull { c ->
                        c.peerId != elAparato && c.peerId != bruno.peerId && masGente.none { it.peerId == c.peerId } &&
                            ana.engine.state.value.messages(c.peerId).any { !it.outgoing }
                    }?.peerId
                    segundo != null
                }
            ) return
            val aparato2 = segundo
            if (aparato2 != null) {
                apuntar("aparato2=$aparato2")
                ana.engine.sendText(aparato2, "hola desde el escritorio")
            }
            val aparatosDelGrupo = listOfNotNull(elAparato, aparato2)
            ana.engine.sendText(elAparato, "hola desde el escritorio")

            val gid = ana.engine.createGroup("Fase 2", listOf(bruno.peerId) + aparatosDelGrupo + masGente.map { it.peerId })
            if (!espera("Bruno ve la invitacion del grupo", { ana.engine.processRetryTick() }) {
                    (listOf(bruno) + masGente).all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true }
                }
            ) return
            for (m in listOf(bruno) + masGente) m.engine.acceptGroupInvitation(gid)
            for (e in todos) e.engine.activarLlamadasGrupo(gid, true)
            apuntar("grupo=$gid creado; falta que el aparato acepte")
            if (!espera("los tres activos en el grupo", {
                    for (m in listOf(bruno) + masGente) m.engine.retryNow(ana.peerId)
                    ana.engine.processRetryTick()
                }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == todos.size + aparatosDelGrupo.size }
            ) return
            for (e in todos) e.engine.sendGroupText(gid, "hola, soy ${e.nombre}")

            fun quien(p: String?) = when (p) {
                null -> "yo"
                elAparato -> "APARATO"
                aparato2 -> "APARATO2"
                ana.peerId -> "ana"
                bruno.peerId -> "bruno"
                else -> masGente.firstOrNull { it.peerId == p }?.nombre ?: p.take(8)
            }
            for (e in todos) {
                e.servicios.salas.alTimbre = { _, id, de, _ -> apuntar("${e.nombre}: SUENA EL TIMBRE de ${quien(de)} (sala ${id.take(8)})") }
                e.servicios.salas.alEvento = { ev -> apuntar("${e.nombre}: evento ${ev.toString().replace(elAparato, "APARATO").replace(ana.peerId, "ana").replace(bruno.peerId, "bruno")}") }
            }
            fun ultimaViva(e: Escritorio, chat: String = gid) = e.engine.state.value.messages(chat).mapNotNull { it.sala }.lastOrNull { it.activa(System.currentTimeMillis()) }
            fun unirse(e: Escritorio) {
                val t = ultimaViva(e)
                // A un directo se entra a escuchar a quien lo emite.
                if (t == null) apuntar("${e.nombre}: no hay tarjeta viva a la que unirse")
                else apuntar("${e.nombre}: unirse a ${t.idSala.take(8)} de ${quien(t.autor)}${if (t.directo) " (directo)" else ""} -> ${e.servicios.salas.unirse(gid, t.idSala, listOfNotNull(t.autor), if (t.directo) t.autor else null)}")
            }
            /** Entra en el directo para contactos de [de], por la tarjeta de su chat. */
            fun entrar(e: Escritorio, de: String) {
                val t = ultimaViva(e, de)
                if (t == null) apuntar("${e.nombre}: no hay directo vivo de ${quien(de)}")
                else apuntar("${e.nombre}: entrar en el directo ${t.idSala.take(8)} de ${quien(de)} -> ${e.servicios.salas.unirseADirecto(de, t.idSala)}")
            }
            // Para el directo para contactos: Ana y Bruno con las llamadas activadas entre sí.
            ana.engine.activarLlamadas(bruno.peerId, true)
            bruno.engine.activarLlamadas(ana.peerId, true)

            // O333 (04-12): la ventana de verdad del escritorio elegido, con la pantalla principal y la sala de la app.
            val deVentana = todos.firstOrNull { it.nombre == System.getenv("PRIVCHAT_SALA_VENTANA") }
            val ventana = deVentana?.let { abrirVentana(it, carpeta, ::apuntar) }

            // A partir de aquí: obedecer órdenes y apuntar lo que cambia.
            val ultimo = HashMap<String, String>()
            fun siCambia(clave: String, valor: String) {
                if (ultimo.put(clave, valor) != valor) apuntar("$clave: $valor")
            }
            var vuelta = 0
            while (!fin()) {
                Thread.sleep(1_000)
                vuelta++
                runCatching {
                    if (vuelta % 15 == 0) for (e in todos) e.engine.processRetryTick()
                    if (orden("orden-empezar")) apuntar("ana: empezar (timbre al aparato) -> ${ana.servicios.salas.empezar(gid, timbrar = listOf(elAparato))}")
                    if (orden("orden-unirse-ana")) unirse(ana)
                    if (orden("orden-unirse-bruno")) unirse(bruno)
                    if (orden("orden-salir-ana")) { ana.servicios.salas.salir(); apuntar("ana: salir") }
                    if (orden("orden-salir-bruno")) { bruno.servicios.salas.salir(); apuntar("bruno: salir") }
                    if (orden("orden-quitar")) apuntar("ana: quitar al aparato de la llamada -> ${ana.servicios.salas.quitar(elAparato)}")
                    if (orden("orden-texto")) { ana.engine.sendGroupText(gid, "texto de Ana ${vuelta}"); apuntar("ana: texto al grupo") }
                    if (orden("orden-texto-bruno")) { bruno.engine.sendGroupText(gid, "texto de Bruno ${vuelta}"); apuntar("bruno: texto al grupo") }
                    if (orden("orden-directo")) apuntar("ana: directo para el grupo (timbre al aparato) -> ${ana.servicios.salas.empezar(gid, timbrar = listOf(elAparato), directo = true)}")
                    if (orden("orden-dar-palabra")) apuntar("ana: dar la palabra al aparato -> ${ana.servicios.salas.darPalabra(elAparato)}")
                    if (orden("orden-quitar-palabra")) { ana.servicios.salas.quitarPalabra(elAparato); apuntar("ana: retirar la palabra al aparato") }
                    if (orden("orden-ahora-no")) { ana.servicios.salas.ahoraNo(elAparato); apuntar("ana: «ahora no» al aparato") }
                    if (orden("orden-escuchar-bruno")) apuntar("bruno: pasar a escuchar -> ${bruno.servicios.salas.pasarAEscuchar()}")
                    if (orden("orden-palabra-bruno")) apuntar("bruno: pedir la palabra -> ${bruno.servicios.salas.pedirPalabra()}")
                    if (orden("orden-solo-lectura")) { ana.engine.setSoloLectura(gid, elAparato, true); apuntar("ana: el aparato, en solo lectura") }
                    if (orden("orden-lectura-no")) { ana.engine.setSoloLectura(gid, elAparato, false); apuntar("ana: el aparato deja de estar en solo lectura") }
                    if (orden("orden-llamadas")) { ana.engine.activarLlamadas(elAparato, true); apuntar("ana: llamadas 1:1 activadas con el aparato") }
                    if (orden("orden-videollamada-1a1")) apuntar("ana: VIDEOLLAMADA 1:1 al aparato -> ${ana.servicios.llamadas.llamar(elAparato, conVideo = true)}")
                    if (orden("orden-colgar-1a1")) { ana.servicios.llamadas.colgar(); apuntar("ana: colgar la 1:1") }
                    if (orden("orden-directo-contactos")) {
                        ana.engine.prepararDirectos()
                        apuntar("ana: puede avisar de un directo a ${ana.engine.contactosParaDirecto().map { quien(it) }}")
                        apuntar("ana: directo para contactos (bruno y el aparato) -> ${ana.servicios.salas.empezarDirecto(listOf(bruno.peerId, elAparato))}")
                    }
                    if (orden("orden-entrar-bruno")) entrar(bruno, ana.peerId)
                    if (orden("orden-entrar-ana")) entrar(ana, elAparato)
                    // Fase 4: videollamada, cámaras, y las órdenes de unirse y salir para cualquiera (también Carla y Dani).
                    if (orden("orden-video")) apuntar("ana: VIDEOLLAMADA (timbre al aparato) -> ${ana.servicios.salas.empezar(gid, timbrar = aparatosDelGrupo, conVideo = true)}")
                    for (e in todos) {
                        if (orden("orden-camara-si-${e.nombre}")) apuntar("${e.nombre}: encender la cámara -> ${e.servicios.salas.camara(true)}")
                        // 01-12: lo que ha bajado y subido de vídeo de cámara cada escritorio (mensajes, por persona).
                        if (orden("orden-diag-${e.nombre}")) {
                            val (rec, env) = e.servicios.salas.diagnosticoVideo()
                            fun quien2(p: String) = if (p == elAparato) "APARATO" else todos.firstOrNull { it.peerId == p }?.nombre ?: p.take(8)
                            apuntar("${e.nombre}: DIAG baja ${rec.mapKeys { quien2(it.key) }} · sube ${env.mapKeys { quien2(it.key) }} · pinta ${e.video?.let { v -> todos.filter { it !== e }.map { o -> quien2(o.peerId) } } ?: "-"} · sin recibir ${e.servicios.salas.let { (it.estado as? es.secureaudit.privchat.llamada.EstadoSala.Activa)?.participantes?.filter { p -> p.camaraSinRecibir }?.map { p -> quien2(p.peerId) } }} · claves emitidas ${e.video?.clavesEmitidas?.get()} de ${e.video?.emitidos?.get()} fotogramas, pedidas ${e.video?.clavesPedidasCamara?.get()}")
                        }
                        if (orden("orden-camara-no-${e.nombre}")) apuntar("${e.nombre}: apagar la cámara -> ${e.servicios.salas.camara(false)}")
                        // Bloque 6: compartir una pantalla DIBUJADA de 1280×720 (la del PC no se captura nunca) y cambiarla.
                        if (orden("orden-pantalla-si-${e.nombre}")) apuntar("${e.nombre}: compartir pantalla -> ${e.servicios.salas.pantalla(ZonaPantallaJvm(java.awt.Rectangle(0, 0, 1280, 720), false))}")
                        if (orden("orden-pantalla-no-${e.nombre}")) apuntar("${e.nombre}: dejar de compartir -> ${e.servicios.salas.pantalla(null)}")
                        if (orden("orden-pantalla-hoja-${e.nombre}")) { e.video?.hojaEnPantalla = true; apuntar("${e.nombre}: la pantalla pasa a la hoja de cálculo") }
                        if (orden("orden-pantalla-doc-${e.nombre}")) { e.video?.hojaEnPantalla = false; apuntar("${e.nombre}: la pantalla pasa al documento") }
                        if (e !== ana && e !== bruno) {
                            if (orden("orden-unirse-${e.nombre}")) unirse(e)
                            if (orden("orden-salir-${e.nombre}")) { e.servicios.salas.salir(); apuntar("${e.nombre}: salir") }
                        }
                    }
                    // O333 (04-12): un clic en la ventana, en píxeles de su captura (PrintWindow, marco incluido): sin ratón.
                    carpeta.listFiles { f -> f.name.startsWith("orden-clic-") }?.forEach { f ->
                        f.delete()
                        val (x, y) = f.name.removePrefix("orden-clic-").split('-').map { it.toInt() }
                        apuntar("ventana: clic en $x,$y -> ${ventana?.let { clicEn(it.ventana, x, y) } ?: "sin ventana"}")
                    }
                    if (orden("orden-fotos")) {
                        // La última imagen descodificada de cada cámara en cada escritorio, a un PNG: lo que de verdad llegó.
                        for (e in todos) for (peer in e.video?.pantallas?.keys?.toList() ?: emptyList()) {
                            val f = File(carpeta, "imagen-de-${quien(peer).lowercase()}-en-${e.nombre}.png")
                            apuntar("${e.nombre}: imagen de ${quien(peer)} guardada -> ${e.video!!.guardar(peer, f)} (${e.video.pantallas[peer]?.let { "${it.ancho}x${it.alto}, giro ${it.giro}" }})")
                        }
                        // O333: también lo que llega de las pantallas compartidas (la del teléfono).
                        for (e in todos) for (peer in e.video?.compartidas?.keys?.toList() ?: emptyList()) {
                            val f = File(carpeta, "pantalla-de-${quien(peer).lowercase()}-en-${e.nombre}.png")
                            apuntar("${e.nombre}: pantalla de ${quien(peer)} guardada -> ${e.video!!.guardarPantalla(peer, f)} (${e.video.compartidas[peer]?.let { "${it.ancho}x${it.alto}, ${it.imagenes.get()} imágenes" }})")
                        }
                    }
                    for (e in todos) {
                        siCambia("${e.nombre}: entiende salas el aparato", e.engine.entiendeSalas(elAparato).toString())
                        // Lo que llega del aparato por el chat 1:1: es como se ve desde fuera que sus sobres se abren.
                        siCambia("${e.nombre}: mensajes recibidos del aparato en su chat", e.engine.state.value.messages(elAparato).count { !it.outgoing }.toString())
                        // La presentación por el grupo (O225): Bruno solo conoce al aparato por el grupo.
                        siCambia("${e.nombre}: sesión con el aparato", e.engine.haySesionCon(elAparato).toString())
                        siCambia("${e.nombre}: mensajes del aparato en el grupo", e.engine.state.value.messages(gid).filter { it.remitente == elAparato }.joinToString(" | ") { it.body.take(40) })
                        siCambia(
                            "${e.nombre}: tarjetas del chat con el aparato",
                            e.engine.state.value.messages(elAparato).mapNotNull { it.sala }.joinToString { t ->
                                "${t.idSala.take(8)} de ${quien(t.autor)} " + (if (t.directo) "directo " else "") + when {
                                    t.terminada -> "terminada (${t.segundos} s)"
                                    t.activa(System.currentTimeMillis()) -> "viva"
                                    else -> "caducada"
                                }
                            },
                        )
                        siCambia(
                            "${e.nombre}: tarjetas",
                            e.engine.state.value.messages(gid).mapNotNull { it.sala }.joinToString { t ->
                                "${t.idSala.take(8)} de ${quien(t.autor)} " + (if (t.directo) "directo " else "") + when {
                                    t.terminada -> "terminada (${t.segundos} s)"
                                    t.activa(System.currentTimeMillis()) -> "viva"
                                    else -> "caducada"
                                }
                            },
                        )
                        siCambia(
                            "${e.nombre}: sala",
                            when (val s = e.servicios.salas.estado) {
                                is EstadoSala.Activa -> "ACTIVA ${s.clase} " + (if (s.hablo) "hablo " else "escucho ") +
                                    (if (s.pidoPalabra) "pido-palabra " else "") + (if (s.tengoPalabra) "tengo-palabra " else "") +
                                    (if (s.esperando) "esperando " else "") +
                                    (if (s.conVideo) "videollamada " else "") + "camaras=${s.camaras}" + (if (s.pantalla) "(con MI PANTALLA) " else if (s.camara) "(con la mía) " else " ") +
                                    s.participantes.joinToString { p ->
                                        "${quien(p.peerId)}=${p.estado}/${p.caminos}c/" + (if (p.hablante) "habla" else "escucha") +
                                            (if (p.pidePalabra) "/pide" else "") + (if (p.pantalla) "/PANTALLA" else if (p.camara) "/camara" else "") +
                                            (if (p.videoNoDisponible) "/sin-descodificador" else "")
                                    }
                                is EstadoSala.Terminada -> "TERMINADA ${s.motivo}"
                                EstadoSala.Libre -> "libre"
                            },
                        )
                        // A quién oye (tonos de los escritorios) y la calidad del enlace con el aparato, cada 20 s.
                        if (vuelta % 20 == 0) {
                            val a = e.servicios.salas.estado as? EstadoSala.Activa
                            a?.participantes?.firstOrNull { it.peerId == elAparato }?.let { p ->
                                apuntar("${e.nombre}: enlace con el APARATO ${p.estado} · búfer ${p.bufferMs} ms · voz tardía ${p.ocultadasPorMil / 10.0} % · ${p.caminos} caminos" + if (p.hablando) " · se le oye" else "")
                            }
                            if (a != null) apuntar("${e.nombre}: tonos oídos " + e.medios.oidos.entries.joinToString { "${it.key.toInt()} Hz=${it.value.get()} s" } + " de ${e.medios.segundos.get()} s")
                            // El vídeo: cuántas imágenes ha descodificado de cada cámara (H.264 de verdad), y cuántos fotogramas lleva emitidos.
                            val v = e.video
                            if (a != null && v != null && (a.camaras > 0 || v.pantallas.isNotEmpty() || v.compartidas.isNotEmpty())) {
                                apuntar("${e.nombre}: vídeo emitidos=${v.emitidos.get()} · imágenes descodificadas " +
                                    v.pantallas.entries.joinToString { (p, pan) -> "${quien(p)}=${pan.imagenes.get()} (${pan.ancho}x${pan.alto})" } +
                                    // O333: y de las pantallas compartidas.
                                    v.compartidas.entries.joinToString(prefix = " · pantallas ") { (p, pan) -> "${quien(p)}=${pan.imagenes.get()} (${pan.ancho}x${pan.alto})" })
                            }
                        }
                    }
                }.onFailure { apuntar("ERROR ${it::class.simpleName}: ${it.message}") }
            }
            apuntar("fin")
        } finally {
            runCatching { ventanaAbierta.value = false }
            for (e in todos) runCatching { e.servicios.salas.salir() }
            for (e in todos) runCatching { e.servicios.close() }
            es.secureaudit.p2pmsg.Registro.sumidero = sumideroAntes
            raiz.deleteRecursively()
        }
    }

    /** O333: la ventana sigue abierta mientras esto sea true. */
    private val ventanaAbierta = androidx.compose.runtime.mutableStateOf(true)

    private class Ventana(@Volatile var ventana: androidx.compose.ui.awt.ComposeWindow? = null)

    /**
     * O333 (04-12): la sala de [e] en una ventana de verdad (la pantalla principal y la capa de la sala de la app, sus
     * servicios por Tor real, su perfil en la carpeta del arnés). Sin foco, para no quitárselo a nadie; con el dibujo por
     * software, para que `PrintWindow` la capture entera (memoria «probar en la app real»). Deja el pid en `ventana-pid.txt`.
     */
    private fun abrirVentana(e: Escritorio, carpeta: File, apuntar: (String) -> Unit): Ventana {
        System.setProperty("skiko.renderApi", "SOFTWARE")
        val v = Ventana()
        kotlin.concurrent.thread(isDaemon = true, name = "ventana-${e.nombre}") {
            androidx.compose.ui.window.application(exitProcessOnExit = false) {
                if (ventanaAbierta.value) {
                    androidx.compose.ui.window.Window(
                        onCloseRequest = {},
                        title = "PrivChat — ${e.nombre} (arnés O333)",
                        state = androidx.compose.ui.window.rememberWindowState(
                            width = 1180.dp, height = 800.dp,
                            position = androidx.compose.ui.window.WindowPosition(40.dp, 40.dp),
                        ),
                        focusable = false,
                    ) {
                        androidx.compose.runtime.SideEffect { v.ventana = window }
                        InstalarTextosMotor()
                        TemaPrivChat(oscuro = true) {
                            androidx.compose.material3.Surface(androidx.compose.ui.Modifier.fillMaxSize()) {
                                androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
                                    PantallaPrincipal(
                                        servicios = e.servicios,
                                        hayNativa = true,
                                        tema = es.secureaudit.privchat.escritorio.Preferencias.Tema.OSCURO,
                                        alCambiarTema = {},
                                        alBorrarTodo = {},
                                    )
                                    CapaSala(e.servicios, bloqueada = false)
                                }
                            }
                        }
                    }
                }
            }
        }
        File(carpeta, "ventana-pid.txt").writeText(ProcessHandle.current().pid().toString())
        apuntar("ventana de ${e.nombre} abierta (pid ${ProcessHandle.current().pid()})")
        return v
    }

    /**
     * Un clic de ratón SINTÉTICO en [w] (no se mueve el ratón de nadie ni se coge el foco): [x], [y] en píxeles de la
     * captura de `PrintWindow`, que incluye el marco y va en píxeles físicos.
     */
    private fun clicEn(w: androidx.compose.ui.awt.ComposeWindow?, x: Int, y: Int): String {
        w ?: return "sin ventana todavía"
        var r = ""
        javax.swing.SwingUtilities.invokeAndWait {
            val escala = w.graphicsConfiguration.defaultTransform.scaleX
            val raiz = w.contentPane
            val lx = (x / escala).toInt() - (raiz.locationOnScreen.x - w.locationOnScreen.x)
            val ly = (y / escala).toInt() - (raiz.locationOnScreen.y - w.locationOnScreen.y)
            val c = javax.swing.SwingUtilities.getDeepestComponentAt(raiz, lx, ly) ?: raiz
            val p = javax.swing.SwingUtilities.convertPoint(raiz, lx, ly, c)
            val ahora = System.currentTimeMillis()
            fun ev(id: Int, mods: Int, n: Int) = java.awt.event.MouseEvent(c, id, ahora, mods, p.x, p.y, n, false, java.awt.event.MouseEvent.BUTTON1)
            c.dispatchEvent(ev(java.awt.event.MouseEvent.MOUSE_MOVED, 0, 0))
            c.dispatchEvent(ev(java.awt.event.MouseEvent.MOUSE_PRESSED, java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 1))
            c.dispatchEvent(ev(java.awt.event.MouseEvent.MOUSE_RELEASED, 0, 1))
            c.dispatchEvent(ev(java.awt.event.MouseEvent.MOUSE_CLICKED, 0, 1))
            r = "escala $escala, en la ventana $lx,$ly, a ${c::class.simpleName} en ${p.x},${p.y}"
        }
        return r
    }
}
