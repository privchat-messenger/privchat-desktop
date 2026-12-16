package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.p2pmsg.protocol.Invitation
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusDecoder
import io.github.jaredmdobson.concentus.OpusEncoder
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * **El otro lado de un teléfono (o un emulador, o un simulador de iPhone) en
 * un grupo, por Tor de verdad**: dos escritorios enteros que hacen de Ana (la
 * que crea el grupo) y de Bruno, para probar a mano la nota de voz de grupo de
 * la fase 1 en la pantalla de un aparato.
 *
 * No afirma casi nada: **acompaña**. Quien conduce el aparato hace lo que
 * haría una persona (añadir a Ana con su invitación, aceptar el grupo, grabar
 * con el micrófono) y esta prueba deja escrito lo que ven los escritorios.
 *
 * ```
 * PRIVCHAT_NOTAVOZ_TELEFONO=<carpeta> gradlew :escritorio-app:jvmTest --tests "*NotaVozGrupoConTelefonoRealTest*"
 * ```
 *
 * En la carpeta:
 * - `invitacion-ana.txt`: la invitación **compacta** de Ana (154 caracteres,
 *   `UENL…`), que es la que se puede teclear en un aparato con `adb`.
 * - `eventos.txt`: lo que pasa, línea a línea. De cada mensaje del grupo que
 *   llega a Ana o a Bruno: de quién, si es un adjunto y, si es una nota, lo
 *   que dura y si **suena** al descodificarla.
 * - `orden-nota` (lo crea quien conduce): Ana manda una nota de voz al grupo.
 * - `orden-texto` (ídem): Ana manda un texto.
 * - `fin` (ídem): se acaba.
 */
