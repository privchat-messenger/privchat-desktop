@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.transport.PuentesTexto
import es.secureaudit.p2pmsg.transport.TorStatus
import es.secureaudit.privchat.escritorio.Puentes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.bridges_apply
import es.secureaudit.privchat.escritorio.app.recursos.bridges_builtin_note
import es.secureaudit.privchat.escritorio.app.recursos.bridges_check_invalid
import es.secureaudit.privchat.escritorio.app.recursos.bridges_check_unsupported
import es.secureaudit.privchat.escritorio.app.recursos.bridges_checking
import es.secureaudit.privchat.escritorio.app.recursos.bridges_circuit_ok
import es.secureaudit.privchat.escritorio.app.recursos.bridges_circuit_ok_direct
import es.secureaudit.privchat.escritorio.app.recursos.bridges_circuit_unknown
import es.secureaudit.privchat.escritorio.app.recursos.bridges_dialog_title
import es.secureaudit.privchat.escritorio.app.recursos.bridges_fetch
import es.secureaudit.privchat.escritorio.app.recursos.bridges_fetch_failed
import es.secureaudit.privchat.escritorio.app.recursos.bridges_fetch_ok_direct
import es.secureaudit.privchat.escritorio.app.recursos.bridges_fetch_ok_tor
import es.secureaudit.privchat.escritorio.app.recursos.bridges_fetching
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_builtin
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_builtin_sub
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_direct
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_direct_sub
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_own
import es.secureaudit.privchat.escritorio.app.recursos.bridges_mode_own_sub
import es.secureaudit.privchat.escritorio.app.recursos.bridges_none_applied
import es.secureaudit.privchat.escritorio.app.recursos.bridges_own_help
import es.secureaudit.privchat.escritorio.app.recursos.bridges_restart_pending
import es.secureaudit.privchat.escritorio.app.recursos.bridges_restarted_failed
import es.secureaudit.privchat.escritorio.app.recursos.bridges_restarting
import es.secureaudit.privchat.escritorio.app.recursos.bridges_summary_hidden
import es.secureaudit.privchat.escritorio.app.recursos.bridges_summary_none
import es.secureaudit.privchat.escritorio.app.recursos.bridges_summary_plain
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import es.secureaudit.p2pmsg.comun.ahoraNanos
import kotlin.concurrent.atomics.AtomicBoolean
import org.jetbrains.compose.resources.stringResource

/**
 * **Puentes de Tor**, con los mismos tres modos que el teléfono.
 *
 * Antes esto era un cuadro de texto y un botón. Un cuadro de texto solo sirve a
 * quien ya sabe de dónde sacar una línea de puente; para todos los demás la
 * función **no existía**. Los tres modos son: no usar puentes, usar los que
 * vienen con el programa, o pegar los propios.
 *
 * Y sobre todo: **se dice qué se ha entendido de lo pegado, antes de reiniciar
 * Tor**. <https://bridges.torproject.org/> entrega obfs4 por defecto, así que
 * lo más probable que alguien pegue aquí es justo lo que hay que saber contar.
 * Sin esta comprobación arti ignoraría las líneas que no entiende, Tor
 * arrancaría por conexión directa —la que se quería evitar— y el programa diría
 * «conectado»: verdad y engaño a la vez.
 */
