package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.chat.MessageState
import es.secureaudit.privchat.chat.TextosMotor
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.Nativo
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import io.github.jaredmdobson.concentus.OpusApplication
import io.github.jaredmdobson.concentus.OpusDecoder
import io.github.jaredmdobson.concentus.OpusEncoder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * **La nota de voz de grupo entre tres escritorios, por Tor de verdad**, y un
 * miembro con la 2.31.0 publicada: los dos criterios de «hecho» de la fase 1
 * de las llamadas en grupo que no se pueden dar por buenos con el bus en
 * memoria (docs/diseno-llamadas-grupo-y-directos.md §17).
 *
 * Cada escritorio es un [ServiciosEscritorio] entero —almacén cifrado en
 * disco estrenado con su frase, su arti, su onion, su relleno y su tick—, que
 * es lo que hay debajo de la ventana. La nota es Ogg Opus hecho con el
 * códec y el escritor de la aplicación, y al llegar se descodifica con ellos:
 * no basta con que lleguen los bytes, tiene que sonar.
 *
 * No corre sola: sale a la red y tarda minutos.
 *
 * ```
 * PRIVCHAT_NOTAVOZ_TOR=1 gradlew :escritorio-app:jvmTest --tests "*NotaVozGrupoTorRealTest*"
 * ```
 *
 * **Con el miembro de la 2.31.0** (`pruebas/interop-231/`): se arranca antes,
 * en su proceso y con sus binarios publicados, y se le da a esta prueba la
 * misma carpeta de buzón con `PRIVCHAT_NOTAVOZ_BUZON`. Por el buzón solo
 * viaja su invitación; todo lo demás, por Tor. Lo que se le exige está abajo,
 * en el paso 6.
 */
class NotaVozGrupoTorRealTest {

    private class Escritorio(val nombre: String, val servicios: ServiciosEscritorio) {
        val engine get() = servicios.engine
        val peerId: String get() = engine.peerId
    }

    private val t0 = System.currentTimeMillis()
    private fun s() = (System.currentTimeMillis() - t0) / 1000
    private val metricas = StringBuilder()
    private fun metrica(clave: String, valor: Any) {
        val linea = "$clave = $valor   [t=${s()} s]"
        println(">>> METRICA $linea")
        metricas.appendLine(linea)
    }

    private fun escritorio(raiz: File, nombre: String): Escritorio {
        val dir = File(raiz, nombre).apply { mkdirs() }
        val almacen = AlmacenEscritorio.estrenar(dir, "una frase larga de prueba para la nota de voz".toCharArray())
        val servicios = ServiciosEscritorio(almacen, displayName = nombre)
        servicios.preferencias.condicionesAceptadas = true
        return Escritorio(nombre, servicios)
    }

    private fun espera(que: String, minutos: Long, cada: Long = 10_000, paso: () -> Unit = {}, condicion: () -> Boolean): Boolean {
        val inicio = System.currentTimeMillis()
        var ultimoPaso = 0L
        while (System.currentTimeMillis() - inicio < minutos * 60_000) {
            if (runCatching(condicion).getOrDefault(false)) {
                println(">>> OK en ${(System.currentTimeMillis() - inicio) / 1000} s: $que   [t=${s()} s]")
                return true
            }
            if (System.currentTimeMillis() - ultimoPaso > cada) {
                runCatching(paso)
                ultimoPaso = System.currentTimeMillis()
            }
            Thread.sleep(500)
        }
        println(">>> TIEMPO AGOTADO ($minutos min): $que   [t=${s()} s]")
        return runCatching(condicion).getOrDefault(false)
    }

    private fun mensajes(e: Escritorio, chat: String) = e.engine.state.value.messages(chat)

    /** Un tono de [segundos] s en Ogg Opus, con el códec y el escritor de la aplicación (los de `AudioJvm`). */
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

    /** Lo que la app haría al tocar «play»: leer el adjunto del cofre y descodificarlo. Devuelve la energía media. */
    private fun oir(e: Escritorio, id: String): Pair<ByteArray, Long> {
        val sumidero = SumideroEnMemoria()
        e.engine.copiarAdjuntoA(id, sumidero)
        val bytes = sumidero.toByteArray()
        assertTrue("${e.nombre}: lo recibido es una nota Ogg Opus", LectorOgg.esOggOpus(bytes))
        val paquetes = LectorOgg.paquetes(bytes)!!
        val decodificador = OpusDecoder(48_000, 1)
        val muestras = ShortArray(5760)
        var energia = 0L
        var total = 0
        for (p in paquetes.drop(2)) {
            val n = decodificador.decode(p, 0, p.size, muestras, 0, 5760, false)
            for (i in 0 until n) energia += abs(muestras[i].toInt())
            total += n
        }
        return bytes to (if (total == 0) 0 else energia / total)
    }