class NotaVozGrupoConTelefonoRealTest {

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
    }

    private fun escritorio(raiz: File, nombre: String): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la nota de voz".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        return Escritorio(nombre, servicios)
    }

    private fun nota(segundos: Int, hz: Double): ByteArray {
        val codificador = OpusEncoder(16_000, 1, OpusApplication.OPUS_APPLICATION_VOIP).apply { setBitrate(12_000) }
        val muxer = MuxerOgg(canales = 1, tasaEntrada = 16_000)
        val trama = ShortArray(320)
        val salida = ByteArray(1500)
        var t = 0
        repeat(segundos * 50) {
            for (i in trama.indices) {
                trama[i] = (sin(2 * PI * hz * t / 16_000.0) * 8_000).toInt().toShort()
                t++
            }
            val n = codificador.encode(trama, 0, trama.size, salida, 0, salida.size)
            muxer.paquete(salida.copyOf(n))
        }
        return muxer.cerrar()
    }

    /** Lee la nota del cofre y la descodifica: (bytes, duración ms, energía media). */
    private fun oir(e: Escritorio, id: String): Triple<Int, Int, Long> {
        val sumidero = SumideroEnMemoria()
        e.engine.copiarAdjuntoA(id, sumidero)
        val bytes = sumidero.toByteArray()
        if (!LectorOgg.esOggOpus(bytes)) return Triple(bytes.size, -1, -1)
        val paquetes = LectorOgg.paquetes(bytes) ?: return Triple(bytes.size, -1, -1)
        val decodificador = OpusDecoder(48_000, 1)
        val muestras = ShortArray(5760)
        var energia = 0L
        var total = 0
        for (p in paquetes.drop(2)) {
            val n = decodificador.decode(p, 0, p.size, muestras, 0, 5760, false)
            for (i in 0 until n) energia += abs(muestras[i].toInt())
            total += n
        }
        return Triple(bytes.size, duracionNotaMs(bytes), if (total == 0) 0 else energia / total)
    }

    @Test
    fun dosEscritoriosAcompananAUnAparatoEnUnGrupo() {
        val carpeta = System.getenv("PRIVCHAT_NOTAVOZ_TELEFONO")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assumeTrue("solo con PRIVCHAT_NOTAVOZ_TELEFONO=<carpeta>", carpeta != null)
        carpeta!!.mkdirs()
        val minutos = System.getenv("PRIVCHAT_NOTAVOZ_MINUTOS")?.toLongOrNull() ?: 90L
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

        val raiz = Files.createTempDirectory("privchat-notavoz-telefono").toFile()
        val ana = escritorio(raiz, "ana")
        val bruno = escritorio(raiz, "bruno")
        val todos = listOf(ana, bruno)
        try {
            for (e in todos) e.servicios.arrancar()
            if (!espera("Tor en los dos escritorios") { todos.all { it.servicios.tor.status.value is TorStatus.Online } }) return
            bruno.engine.addContactFromInvitation(ana.engine.createInvitation("bruno"), "Ana")
            bruno.engine.sendText(ana.peerId, "hola ana, soy bruno")
            if (!espera("Ana recibe a Bruno", { bruno.engine.retryNow(ana.peerId) }) {
                    ana.engine.state.value.messages(bruno.peerId).any { it.body.startsWith("hola ana") }
                }
            ) return
            ana.engine.sendText(bruno.peerId, "hola bruno")

            // La invitación para el aparato: la compacta, que se puede teclear.
            val antes = ana.engine.state.value.invitations.map { it.inviteId }.toSet()
            ana.engine.createInvitation("aparato")
            val inviteId = ana.engine.state.value.invitations.first { it.inviteId !in antes }.inviteId
            val compacta = Invitation.asPastableText(ana.engine.invitationQrPayload(inviteId))
            File(carpeta, "invitacion-ana.txt").writeText(compacta)
            apuntar("invitacion compacta escrita (${compacta.length} caracteres)")

            // El aparato añade a Ana y le escribe: su contacto aparece aquí.
            var aparato: String? = null
            if (!espera("el aparato escribe a Ana") {
                    aparato = ana.engine.state.value.contacts.firstOrNull { c ->
                        c.peerId != bruno.peerId && ana.engine.state.value.messages(c.peerId).any { !it.outgoing }
                    }?.peerId
                    aparato != null
                }
            ) return
            val elAparato = aparato!!
            apuntar("aparato=$elAparato")
            ana.engine.sendText(elAparato, "hola desde el escritorio")

            val gid = ana.engine.createGroup("Fase 1", listOf(bruno.peerId, elAparato))
            if (!espera("Bruno ve la invitacion del grupo", { ana.engine.processRetryTick() }) {
                    bruno.engine.state.value.grupo(gid)?.pendienteAceptar == true
                }
            ) return
            bruno.engine.acceptGroupInvitation(gid)
            apuntar("grupo=$gid creado; falta que el aparato acepte")
            if (!espera("los tres activos en el grupo", {
                    bruno.engine.retryNow(ana.peerId); ana.engine.processRetryTick()
                }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == 3 }
            ) return
            for (e in todos) e.engine.sendGroupText(gid, "hola, soy ${e.nombre}")

            // A partir de aquí: obedecer órdenes y apuntar lo que llega.
            val vistos = HashSet<String>()
            var mapaAna: Long? = null
            var mapaBruno: Long? = null
            var sesionBruno = false
            var notas = 0
            var vuelta = 0
            while (!fin()) {
                Thread.sleep(1_000)
                vuelta++
                runCatching {
                    if (vuelta % 15 == 0) for (e in todos) e.engine.processRetryTick()
                    ana.engine.capacidadesDe(elAparato).let { if (it != mapaAna) { mapaAna = it; apuntar("Ana conoce el mapa del aparato: $it") } }
                    bruno.engine.capacidadesDe(elAparato).let { if (it != mapaBruno) { mapaBruno = it; apuntar("Bruno conoce el mapa del aparato: $it") } }
                    val s = bruno.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == elAparato }?.tieneSesion == true
                    if (s != sesionBruno) { sesionBruno = s; apuntar("Bruno tiene sesion con el aparato: $s") }
                    for (e in todos) {
                        for (m in e.engine.state.value.messages(gid)) {
                            if (!vistos.add(e.nombre + m.id)) continue
                            val quien = when {
                                m.outgoing -> "propio"
                                m.remitente == elAparato -> "APARATO"
                                else -> m.remitente?.take(8) ?: "?"
                            }
                            val adjunto = m.attachment
                            if (adjunto != null && !m.outgoing) {
                                val (bytes, ms, energia) = oir(e, m.id)
                                apuntar("${e.nombre} recibe NOTA id=${m.id} de=$quien nombre=${adjunto.name} bytes=$bytes duracion_ms=$ms energia=$energia suena=${energia > 50}")
                            } else {
                                apuntar("${e.nombre} ve id=${m.id} de=$quien adjunto=${adjunto != null} entrega=${m.entrega} texto=${m.body.take(80)}")
                            }
                        }
                    }
                    val ordenNota = File(carpeta, "orden-nota")
                    if (ordenNota.exists()) {
                        ordenNota.delete()
                        notas++
                        val sonido = nota(4 + notas, 440.0 + 110 * notas)
                        val coste = ana.engine.costeNotaVozGrupo(gid, sonido.size)
                        val id = ana.engine.enviarNotaVozGrupo(gid, nombreNotaDeVoz(), sonido, duracionNotaMs(sonido))
                        apuntar("Ana MANDA nota id=$id bytes=${sonido.size} duracion_ms=${duracionNotaMs(sonido)} coste=${coste.personas} personas, ${coste.bytes} B")
                    }
                    val ordenTexto = File(carpeta, "orden-texto")
                    if (ordenTexto.exists()) {
                        val texto = ordenTexto.readText().trim().ifBlank { "texto de Ana" }
                        ordenTexto.delete()
                        ana.engine.sendGroupText(gid, texto)
                        apuntar("Ana MANDA texto: $texto")
                    }
                }.onFailure { apuntar("ERROR ${it::class.simpleName}: ${it.message}") }
            }
            apuntar("fin")
        } finally {
            for (e in todos) runCatching { e.servicios.close() }
        }
    }
}