@Composable
fun DialogoPuentes(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    val incorporados = remember { Puentes.incorporados() }
    val hayLyrebird = remember { Puentes.binarioTransportes().isNotEmpty() }
    var modo by remember { mutableStateOf(PuentesTexto.Modo.DIRECTA) }
    var propios by remember { mutableStateOf("") }
    var cargado by remember { mutableStateOf(false) }
    var reiniciando by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<String?>(null) }
    var comprobando by remember { mutableStateOf(false) }
    var buscando by remember { mutableStateOf(false) }
    var resultadoMoat by remember { mutableStateOf<String?>(null) }
    val ambito = rememberCoroutineScope()
    // Al cerrar la ventana, la comprobacion deja de reintentar: si siguiera,
    // se cruzaria con «Probar el circuito onion» de Ajustes.
    val cerrado = remember { AtomicBoolean(false) }
    DisposableEffect(Unit) { onDispose { cerrado.store(true) } }

    // Los puentes estan en la base cifrada: leerlos es una consulta a SQLCipher
    // y eso no va en el hilo que pinta.
    LaunchedEffect(Unit) {
        val guardado = withContext(Dispatchers.IO) {
            runCatching { Puentes.leer(servicios.ajustes) }.getOrDefault("")
        }
        modo = PuentesTexto.modoDe(guardado, incorporados)
        if (modo == PuentesTexto.Modo.PROPIOS) propios = guardado
        cargado = true
    }

    // Lo que se va a guardar, segun el modo elegido.
    val elegido = when (modo) {
        PuentesTexto.Modo.DIRECTA -> ""
        PuentesTexto.Modo.INCORPORADOS -> incorporados
        PuentesTexto.Modo.PROPIOS -> propios
    }

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!reiniciando) alCerrar() },
        title = { Text(stringResource(Res.string.bridges_dialog_title)) },
        text = {
            Column(modifier = Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState())) {
                // Se mira el binario, no se supone: donde no esté —una
                // Raspberry, por ejemplo— los transportes no van. Android lo
                // lleva siempre (O47); aquí, sin él, «incorporados» sale
                // apagado y «No disponible», sin explicar el motivo (13-11).
                val incorporadosDisponibles = hayLyrebird && incorporados.isNotBlank()
                Modo(
                    titulo = stringResource(Res.string.bridges_mode_direct),
                    detalle = stringResource(Res.string.bridges_mode_direct_sub),
                    elegido = modo == PuentesTexto.Modo.DIRECTA,
                    activo = !reiniciando,
                ) { modo = PuentesTexto.Modo.DIRECTA }
                Modo(
                    titulo = stringResource(Res.string.bridges_mode_builtin),
                    detalle = stringResource(if (incorporadosDisponibles) Res.string.bridges_mode_builtin_sub else Res.string.no_disponible),
                    elegido = modo == PuentesTexto.Modo.INCORPORADOS,
                    // Sin lyrebird no hay transportes, y los que traemos los
                    // llevan: ofrecer el modo seria ofrecer lo que no puede
                    // funcionar.
                    activo = !reiniciando && incorporadosDisponibles,
                ) { modo = PuentesTexto.Modo.INCORPORADOS }
                if (modo == PuentesTexto.Modo.INCORPORADOS) {
                    Nota(stringResource(Res.string.bridges_builtin_note))
                }
                Modo(
                    titulo = stringResource(Res.string.bridges_mode_own),
                    detalle = stringResource(Res.string.bridges_mode_own_sub),
                    elegido = modo == PuentesTexto.Modo.PROPIOS,
                    activo = !reiniciando,
                ) { modo = PuentesTexto.Modo.PROPIOS }
                // Como en Android (`BridgesDialog`): el campo primero, de 3 a 6
                // líneas y sin etiqueta; debajo, de dónde sacarlos y qué se ha
                // entendido de lo pegado, **antes** de reiniciar Tor.
                if (modo == PuentesTexto.Modo.PROPIOS) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(
                        value = propios,
                        onValueChange = { propios = it },
                        enabled = !reiniciando,
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Nota(stringResource(Res.string.bridges_own_help))
                    Revision(propios)
                }

                // Pedirselos al Tor Project, en los tres modos como Android:
                // amplia lo del modo elegido (nada en «directa», los de fabrica
                // en «incorporados», lo escrito en «propios») y lo deja en el
                // campo de propios para revisarlo antes de aplicar. Solo al
                // pulsar: nada automatico (privchat-puentes-sin-automatico).
                // Va **por dentro de Tor** contra el onion de bridges; solo si
                // eso no sale, directo. Y se dice por donde vino, porque no es
                // lo mismo: por Tor no lo ve el observador local.
                TextButton(
                    enabled = !buscando && !reiniciando,
                    onClick = {
                        val base = elegido
                        buscando = true
                        resultadoMoat = null
                        ambito.launch {
                            val res = withContext(Dispatchers.IO) {
                                runCatching { pedirPuentesMoat(servicios.tor) }.getOrNull()
                            }
                            if (res == null || res.lineas.isEmpty()) {
                                resultadoMoat = MOAT_FALLO
                            } else {
                                propios = ampliarPuentes(base, res.lineas)
                                modo = PuentesTexto.Modo.PROPIOS
                                resultadoMoat =
                                    if (res.via == ViaMoat.TOR) MOAT_TOR else MOAT_DIRECTO
                            }
                            buscando = false
                        }
                    },
                ) {
                    Text(
                        stringResource(
                            if (buscando) Res.string.bridges_fetching else Res.string.bridges_fetch,
                        ),
                    )
                }
                val dichoMoat = resultadoMoat
                if (!buscando && dichoMoat != null) {
                    Text(
                        textoDeMoat(dichoMoat),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (dichoMoat == MOAT_FALLO) MaterialTheme.colorScheme.error
                        else colorVerificado,
                    )
                }

                val dicho = resultado
                if (reiniciando || comprobando || dicho != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        when {
                            comprobando -> stringResource(Res.string.bridges_checking)
                            dicho != null -> textoDeResultadoPuentes(dicho)
                            else -> stringResource(Res.string.bridges_restarting)
                        },
                        style = MaterialTheme.typography.bodySmall,
                        // Lo que ha ido mal se pinta como lo que es. Antes hasta
                        // el fallo salia en el color de «bien».
                        color = if (dicho in MALAS) MaterialTheme.colorScheme.error
                        else colorVerificado,
                    )
                    // Aquí iba `bridges_builtin_maybe_blocked` («los incorporados
                    // pueden estar bloqueados: elige propios y busca más»). Se
                    // quitó en la revisión del 13-11 (O47): no es cosa del PC ni
                    // del iPhone, Android no lo dice, y con «Buscar más puentes»
                    // ya en los tres modos el camino está a la vista.
                }
            }
        },
        confirmButton = {
            TextButton(
                // Durante la comprobacion no: reiniciar Tor debajo de ella la
                // dejaria esperando a un circuito que ya no existe.
                enabled = cargado && !reiniciando && !comprobando,
                onClick = {
                    reiniciando = true
                    resultado = null
                    ambito.launch {
                        val texto = elegido
                        val esperado = PuentesTexto.clasifica(texto).utilizables
                        val estado = withContext(Dispatchers.IO) {
                            aplicarConPlazo(servicios, texto)
                        }
                        resultado = when {
                            // «Sigue arrancando» es la verdad, no un fallo: el
                            // bootstrap continua en su hilo y la barra de arriba
                            // se entera sola, porque `estadoTor` es un StateFlow.
                            estado is TorStatus.Bootstrapping -> PENDIENTE
                            estado !is TorStatus.Online -> FALLO
                            esperado == 0 -> CIRCUITO_DIRECTO
                            else -> {
                                // Conectado y con puentes pedidos: ¿se esta
                                // usando alguno? Si no, se sale directo, que es
                                // justo lo que se queria evitar.
                                val enUso = withContext(Dispatchers.IO) {
                                    runCatching { servicios.tor.bridgesInUse() }.getOrDefault(0)
                                }
                                if (enUso == 0) {
                                    NINGUNO
                                } else {
                                    // `bridgesInUse` cuenta **lineas que el
                                    // parser acepto**, no circuitos. Un puente
                                    // aceptado y muerto arranca desde la cache y
                                    // luego falla en bucle (medido, ver
                                    // MainActivity). Asi que se prueba el
                                    // circuito de verdad antes de decir que va.
                                    //
                                    // Tor ya esta conectado y los puentes
                                    // guardados: la comprobacion no retiene la
                                    // ventana. «Cerrar» se enciende ya, como en
                                    // el telefono, y quien no quiera esperar la
                                    // repite luego con «Probar el circuito
                                    // onion». Visto el 16-09 en un Kali: con
                                    // puentes caidos la comprobacion no volvia
                                    // nunca y la ventana quedaba cerrada con
                                    // llave mas de cinco minutos.
                                    reiniciando = false
                                    comprobando = true
                                    val vivo = withContext(Dispatchers.IO) { comprobarConPlazo(servicios, cerrado) }
                                    comprobando = false
                                    if (vivo) CIRCUITO_OK else DESCONOCIDO
                                }
                            }
                        }
                        reiniciando = false
                    }
                },
            ) { Text(stringResource(Res.string.bridges_apply)) }
        },
        dismissButton = {
            TextButton(enabled = !reiniciando, onClick = alCerrar) {
                Text(stringResource(Res.string.cerrar))
            }
        },
    )
}