    @Test
    fun laNotaDeVozLlegaATresEscritoriosPorTorYElDeLa231RecibeElAviso() {
        assumeTrue("solo con PRIVCHAT_NOTAVOZ_TOR=1", System.getenv("PRIVCHAT_NOTAVOZ_TOR") == "1")
        val buzon = System.getenv("PRIVCHAT_NOTAVOZ_BUZON")?.takeIf { it.isNotBlank() }?.let { File(it) }
        assertTrue("hace falta la biblioteca nativa de arti", Nativo.cargar())
        val raiz = Files.createTempDirectory("privchat-notavoz-tor").toFile()
        val todos = listOf("ana", "bruno", "carla").map { escritorio(raiz, it) }
        val (ana, bruno, carla) = todos
        val informe = File("build/nota-voz-grupo-tor").apply { mkdirs() }
        try {
            // 1. Los tres con su onion publicado.
            for (e in todos) e.servicios.arrancar()
            assertTrue(
                "los tres escritorios en línea",
                espera("Tor en los tres", 15) { todos.all { it.servicios.tor.status.value is TorStatus.Online } },
            )
            metrica("tor.los_tres_en_linea.segundos", s())

            // 2. Ana se empareja con Bruno y con Carla (invitación + saludo en los dos sentidos).
            for (m in listOf(bruno, carla)) {
                m.engine.addContactFromInvitation(ana.engine.createInvitation(m.nombre), "Ana")
                m.engine.sendText(ana.peerId, "hola ana, soy ${m.nombre}")
            }
            assertTrue(espera("Ana recibe los dos saludos", 15, paso = {
                for (m in listOf(bruno, carla)) m.engine.retryNow(ana.peerId)
            }) { listOf(bruno, carla).all { m -> mensajes(ana, m.peerId).any { it.body.startsWith("hola ana") } } })
            for (m in listOf(bruno, carla)) ana.engine.sendText(m.peerId, "hola ${m.nombre}")
            assertTrue(espera("los dos reciben la respuesta", 15, paso = {
                for (m in listOf(bruno, carla)) ana.engine.retryNow(m.peerId)
            }) { listOf(bruno, carla).all { m -> mensajes(m, ana.peerId).any { it.body.startsWith("hola ") } } })

            // 2 bis. El miembro con la 2.31.0, si está: su invitación llega por el buzón.
            var viejo: String? = null
            if (buzon != null) {
                val f = File(buzon, "invitacion-viejo.txt")
                assertTrue("la 2.31.0 deja su invitación en el buzón", espera("invitación de la 2.31.0", 15) { f.isFile && f.length() > 0 })
                viejo = ana.engine.addContactFromInvitation(f.readText().trim(), "Viejo 2.31.0")
                ana.engine.sendText(viejo, "hola, la del grupo soy yo")
                assertTrue(
                    "la 2.31.0 confirma el saludo de Ana",
                    espera("ACK de la 2.31.0", 15, paso = { ana.engine.retryNow(viejo) }) {
                        mensajes(ana, viejo).any { it.outgoing && it.state == MessageState.ACKED }
                    },
                )
                metrica("viejo.emparejado", viejo.take(8))
            }

            // 3. El grupo.
            val invitados = listOfNotNull(bruno.peerId, carla.peerId, viejo)
            val gid = ana.engine.createGroup("Fase 1", invitados)
            assertTrue(espera("Bruno y Carla ven la invitación", 15, paso = { ana.engine.processRetryTick() }) {
                listOf(bruno, carla).all { it.engine.state.value.grupo(gid)?.pendienteAceptar == true }
            })
            for (m in listOf(bruno, carla)) m.engine.acceptGroupInvitation(gid)
            val miembros = invitados.size + 1
            assertTrue(
                "todos activos en el grupo de Ana ($miembros)",
                espera("Ana tiene a todos activos", 20, paso = {
                    for (m in listOf(bruno, carla)) m.engine.retryNow(ana.peerId)
                    ana.engine.processRetryTick()
                }) { ana.engine.state.value.grupo(gid)?.miembrosActivos == miembros },
            )
            assertTrue(espera("Bruno y Carla tienen la lista completa", 20, paso = { ana.engine.processRetryTick() }) {
                listOf(bruno, carla).all { it.engine.state.value.grupo(gid)?.let { g -> g.enLista && g.miembrosActivos == miembros } == true }
            })
            fun conSesion(a: Escritorio, b: Escritorio) =
                a.engine.state.value.grupo(gid)?.miembros?.firstOrNull { it.peerId == b.peerId }?.tieneSesion == true
            assertTrue(
                "Bruno y Carla se presentan (solo se conocen por el grupo)",
                espera("sesión entre Bruno y Carla", 30, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    conSesion(bruno, carla) && conSesion(carla, bruno)
                },
            )
            metrica("grupo.formado.segundos", s())

            // 4. Cada uno escribe: así se enseñan el bit, y los mapas de capacidades se cruzan solos.
            for (e in todos) e.engine.sendGroupText(gid, "hola, soy ${e.nombre}")
            assertTrue(espera("los tres saludos llegan a los tres", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                todos.all { e -> mensajes(e, gid).count { it.body.startsWith("hola, soy") } == 3 }
            })
            assertTrue(
                "los tres conocen el mapa de los otros dos",
                espera("mapas de capacidades cruzados", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                    todos.all { a -> todos.filter { it !== a }.all { b -> a.engine.oyeNotaVozGrupo(b.peerId) } }
                },
            )
            if (viejo != null) {
                assertNull("la 2.31.0 no ha anunciado nada, y no se le manda nada a ciegas", ana.engine.capacidadesDe(viejo))
                assertFalse(ana.engine.oyeNotaVozGrupo(viejo))
            }

            // 5. La nota de Ana: seis segundos, Ogg Opus de la aplicación.
            val sonido = nota(6, 440.0)
            val duracion = duracionNotaMs(sonido)
            metrica("nota.bytes", sonido.size)
            metrica("nota.duracion_ms", duracion)
            val coste = ana.engine.costeNotaVozGrupo(gid, sonido.size)
            metrica("nota.coste", "${coste.personas} personas, ${coste.bytes} B")
            val tNota = System.currentTimeMillis()
            val id = ana.engine.enviarNotaVozGrupo(gid, nombreNotaDeVoz(), sonido, duracion)
            for (m in listOf(bruno, carla)) {
                assertTrue(
                    "${m.nombre} recibe la nota de Ana como audio",
                    espera("la nota llega a ${m.nombre}", 15, paso = { ana.engine.retryNow(m.peerId) }) {
                        mensajes(m, gid).any { it.id == id && it.attachment != null }
                    },
                )
                metrica("nota.de_ana.llega_a_${m.nombre}.segundos", (System.currentTimeMillis() - tNota) / 1000.0)
                val (bytes, energia) = oir(m, id)
                assertArrayEquals("${m.nombre}: los bytes son los que grabó Ana", sonido, bytes)
                assertTrue("${m.nombre}: suena, no es silencio (energía $energia)", energia > 500)
                val enChat = mensajes(m, gid).first { it.id == id }
                assertEquals(ana.peerId, enChat.remitente)
                assertTrue(esNotaDeVoz(enChat.attachment!!.name))
                assertTrue(abs(duracionNotaMs(bytes) - 6_000) <= 60)
            }
            assertTrue(
                "Ana la ve entregada a todos",
                espera("entregada a ${miembros - 1} de ${miembros - 1}", 15, paso = { ana.engine.processRetryTick() }) {
                    mensajes(ana, gid).first { it.id == id }.entrega == (miembros - 1 to miembros - 1)
                },
            )
            metrica("nota.de_ana.entregada_a_todos.segundos", (System.currentTimeMillis() - tNota) / 1000.0)

            // 6. El miembro con la 2.31.0: el aviso, con el mismo id, y sigue vivo.
            if (viejo != null && buzon != null) {
                val eventos = File(buzon, "viejo-eventos.txt")
                val aviso = TextosMotor.reserva(TextosMotor.Clave.AVISO_NOTA_VOZ_GRUPO, emptyList())
                assertTrue(
                    "la 2.31.0 pinta el aviso de texto con el id de la nota, y no un adjunto",
                    espera("el aviso en la 2.31.0", 15) {
                        eventos.isFile && eventos.readLines().any { it.contains("mensaje id=$id") && it.contains("adjunto=false") && it.contains(aviso) }
                    },
                )
                assertTrue(
                    "la 2.31.0 sigue viva: su respuesta llega al grupo",
                    espera("la respuesta de la 2.31.0", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                        mensajes(ana, gid).any { it.remitente == viejo && it.body.startsWith("viejo: he recibido el aviso") }
                    },
                )
                assertTrue(
                    "y su reacción cuelga de la nota de Ana",
                    espera("la reacción de la 2.31.0", 20, paso = { ana.engine.processRetryTick() }) {
                        mensajes(ana, gid).first { it.id == id }.reacciones.isNotEmpty()
                    },
                )
                // Sigue recibiendo lo de después.
                ana.engine.sendGroupText(gid, "y esto va despues de la nota")
                assertTrue(
                    "la 2.31.0 sigue recibiendo",
                    espera("el texto siguiente en la 2.31.0", 15, paso = { ana.engine.retryNow(viejo) }) {
                        eventos.readLines().any { it.contains("texto=y esto va despues de la nota") }
                    },
                )
                // Las presentaciones entre el de la 2.31.0 y los dos que solo le conocen por el grupo (O225, 27-11-2026):
                // lo que él escribió le llega a Bruno y a Carla, y lo que escriba Bruno le llega a él. Sin sesión entre
                // ellos no habría ni lo uno ni lo otro. Solo corre lo que corre en la app: el tick.
                val tPres = System.currentTimeMillis()
                assertTrue(
                    "a Bruno y a Carla les llega lo que escribió el de la 2.31.0 (se han presentado por el grupo)",
                    espera("la respuesta de la 2.31.0 en Bruno y en Carla", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                        listOf(bruno, carla).all { e -> mensajes(e, gid).any { it.remitente == viejo && it.body.startsWith("viejo: he recibido el aviso") } }
                    },
                )
                bruno.engine.sendGroupText(gid, "bruno escribe y el viejo lo lee")
                assertTrue(
                    "y al de la 2.31.0 le llega lo que escribe Bruno",
                    espera("el texto de Bruno en la 2.31.0", 20, paso = { for (e in todos) e.engine.processRetryTick() }) {
                        eventos.readLines().any { it.contains("texto=bruno escribe y el viejo lo lee") }
                    },
                )
                metrica("viejo.presentado_con_los_dos_nuevos.segundos", (System.currentTimeMillis() - tPres) / 1000)
                metrica("viejo.sesion_con_bruno_y_carla", listOf(bruno, carla).joinToString { "${it.nombre}=${it.engine.haySesionCon(viejo)}" })
                assertFalse("y no dio ningún error", eventos.readLines().any { it.contains("ERROR") })
                assertNull("sigue sin anunciar nada", ana.engine.capacidadesDe(viejo))
                metrica("viejo.eventos", eventos.readLines().size)
            }

            // 7. La de un miembro (no el admin): Bruno a todos.
            val sonido2 = nota(3, 660.0)
            val tNota2 = System.currentTimeMillis()
            val id2 = bruno.engine.enviarNotaVozGrupo(gid, nombreNotaDeVoz(), sonido2, duracionNotaMs(sonido2))
            for (m in listOf(ana, carla)) {
                assertTrue(
                    "${m.nombre} recibe la nota de Bruno como audio",
                    espera("la nota de Bruno llega a ${m.nombre}", 15, paso = { bruno.engine.retryNow(m.peerId) }) {
                        mensajes(m, gid).any { it.id == id2 && it.attachment != null }
                    },
                )
                metrica("nota.de_bruno.llega_a_${m.nombre}.segundos", (System.currentTimeMillis() - tNota2) / 1000.0)
                val (bytes, energia) = oir(m, id2)
                assertArrayEquals(sonido2, bytes)
                assertTrue(energia > 500)
            }
            metrica("resultado", "OK")
        } finally {
            File(informe, "metricas.txt").writeText(metricas.toString())
            if (buzon != null) runCatching { File(buzon, "fin").writeText("fin") }
            for (e in todos) runCatching { e.servicios.close() }
        }
    }
}