/** 90 s: un bootstrap legítimo con obfs4 tarda decenas de segundos. */
private const val PLAZO_SEGUNDOS = 90L

/**
 * Guarda los puentes y reinicia Tor **con plazo de verdad**.
 *
 * `withTimeoutOrNull` no vale aquí y por eso esto existe: la cancelación de
 * corrutinas es **cooperativa**, y dentro no hay ni un punto de suspensión —
 * `tor.start()` es una llamada nativa que bloquea el hilo entero—. El plazo no
 * la interrumpiría, así que con una red que bloquea Tor el diálogo se quedaba
 * cerrado con llave para siempre: ni «Aplicar», ni «Cerrar», ni cruz. Es el
 * fallo 73 otra vez, y le toca justo a quien está esquivando censura.
 *
 * Lo que sí funciona, y es lo que hace la app desde la 2.7.0: el arranque va a
 * un **hilo propio** y aquí se espera con un `CountDownLatch`. Pasado el plazo
 * se devuelve `Bootstrapping`, que es la verdad —queda guardado y Tor sigue
 * intentándolo—, y el hilo termina por su cuenta.
 */
private fun aplicarConPlazo(servicios: ServiciosEscritorio, lineas: String): TorStatus {
    runCatching { Puentes.guardar(servicios.ajustes, lineas) }
    // Antes de parar: decirle al bucle de mantenimiento que Tor ya no esta
    // listo. `stop()`+`start()` crean un handle nuevo y los servicios onion de
    // los canales propios cuelgan del handle viejo; quien los vuelve a publicar
    // es `alPonerseEnLinea()`, y el tick solo lo llama al pasar de «no listo» a
    // «listo». Sin esto, los canales quedaban mudos hasta reabrir el programa,
    // y la autoprueba de 20 min no lo veia porque prueba el onion de mensajeria,
    // que si se republica.
    runCatching { servicios.marcarTorNoListo() }
    runCatching { servicios.tor.stop() }
    // El arranque va a una corrutina propia (Dispatchers.IO) y aqui se espera
    // CON plazo: pasado, se devuelve Bootstrapping y la corrutina termina por
    // su cuenta (el plazo cancela la espera, no el arranque).
    val aparte = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val tarea = aparte.async {
        try {
            // `antesDeArrancar` consume aquí el apunte de limpieza: es el único
            // momento en que no hay ningún arti vivo que reescriba los ficheros.
            // Por el servicio y no 	or.start(): con el aparato parado por una
            // mudanza no arranca (O89).
            servicios.arrancarTorAMano()
        } catch (e: Throwable) {
            Registro.w(TAG_PUENTES, "el arranque tras aplicar puentes fallo", e)
            null
        }
    }
    val salida = runBlocking { withTimeoutOrNull(PLAZO_SEGUNDOS * 1000) { tarea.await() } }
    return salida ?: TorStatus.Bootstrapping
}

/**
 * 180 s para la comprobacion: el descriptor recien publicado tarda en llegar a
 * los directorios, y el circuito de rendezvous con obfs4 lleva su rato.
 */
private const val PLAZO_COMPROBACION_SEGUNDOS = 180L

/** Pausa entre intentos de la autoprueba dentro del plazo. */
private const val PAUSA_REINTENTO_MS = 10_000L

/**
 * La autoprueba del circuito onion **con plazo de verdad**.
 *
 * El plazo propio de `selfTest` empieza a contar **despues** de enviar, y el
 * envio espera a que arti abra el circuito sin limite (§8.38; fallo
 * 77). Con puentes caidos no volvia nunca. Por la misma razon que en
 * [aplicarConPlazo], va en un hilo propio y aqui se espera con plazo: pasado,
 * se dice «sin respuesta todavia», que es la verdad, y el hilo acaba solo
 * cuando arti se rinda.
 *
 * Y **se reintenta** dentro del plazo. Visto el 16-09 en el Kali: justo
 * despues de reiniciar Tor, el primer intento fallaba en segundos con «Unable
 * to download hidden service descriptor», porque el descriptor recien subido
 * aun no estaba en los directorios. Un solo intento daba «no ha vuelto nada»
 * con los puentes funcionando.
 *
 * Deja de reintentar en cuanto se cierra la ventana ([cerrado]), y cada
 * intento pasa por [ServiciosEscritorio.probarCircuito], que no deja que dos
 * autopruebas se crucen.
 */
private fun comprobarConPlazo(servicios: ServiciosEscritorio, cerrado: AtomicBoolean): Boolean {
    val aparte = CoroutineScope(Dispatchers.IO + SupervisorJob())
    val limite = ahoraNanos() + PLAZO_COMPROBACION_SEGUNDOS * 1_000_000_000L
    val tarea = aparte.async {
        try {
            while (!cerrado.load() && ahoraNanos() < limite) {
                if (servicios.probarCircuito()) return@async true
                delay(PAUSA_REINTENTO_MS)
            }
            false
        } catch (e: Throwable) {
            Registro.w(TAG_PUENTES, "la comprobacion de los puentes fallo", e)
            false
        }
    }
    return runBlocking { withTimeoutOrNull(PLAZO_COMPROBACION_SEGUNDOS * 1000) { tarea.await() } } ?: false
}

private const val TAG_PUENTES = "Puentes"

/** Los resultados que son malas noticias, para pintarlos como tales. */
private val MALAS = setOf(FALLO, NINGUNO, DESCONOCIDO)

// Claves internas del resultado, para no meter texto de interfaz en el código.
private const val PENDIENTE = "pendiente"
private const val FALLO = "fallo"
private const val NINGUNO = "ninguno"
private const val CIRCUITO_OK = "ok"
private const val CIRCUITO_DIRECTO = "directo"
private const val DESCONOCIDO = "desconocido"
private const val MOAT_TOR = "moat-tor"
private const val MOAT_DIRECTO = "moat-directo"
private const val MOAT_FALLO = "moat-fallo"

/** Qué se dice después de pedirle puentes al Tor Project. */
@Composable
private fun textoDeMoat(clave: String): AnnotatedString = when (clave) {
    MOAT_TOR -> textoConNegritasPuentes(stringResource(Res.string.bridges_fetch_ok_tor))
    MOAT_DIRECTO -> textoConNegritasPuentes(stringResource(Res.string.bridges_fetch_ok_direct))
    else -> textoConNegritasPuentes(stringResource(Res.string.bridges_fetch_failed))
}

/** Una opción de modo. La fila entera es pulsable, no solo el círculo. */
@Composable
private fun Modo(
    titulo: String,
    detalle: String,
    elegido: Boolean,
    activo: Boolean,
    alElegir: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .let { if (activo) it.clickable(onClick = alElegir) else it }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.Top,
    ) {
        RadioButton(selected = elegido, onClick = alElegir, enabled = activo)
        // Las medidas de `Opcion` en Android: 4 dp al lado y 10 arriba, para
        // que el título quede a la altura del círculo.
        Column(Modifier.padding(start = 4.dp, top = 10.dp)) {
            Text(
                titulo,
                style = MaterialTheme.typography.bodyLarge,
                color = if (activo) MaterialTheme.colorScheme.onSurface
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                textoConNegritasPuentes(detalle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Nota(texto: String) {
    Text(
        textoConNegritasPuentes(texto),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        // `Detalle` de Android: alineado con el texto de las opciones.
        modifier = Modifier.padding(start = 48.dp, bottom = 4.dp),
    )
}

/**
 * Lo que se ha entendido de lo pegado. Se dice **antes** de reiniciar Tor.
 */
@Composable
private fun Revision(lineas: String) {
    // Como `Resumen` en Android: nada mientras el campo esté vacío; una línea
    // y, si hace falta, lo que no sirve, en rojo.
    if (lineas.isBlank()) return
    val c = remember(lineas) { PuentesTexto.clasifica(lineas) }
    Spacer(Modifier.height(6.dp))
    Text(
        when {
            c.utilizables == 0 -> textoConNegritasPuentes(stringResource(Res.string.bridges_summary_none))
            c.transportes.isNotEmpty() -> textoConNegritasPuentes(
                stringResource(Res.string.bridges_summary_hidden, c.utilizables),
            )
            else -> textoConNegritasPuentes(stringResource(Res.string.bridges_summary_plain, c.utilizables))
        },
        style = MaterialTheme.typography.bodySmall,
        color = when {
            c.utilizables == 0 -> MaterialTheme.colorScheme.error
            c.transportes.isNotEmpty() -> colorVerificado
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        },
    )
    if (c.noSoportados.isNotEmpty()) {
        Text(
            textoConNegritasPuentes(
                stringResource(Res.string.bridges_check_unsupported, c.noSoportados.joinToString(", ")),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    if (c.invalidos > 0) {
        Text(
            stringResource(Res.string.bridges_check_invalid, c.invalidos),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

/**
 * Quita las etiquetas de negrita que traen algunas cadenas.
 *
 * En Android esos textos se pintan como HTML; aquí no, y enseñar un `<b>`
 * literal en pantalla sería exactamente la clase de descuido que salió en la
 * revisión de la interfaz. Se copian las palabras, no el formato.
 */
private fun sinEtiquetas(texto: String): String =
    texto.replace(Regex("</?b>"), "").replace(Regex("</?i>"), "")

/**
 * Lo mismo que `AnnotatedString.fromHtml` en Android para estas cadenas: el
 * `<b>` se pinta en negrita (y el `<i>` en cursiva) en vez de quitarlo. Así
 * «no funciona» y «directamente» resaltan igual que en el teléfono. Solo
 * entiende esas dos etiquetas, que son las únicas que llevan.
 */
internal fun textoConNegritasPuentes(texto: String): AnnotatedString = buildAnnotatedString {
    var desde = 0
    var negrita = false
    var cursiva = false
    fun trozo(hasta: Int) {
        if (hasta <= desde) return
        val parte = texto.substring(desde, hasta)
        if (!negrita && !cursiva) {
            append(parte)
        } else {
            withStyle(
                SpanStyle(
                    fontWeight = if (negrita) FontWeight.Bold else null,
                    fontStyle = if (cursiva) FontStyle.Italic else null,
                ),
            ) { append(parte) }
        }
    }
    for (m in Regex("</?[bi]>").findAll(texto)) {
        trozo(m.range.first)
        when (m.value) {
            "<b>" -> negrita = true
            "</b>" -> negrita = false
            "<i>" -> cursiva = true
            "</i>" -> cursiva = false
        }
        desde = m.range.last + 1
    }
    trozo(texto.length)
}

/** El texto del resultado, ya en castellano de la casa (o el idioma que toque). */
@Composable
internal fun textoDeResultadoPuentes(clave: String): String = when (clave) {
    PENDIENTE -> stringResource(Res.string.bridges_restart_pending)
    NINGUNO -> sinEtiquetas(stringResource(Res.string.bridges_none_applied))
    CIRCUITO_OK -> stringResource(Res.string.bridges_circuit_ok)
    CIRCUITO_DIRECTO -> stringResource(Res.string.bridges_circuit_ok_direct)
    FALLO -> stringResource(Res.string.bridges_restarted_failed)
    DESCONOCIDO -> stringResource(Res.string.bridges_circuit_unknown)
    else -> stringResource(Res.string.bridges_restart_pending)
}
