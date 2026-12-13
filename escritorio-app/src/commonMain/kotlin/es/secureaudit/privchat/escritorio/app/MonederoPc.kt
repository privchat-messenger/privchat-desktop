@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.formatearHoraDeMensaje
import es.secureaudit.p2pmsg.monero.MoneroExcepcion
import es.secureaudit.p2pmsg.monero.MovimientoMonero
import es.secureaudit.p2pmsg.monero.RedMonero
import es.secureaudit.p2pmsg.monero.ServicioMonedero
import es.secureaudit.p2pmsg.protocol.PagoPayload
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/*
 * El monedero de Monero en el escritorio (docs/diseno-monedero-monero.md §16):
 * el mismo `ServicioMonedero` que en Android, con la misma pantalla propia
 * ([PantallaMonedero] sobre [PantallaPropia]). Abierto solo con ella delante (D6). En las
 * copias de Apple no existe (D9): `servicios.monedero` es null y el grupo no
 * sale. Aquí no hay FLAG_SECURE: un PC no tiene esa protección (ver
 * PantallaAjustes.kt).
 *
 * commonMain también compila para el iPhone: nada de java.* (los importes se
 * formatean con Long).
 */

// ---------------- importes, sin BigDecimal ----------------

private const val DECIMALES = 12

/** 1 500 000 000 000 → «1.5»; sin ceros de más, con punto, como lo escribe Monero. */
internal fun formatoXmrPc(atomicas: Long): String {
    val entera = atomicas / RedMonero.ATOMICAS_POR_XMR
    val resto = (atomicas % RedMonero.ATOMICAS_POR_XMR).toString().padStart(DECIMALES, '0').trimEnd('0')
    return if (resto.isEmpty()) entera.toString() else "$entera.$resto"
}

/** «0,5» o «0.5» → atómicas; null si no es un importe válido (más de 12 decimales, cero, desbordado). */
internal fun leerXmrPc(texto: String): Long? {
    val t = texto.trim().replace(',', '.')
    if (t.isEmpty() || t.count { it == '.' } > 1 || t.any { !it.isDigit() && it != '.' }) return null
    val entera = t.substringBefore('.').ifEmpty { "0" }
    val frac = t.substringAfter('.', "")
    if (frac.length > DECIMALES || entera.length > 7) return null
    val v = entera.toLong() * RedMonero.ATOMICAS_POR_XMR + frac.padEnd(DECIMALES, '0').toLong()
    return v.takeIf { it > 0 }
}

/** `monero:<dirección>?tx_amount=0.5` o la dirección sola. */
internal fun leerQrMoneroPc(texto: String): Pair<String, Long?> {
    val sin = texto.trim().removePrefix("monero:")
    val importe = sin.substringAfter('?', "").split('&')
        .firstOrNull { it.startsWith("tx_amount=") }?.substringAfter('=')?.let(::leerXmrPc)
    return sin.substringBefore('?') to importe
}

private fun fecha(s: Long): String = formatearHoraDeMensaje(s.toDouble())

/** 3784012 → «3 784 012» (sin java.*: commonMain compila también para el iPhone). */
private fun numeroPc(n: Long): String = n.toString().reversed().chunked(3).joinToString("\u00A0").reversed()

/** Por encima de esto se enseña «bloque X de Y» (una vuelta normal trae uno o dos). */
private const val BLOQUES_PARA_CONTADOR_PC = 20L

@Composable
private fun textoFallo(e: Throwable): String = when ((e as? MoneroExcepcion)?.codigo) {
    MoneroExcepcion.SIN_RED -> stringResource(Res.string.monedero_err_sin_red)
    MoneroExcepcion.FONDOS -> stringResource(Res.string.monedero_err_fondos)
    MoneroExcepcion.DIRECCION -> stringResource(Res.string.monedero_err_direccion)
    MoneroExcepcion.NO_PREPARADO -> stringResource(Res.string.monedero_err_en_vuelo)
    MoneroExcepcion.CONTRASENA -> stringResource(Res.string.monedero_err_contrasena)
    MoneroExcepcion.COMISION -> stringResource(Res.string.monedero_err_comision)
    else -> stringResource(Res.string.monedero_err_otro, e.message ?: "?")
}

@Composable
private fun Nota(r: StringResource, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant) =
    Text(stringResource(r), style = MaterialTheme.typography.bodySmall, color = color)

// ---------------- la pantalla del monedero ----------------

private sealed interface PasoAltaPc {
    data class Semilla(val palabras: List<String>) : PasoAltaPc
    data class Comprobar(val palabras: List<String>) : PasoAltaPc
    data object Restaurar : PasoAltaPc
    data object Trabajando : PasoAltaPc
}

/**
 * Ajustes → Monedero, como `MonederoPantalla` de Android (O58 y O37 de
 * docs/diseno-apariencia.md): [PantallaPropia] con el icono en su círculo de
 * 80 dp y, debajo, las tarjetas (saldo, «Interrumpido», historial, opciones).
 * Abre el monedero al entrar y lo cierra al salir (D6).
 */
@Composable
internal fun PantallaMonedero(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    val titulo = stringResource(Res.string.monedero_titulo)
    val resumen = stringResource(Res.string.monedero_resumen)
    val s = servicios.monedero
    if (s == null) {
        PantallaPropia(Res.drawable.ic_monedero, titulo, resumen, alCerrar, tamCirculo = 80.dp, tamIcono = 40.dp, alfa = 0.18f) {
            Nota(Res.string.no_disponible)
        }
        return
    }
    val vista by s.vista.collectAsState()
    val interrumpido by s.interrumpido.collectAsState()
    val ambito = rememberCoroutineScope()
    var alta by remember { mutableStateOf<PasoAltaPc?>(null) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var recibir by remember { mutableStateOf(false) }
    var enviar by remember { mutableStateOf(false) }
    var verSemilla by remember { mutableStateOf<List<String>?>(null) }
    var pedirSemilla by remember { mutableStateOf(false) }
    var pedirBorrar by remember { mutableStateOf(false) }
    var pedirPendiente by remember { mutableStateOf(false) }
    var abriendoSemilla by remember { mutableStateOf(false) }
    var nodoEditando by remember { mutableStateOf(false) }
    var detalle by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        s.abrir()
        onDispose { s.cerrarDespues() }
    }
    LaunchedEffect(vista.encendido, vista.existe, vista.semillaPendiente) { if (vista.encendido && vista.existe) s.abrir() }

    fun trabajar(bloque: suspend () -> Unit) {
        ambito.launch {
            try {
                bloque()
            } catch (e: Exception) {
                fallo = e
                if (alta == PasoAltaPc.Trabajando) alta = null
            }
        }
    }

    PantallaPropia(
        icono = Res.drawable.ic_monedero,
        titulo = titulo,
        resumen = if (!vista.encendido || !vista.existe) resumen else null,
        alCerrar = alCerrar,
        tamCirculo = 80.dp,
        tamIcono = 40.dp,
        alfa = 0.18f,
    ) {
        when (val a = alta) {
            is PasoAltaPc.Semilla -> PasoSemillaPc(a.palabras) { alta = PasoAltaPc.Comprobar(a.palabras) }
            is PasoAltaPc.Comprobar -> ComprobarSemillaPc(a.palabras, alVolver = { alta = PasoAltaPc.Semilla(a.palabras) }) {
                alta = null
                s.semillaConfirmada()
            }
            PasoAltaPc.Restaurar -> RestaurarPc(alCancelar = { alta = null }) { semilla, altura ->
                alta = PasoAltaPc.Trabajando
                trabajar {
                    try { s.restaurar(semilla, altura) } finally { semilla.fill(0) }
                    alta = null
                }
            }
            PasoAltaPc.Trabajando -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.monedero_creando), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            }
            null -> when {
                !vista.encendido -> IntroMonederoPc { s.encender() }
                !vista.existe -> {
                    TarjetaPropia(null) {
                        Text(stringResource(Res.string.monedero_alta_texto), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = {
                            alta = PasoAltaPc.Trabajando
                            trabajar {
                                val semilla = s.crear()
                                val palabras = semilla.decodeToString().trim().split(Regex("\\s+"))
                                semilla.fill(0)
                                alta = PasoAltaPc.Semilla(palabras)
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_crear)) }
                        OutlinedButton(onClick = { alta = PasoAltaPc.Restaurar }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_restaurar)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { ambito.launch { s.apagar() } }) { Text(stringResource(Res.string.monedero_apagar)) }
                }
                // Creado, pero sin comprobar la semilla: salir a mitad no se salta este paso.
                vista.semillaPendiente -> {
                    TarjetaPropia(null) {
                        Text(stringResource(Res.string.monedero_pendiente_texto), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { pedirPendiente = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_pendiente_boton)) }
                    }
                    Spacer(Modifier.height(12.dp))
                    TextButton(onClick = { pedirBorrar = true }) { Text(stringResource(Res.string.monedero_borrar), color = MaterialTheme.colorScheme.error) }
                }
                else -> PrincipalPc(
                    vista, interrumpido, s::olvidarInterrumpido,
                    alRecibir = { recibir = true }, alEnviar = { enviar = true }, alSincronizar = s::sincronizarAhora,
                    alSemilla = { pedirSemilla = true }, alNodo = { nodoEditando = true },
                    alApagar = { ambito.launch { s.apagar() } }, alBorrar = { pedirBorrar = true },
                    alMovimiento = { detalle = it.txid },
                )
            }
        }
    }

    if (recibir) DialogoRecibirPc(s) { recibir = false }
    // Por txid: lo que llega al sincronizar (las confirmaciones) se ve con el detalle abierto.
    detalle?.let { t ->
        val m = vista.historial.firstOrNull { it.txid == t }
        if (m == null) detalle = null else DetalleMovimientoPc(s, m, vista) { detalle = null }
    }
    if (enviar) DialogoEnviarPc(servicios, s, destino = null) { enviar = false }
    if (pedirSemilla) DialogoSecreto(servicios, stringResource(Res.string.monedero_secreto_semilla), alConfirmado = {
        pedirSemilla = false
        abriendoSemilla = true
        trabajar {
            try {
                val b = s.semilla()
                verSemilla = b.decodeToString().trim().split(Regex("\\s+"))
                b.fill(0)
            } finally {
                abriendoSemilla = false
            }
        }
    }, alCerrar = { pedirSemilla = false })
    // Pantalla entera como en Android (O66): la rejilla en su tarjeta y «Listo» a todo el ancho.
    verSemilla?.let { p ->
        PantallaMonederoEncima(stringResource(Res.string.monedero_semilla_titulo), null, alCerrar = { verSemilla = null }) {
            TarjetaPropia(null) { RejillaSemillaPc(p) }
            Spacer(Modifier.height(12.dp))
            Button(onClick = { verSemilla = null }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_listo)) }
        }
    }
    if (pedirPendiente) DialogoSecreto(servicios, stringResource(Res.string.monedero_secreto_semilla), alConfirmado = {
        pedirPendiente = false
        abriendoSemilla = true
        trabajar {
            try {
                val b = s.semilla()
                alta = PasoAltaPc.Semilla(b.decodeToString().trim().split(Regex("\\s+")))
                b.fill(0)
            } finally {
                abriendoSemilla = false
            }
        }
    }, alCerrar = { pedirPendiente = false })
    // Lo pulsado tiene que notarse siempre, aunque tarde poco.
    if (abriendoSemilla) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            text = {
                Column {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(Res.string.monedero_abriendo), style = MaterialTheme.typography.bodyMedium)
                }
            },
            confirmButton = {},
        )
    }
    if (pedirBorrar) DialogoSecreto(servicios, stringResource(Res.string.monedero_secreto_borrar), alConfirmado = {
        pedirBorrar = false
        trabajar { s.borrar() }
    }, alCerrar = { pedirBorrar = false })
    if (nodoEditando) DialogoNodoPc(s.nodoPropio, alCerrar = { nodoEditando = false }) { n ->
        s.nodoPropio = n
        nodoEditando = false
        ambito.launch { s.cerrar(); s.abrir() }
    }
    // El fallo en su diálogo, como en Android: en la pantalla de tarjetas no tiene sitio fijo.
    fallo?.let { e ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { fallo = null },
            text = { Text(textoFallo(e)) },
            confirmButton = { TextButton(onClick = { fallo = null }) { Text(stringResource(Res.string.monedero_ok)) } },
        )
    }
}

/**
 * Una pantalla del monedero que se abre encima de otra (Recibir, Enviar, el
 * detalle de un movimiento, «Ver semilla»): en Android, `PantallaMonederoBase`,
 * a pantalla entera con el icono del monedero (O66 de docs/diseno-apariencia.md).
 * En el PC [PantallaPropia] ya es su propia ventana; en el iPhone se pinta donde
 * se la llama, así que va dentro de un diálogo a pantalla entera, hasta los
 * bordes (la zona segura la aparta [PantallaPropia] por dentro).
 */
@Composable
private fun PantallaMonederoEncima(
    titulo: String,
    resumen: String?,
    alCerrar: () -> Unit,
    contenido: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val pantalla: @Composable () -> Unit = {
        PantallaPropia(Res.drawable.ic_monedero, titulo, resumen, alCerrar, tamCirculo = 80.dp, tamIcono = 40.dp, alfa = 0.18f, contenido = contenido)
    }
    if (enTelefono) {
        Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) { pantalla() }
    } else {
        pantalla()
    }
}

/** Al encenderlo: qué es, en cuatro frases (§6). */
@Composable
private fun IntroMonederoPc(alEncender: () -> Unit) {
    TarjetaPropia(null) {
        for (r in listOf(Res.string.monedero_intro_1, Res.string.monedero_intro_2, Res.string.monedero_intro_3, Res.string.monedero_intro_4)) {
            Text("• " + stringResource(r), style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
        }
        Nota(Res.string.monedero_intro_red)
        Spacer(Modifier.height(10.dp))
        Button(onClick = alEncender, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_encender)) }
    }
}

/** Las 25 palabras en tres columnas, como en Android. */
@Composable
private fun RejillaSemillaPc(palabras: List<String>) {
    Column {
        palabras.chunked(3).forEachIndexed { fila, grupo ->
            Row(Modifier.fillMaxWidth()) {
                grupo.forEachIndexed { i, p ->
                    Text(
                        "${fila * 3 + i + 1}. $p",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.weight(1f).padding(vertical = 3.dp),
                    )
                }
                repeat(3 - grupo.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** La semilla, una vez, al crear (§3.2). */
@Composable
private fun PasoSemillaPc(palabras: List<String>, alApuntado: () -> Unit) {
    Text(stringResource(Res.string.monedero_semilla_aviso), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
    TarjetaPropia(null) { RejillaSemillaPc(palabras) }
    Spacer(Modifier.height(12.dp))
    Button(onClick = alApuntado, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_semilla_apuntada)) }
}

/** Tres palabras al azar antes de seguir (§3.2): sin esto el monedero no queda listo. */
@Composable
private fun ComprobarSemillaPc(palabras: List<String>, alVolver: () -> Unit, alBien: () -> Unit) {
    val indices = remember { palabras.indices.shuffled().take(3).sorted() }
    var escritas by remember { mutableStateOf(List(3) { "" }) }
    var mal by remember { mutableStateOf(false) }
    Text(stringResource(Res.string.monedero_comprobar_texto), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
    Spacer(Modifier.height(10.dp))
    indices.forEachIndexed { k, i ->
        OutlinedTextField(
            value = escritas[k], singleLine = true,
            onValueChange = { v -> escritas = escritas.toMutableList().also { it[k] = v.trim().lowercase() }; mal = false },
            label = { Text(stringResource(Res.string.monedero_palabra_n, i + 1)) },
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
    }
    if (mal) Nota(Res.string.monedero_comprobar_mal, MaterialTheme.colorScheme.error)
    Spacer(Modifier.height(8.dp))
    Button(
        onClick = { if (indices.withIndex().all { (k, i) -> escritas[k] == palabras[i].lowercase() }) alBien() else mal = true },
        modifier = Modifier.fillMaxWidth(),
    ) { Text(stringResource(Res.string.monedero_comprobar)) }
    TextButton(onClick = alVolver) { Text(stringResource(Res.string.monedero_volver_semilla)) }
}

@Composable
private fun RestaurarPc(alCancelar: () -> Unit, alRestaurar: (ByteArray, Long) -> Unit) {
    var texto by remember { mutableStateOf("") }
    var altura by remember { mutableStateOf("") }
    val palabras = texto.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    TarjetaPropia(null) {
        Text(stringResource(Res.string.monedero_restaurar_texto), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = texto, onValueChange = { texto = it },
            label = { Text(stringResource(Res.string.monedero_restaurar_palabras, palabras.size)) },
            minLines = 4, modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = altura, onValueChange = { altura = it.filter(Char::isDigit) },
            label = { Text(stringResource(Res.string.monedero_restaurar_altura)) },
            singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Button(
            enabled = palabras.size == 25,
            onClick = { alRestaurar(palabras.joinToString(" ").encodeToByteArray(), altura.toLongOrNull() ?: 0L); texto = "" },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.monedero_restaurar)) }
        TextButton(onClick = alCancelar) { Text(stringResource(Res.string.cancel)) }
    }
}

/** El monedero ya listo: saldo, «Interrumpido», historial y opciones, cada cosa en su tarjeta. */
@Composable
private fun PrincipalPc(
    vista: ServicioMonedero.Vista,
    interrumpido: ServicioMonedero.Interrumpido?,
    alOlvidarInterrumpido: () -> Unit,
    alRecibir: () -> Unit,
    alEnviar: () -> Unit,
    alSincronizar: () -> Unit,
    alSemilla: () -> Unit,
    alNodo: () -> Unit,
    alApagar: () -> Unit,
    alBorrar: () -> Unit,
    alMovimiento: (MovimientoMonero) -> Unit,
) {
    TarjetaPropia(null) {
        val saldo = vista.saldo
        Text(
            if (saldo != null) "${formatoXmrPc(saldo.total)} XMR" else "…",
            style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        if (saldo != null && saldo.desbloqueado != saldo.total) {
            Text(
                stringResource(Res.string.monedero_bloqueado, formatoXmrPc(saldo.total - saldo.desbloqueado)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
            )
        }
        Text(
            stringResource(Res.string.monedero_red),
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary,
            modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        when {
            vista.sincronizando -> {
                // El contador solo si queda algo que contar: en una vuelta normal son
                // un par de bloques y el número no diría nada.
                if (vista.punta > 0 && vista.punta - vista.altura > BLOQUES_PARA_CONTADOR_PC && vista.punta > vista.desde) {
                    LinearProgressIndicator(
                        progress = { ((vista.altura - vista.desde).toFloat() / (vista.punta - vista.desde)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(Res.string.monedero_sincronizando_bloques, numeroPc(vista.altura), numeroPc(vista.punta)), style = MaterialTheme.typography.bodySmall)
                } else {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(stringResource(Res.string.monedero_sincronizando), style = MaterialTheme.typography.bodySmall)
                }
            }
            vista.error != null -> Text(
                stringResource(
                    if (vista.error == ServicioMonedero.Fallo.SIN_RED || vista.error == ServicioMonedero.Fallo.SIN_TOR) Res.string.monedero_estado_sin_red else Res.string.monedero_estado_fallo,
                    if (vista.ultimaSincronizacion > 0) fecha(vista.ultimaSincronizacion) else "—",
                ),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error,
            )
            vista.ultimaSincronizacion > 0 -> Text(
                stringResource(Res.string.monedero_al_dia, fecha(vista.ultimaSincronizacion)),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = alRecibir, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.monedero_recibir)) }
            Button(onClick = alEnviar, enabled = vista.alDia, modifier = Modifier.weight(1f)) { Text(stringResource(Res.string.monedero_enviar)) }
        }
        if (!vista.alDia) Nota(Res.string.monedero_enviar_espera)
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            TextButton(onClick = alSincronizar, enabled = !vista.sincronizando) { Text(stringResource(Res.string.monedero_sincronizar)) }
        }
    }
    interrumpido?.let { i ->
        Spacer(Modifier.height(12.dp))
        TarjetaPropia(stringResource(Res.string.monedero_interrumpido_titulo)) {
            Text(
                stringResource(
                    when (i.salio) {
                        true -> Res.string.monedero_interrumpido_salio
                        false -> Res.string.monedero_interrumpido_no_salio
                        null -> Res.string.monedero_interrumpido_no_se_sabe
                    },
                    formatoXmrPc(i.importe),
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(onClick = alOlvidarInterrumpido) { Text(stringResource(Res.string.monedero_ok)) }
        }
    }
    Spacer(Modifier.height(12.dp))
    TarjetaPropia(stringResource(Res.string.monedero_historial)) {
        if (vista.historial.isEmpty()) Nota(Res.string.monedero_historial_vacio)
        for ((n, m) in vista.historial.withIndex()) {
            if (n > 0) HorizontalDivider(Modifier.padding(vertical = 6.dp))
            FilaMovimientoPc(m) { alMovimiento(m) }
        }
    }
    Spacer(Modifier.height(12.dp))
    TarjetaPropia(stringResource(Res.string.monedero_opciones)) {
        FilaOpcionPc(stringResource(Res.string.monedero_ver_semilla), onClick = alSemilla)
        HorizontalDivider()
        FilaOpcionPc(stringResource(Res.string.monedero_nodo), onClick = alNodo)
        HorizontalDivider()
        FilaOpcionPc(stringResource(Res.string.monedero_apagar), onClick = alApagar)
        HorizontalDivider()
        FilaOpcionPc(stringResource(Res.string.monedero_borrar), MaterialTheme.colorScheme.error, alBorrar)
    }
}

@Composable
private fun FilaOpcionPc(texto: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface, onClick: () -> Unit) {
    Text(
        texto, style = MaterialTheme.typography.bodyMedium, color = color,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 14.dp),
    )
}

@Composable
private fun FilaMovimientoPc(m: MovimientoMonero, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(if (m.entra) Res.string.monedero_mov_entra else Res.string.monedero_mov_sale), style = MaterialTheme.typography.bodyMedium)
            Text(
                when {
                    m.fallida -> stringResource(Res.string.monedero_mov_fallida)
                    m.pendiente -> stringResource(Res.string.monedero_mov_pendiente)
                    else -> stringResource(Res.string.monedero_mov_confirmaciones, m.confirmaciones.coerceAtMost(999))
                } + (if (m.fecha > 0) " · " + fecha(m.fecha) else ""),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            (if (m.entra) "+" else "−") + formatoXmrPc(m.importe),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold,
            color = if (m.entra) colorVerificado else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** El estado de un movimiento en palabras: el mismo en el detalle y en la burbuja. */
@Composable
private fun textoEstadoPc(entra: Boolean, pendiente: Boolean, fallida: Boolean, confirmaciones: Long): String = when {
    fallida -> stringResource(Res.string.monedero_estado_fallido)
    pendiente -> stringResource(Res.string.monedero_estado_pendiente)
    confirmaciones < MovimientoMonero.CONFIRMACIONES_DISPONIBLE ->
        stringResource(Res.string.monedero_estado_n_de_10, confirmaciones.toInt())
    entra -> stringResource(Res.string.monedero_estado_disponible)
    else -> stringResource(Res.string.monedero_estado_confirmado)
}

@Composable
private fun DatoPc(etiqueta: String, valor: String, mono: Boolean = false, copiar: Boolean = false) {
    val portapapeles = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        if (etiqueta.isNotEmpty()) Text(etiqueta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer {
            Text(valor, style = if (mono) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyMedium, fontFamily = if (mono) FontFamily.Monospace else null)
        }
        if (copiar) TextButton(onClick = { portapapeles.setText(AnnotatedString(valor)) }) { Text(stringResource(Res.string.monedero_copiar)) }
    }
}

/**
 * El detalle de un movimiento (§19.3), como en Android: todo lo que wallet2
 * sabe de él, la clave de la transacción a petición y una nota guardada en el
 * fichero del monedero.
 */
@Composable
private fun DetalleMovimientoPc(s: ServicioMonedero, m: MovimientoMonero, vista: ServicioMonedero.Vista, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var nota by remember(m.txid) { mutableStateOf(m.nota) }
    var guardada by remember { mutableStateOf(false) }
    var clave by remember { mutableStateOf<String?>(null) }
    var sinClave by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    // Pantalla entera como en Android (O66): el sentido de título, el importe debajo y tres tarjetas.
    PantallaMonederoEncima(
        stringResource(if (m.entra) Res.string.monedero_mov_entra else Res.string.monedero_mov_sale),
        (if (m.entra) "+" else "−") + formatoXmrPc(m.importe) + " XMR",
        alCerrar = alCerrar,
    ) {
        TarjetaPropia(null) {
            DatoPc(stringResource(Res.string.monedero_detalle_estado), textoEstadoPc(m.entra, m.pendiente, m.fallida, m.confirmaciones) +
                (if (!m.pendiente && !m.fallida && m.confirmaciones >= MovimientoMonero.CONFIRMACIONES_DISPONIBLE) " · " + stringResource(Res.string.monedero_mov_confirmaciones, m.confirmaciones.coerceAtMost(999)) else ""))
            DatoPc(stringResource(Res.string.monedero_detalle_importe), formatoXmrPc(m.importe) + " XMR")
            if (!m.entra) DatoPc(stringResource(Res.string.monedero_detalle_comision), formatoXmrPc(m.comision) + " XMR")
            if (m.fecha > 0) DatoPc(stringResource(Res.string.monedero_detalle_fecha), fecha(m.fecha))
            DatoPc(stringResource(Res.string.monedero_detalle_altura), if (m.altura > 0) numeroPc(m.altura) else "—")
            if (m.entra) {
                val sub = vista.subdirecciones.firstOrNull { it.indice == m.subdireccion }
                val nombre = when {
                    m.subdireccion == 0 -> stringResource(Res.string.monedero_detalle_principal)
                    sub != null -> sub.etiqueta.ifBlank { stringResource(Res.string.monedero_sin_etiqueta) }
                    else -> "#${m.subdireccion}"
                }
                DatoPc(stringResource(Res.string.monedero_detalle_recibido_en), nombre + (sub?.let { "\n" + it.direccion } ?: ""), mono = sub != null)
            } else if (m.destino.isBlank()) {
                DatoPc(stringResource(Res.string.monedero_detalle_destino), stringResource(Res.string.monedero_detalle_destino_desconocido))
            } else {
                DatoPc(stringResource(Res.string.monedero_detalle_destino), m.destino.replace(' ', '\n'), mono = true, copiar = true)
            }
            DatoPc(stringResource(Res.string.monedero_detalle_txid), m.txid, mono = true, copiar = true)
        }
        if (!m.entra) {
            Spacer(Modifier.height(12.dp))
            TarjetaPropia(stringResource(Res.string.monedero_detalle_clave)) {
                Nota(Res.string.monedero_detalle_clave_texto)
                val k = clave
                when {
                    k != null -> DatoPc("", k, mono = true, copiar = true)
                    sinClave -> Text(stringResource(Res.string.monedero_detalle_clave_no), style = MaterialTheme.typography.bodySmall)
                    else -> TextButton(onClick = {
                        ambito.launch {
                            runCatching { s.claveTx(m.txid) }
                                .onSuccess { if (it == null) sinClave = true else clave = it }
                                .onFailure { fallo = it }
                        }
                    }) { Text(stringResource(Res.string.monedero_detalle_clave_ver)) }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        TarjetaPropia(stringResource(Res.string.monedero_detalle_nota)) {
            OutlinedTextField(
                value = nota, onValueChange = { nota = it.take(ServicioMonedero.MAX_NOTA); guardada = false },
                minLines = 2, modifier = Modifier.fillMaxWidth(),
            )
            Nota(Res.string.monedero_detalle_nota_texto)
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    enabled = nota.trim() != m.nota,
                    onClick = { ambito.launch { runCatching { s.ponerNota(m.txid, nota) }.onSuccess { guardada = true }.onFailure { fallo = it } } },
                ) { Text(stringResource(Res.string.monedero_guardar)) }
                if (guardada) Text(stringResource(Res.string.monedero_detalle_nota_guardada), style = MaterialTheme.typography.bodySmall, color = colorVerificado)
            }
        }
        fallo?.let { Text(textoFallo(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

@Composable
private fun DialogoNodoPc(actual: String?, alCerrar: () -> Unit, alGuardar: (String?) -> Unit) {
    var texto by remember { mutableStateOf(actual ?: "") }
    val valido = texto.isBlank() || Regex("^[a-z2-7]{56}\\.onion:\\d{1,5}$").matches(texto.trim())
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.monedero_nodo)) },
        text = {
            Column {
                Nota(Res.string.monedero_nodo_texto)
                OutlinedTextField(value = texto, onValueChange = { texto = it.trim().lowercase() }, singleLine = true, isError = !valido,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace))
            }
        },
        confirmButton = { TextButton(enabled = valido, onClick = { alGuardar(texto.ifBlank { null }) }) { Text(stringResource(Res.string.monedero_guardar)) } },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

// ---------------- recibir ----------------

/** Recibir: una dirección nueva y, debajo, las ya creadas, que no se pierden al salir. */
@Composable
private fun DialogoRecibirPc(s: ServicioMonedero, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    val portapapeles = LocalClipboardManager.current
    val vista by s.vista.collectAsState()
    var etiqueta by remember { mutableStateOf("") }
    var viendo by remember { mutableStateOf<String?>(null) }
    var creando by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    // Pantalla entera como en Android (O66): el QR de la dirección vista, o la tarjeta de crear y la lista.
    PantallaMonederoEncima(stringResource(Res.string.monedero_recibir), stringResource(Res.string.monedero_recibir_texto), alCerrar = alCerrar) {
        val d = viendo
        if (d != null) {
            val sub = vista.subdirecciones.firstOrNull { it.direccion == d }
            val recibido = sub?.let { vista.recibidoEn(it.indice) } ?: 0L
            sub?.etiqueta?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                Spacer(Modifier.height(6.dp))
            }
            CodigoQr("monero:$d")
            Spacer(Modifier.height(8.dp))
            Text(d, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = { portapapeles.setText(AnnotatedString(d)) }) { Text(stringResource(Res.string.monedero_copiar)) }
            if (recibido > 0) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.monedero_recibido, formatoXmrPc(recibido)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(stringResource(Res.string.monedero_reusar_aviso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = { viendo = null }) { Text(stringResource(Res.string.monedero_volver_lista)) }
        } else {
            TarjetaPropia(null) {
                OutlinedTextField(
                    value = etiqueta, onValueChange = { etiqueta = it.take(40) }, singleLine = true,
                    label = { Text(stringResource(Res.string.monedero_etiqueta)) }, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = !creando,
                    onClick = {
                        creando = true
                        ambito.launch {
                            runCatching { s.subdireccionNueva(etiqueta.trim()) }.onSuccess { viendo = it; etiqueta = "" }.onFailure { fallo = it }
                            creando = false
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(if (creando) Res.string.monedero_calculando else Res.string.monedero_direccion_nueva))
                }
            }
            Spacer(Modifier.height(12.dp))
            TarjetaPropia(stringResource(Res.string.monedero_direcciones)) {
                if (vista.subdirecciones.isEmpty()) Nota(Res.string.monedero_direcciones_vacio)
                for ((n, a) in vista.subdirecciones.asReversed().withIndex()) {
                    if (n > 0) HorizontalDivider()
                    val recibido = vista.recibidoEn(a.indice)
                    Column(Modifier.fillMaxWidth().clickable { viendo = a.direccion }.padding(vertical = 8.dp)) {
                        Text(a.etiqueta.ifBlank { stringResource(Res.string.monedero_sin_etiqueta) }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(a.direccion.take(10) + "…" + a.direccion.takeLast(8), style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                        Text(
                            if (recibido > 0) stringResource(Res.string.monedero_recibido, formatoXmrPc(recibido)) else stringResource(Res.string.monedero_sin_recibir),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
        fallo?.let { Text(textoFallo(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }
}

// ---------------- enviar ----------------

/** «Rápida» (§19.1): la prioridad 3 de wallet2 (×16 la tarifa de «Barata»), como en Android. */
internal const val PRIORIDAD_RAPIDA_PC = 3

/** Un contacto del chat que dio una subdirección para este pago (§6.1). */
internal class DestinoContactoPc(val peerId: String, val nombre: String, val id: ByteArray, val direccion: String)

private sealed interface PasoEnvioPc {
    data object Editando : PasoEnvioPc
    data object Preparando : PasoEnvioPc
    data class Revisar(val direccion: String, val importe: Long, val comision: Long) : PasoEnvioPc
    data object Enviando : PasoEnvioPc
    data class Hecho(val txid: String) : PasoEnvioPc
}

/**
 * Enviar (§6): dirección (pegar o QR) o la de un contacto, importe y
 * prioridad; una revisión con la dirección **entera**, el importe y la
 * comisión; y el secreto (la frase en el PC, el PIN en el teléfono). Un solo
 * envío en vuelo.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DialogoEnviarPc(servicios: ServiciosEscritorio, s: ServicioMonedero, destino: DestinoContactoPc?, alCerrar: () -> Unit) {
    val ambito = rememberCoroutineScope()
    var direccion by remember { mutableStateOf(destino?.direccion ?: "") }
    var importeTexto by remember { mutableStateOf("") }
    var prioridad by remember { mutableStateOf(0) }
    var paso by remember { mutableStateOf<PasoEnvioPc>(PasoEnvioPc.Editando) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var escaneando by remember { mutableStateOf(false) }
    var pidiendoSecreto by remember { mutableStateOf(false) }
    val importe = leerXmrPc(importeTexto)
    val vista by s.vista.collectAsState()
    val saldo = vista.saldo
    val excede = importe != null && saldo != null && importe > saldo.desbloqueado

    // Pantalla entera como en Android (O66). Mientras sale el dinero no se cierra (ni con «Cerrar» ni con Esc).
    PantallaMonederoEncima(
        stringResource(Res.string.monedero_enviar),
        destino?.let { stringResource(Res.string.monedero_enviar_a, it.nombre) },
        alCerrar = { if (paso != PasoEnvioPc.Enviando) alCerrar() },
    ) {
        when (val p = paso) {
            PasoEnvioPc.Editando, PasoEnvioPc.Preparando -> {
                if (saldo != null) {
                    TarjetaPropia(null) {
                        Text(stringResource(Res.string.monedero_disponible, formatoXmrPc(saldo.desbloqueado)), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        if (saldo.desbloqueado != saldo.total) {
                            Text(stringResource(Res.string.monedero_bloqueado, formatoXmrPc(saldo.total - saldo.desbloqueado)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                if (destino == null) {
                    OutlinedTextField(
                        value = direccion, onValueChange = { direccion = it.trim() },
                        label = { Text(stringResource(Res.string.monedero_direccion)) }, minLines = 2,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    TextButton(onClick = { escaneando = true }) { Text(stringResource(Res.string.monedero_escanear)) }
                } else {
                    // La dirección de un contacto no se ofrece para copiar: es para este pago.
                    Nota(Res.string.monedero_direccion_contacto)
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = importeTexto, onValueChange = { importeTexto = it.filter { c -> c.isDigit() || c == '.' || c == ',' } },
                    label = { Text(stringResource(Res.string.monedero_importe)) }, singleLine = true,
                    // `monedero_unidad` de Android: «XMR» en los cuatro idiomas.
                    suffix = { Text("XMR") }, isError = (importeTexto.isNotEmpty() && importe == null) || excede,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), modifier = Modifier.fillMaxWidth(),
                )
                if (excede) Text(stringResource(Res.string.monedero_mas_de_lo_disponible), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(6.dp))
                Text(stringResource(Res.string.monedero_prioridad), style = MaterialTheme.typography.bodySmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for ((v, r) in listOf(0 to Res.string.monedero_prioridad_normal, PRIORIDAD_RAPIDA_PC to Res.string.monedero_prioridad_alta, 1 to Res.string.monedero_prioridad_baja)) {
                        FilterChip(selected = prioridad == v, onClick = { prioridad = v }, label = { Text(stringResource(r)) })
                    }
                }
                Spacer(Modifier.height(10.dp))
                Button(
                    enabled = p == PasoEnvioPc.Editando && importe != null && !excede && direccion.length >= 95,
                    onClick = {
                        val i = importe ?: return@Button
                        paso = PasoEnvioPc.Preparando
                        ambito.launch {
                            runCatching { s.preparar(direccion, i, prioridad) }
                                .onSuccess { c -> paso = PasoEnvioPc.Revisar(direccion, i, c) }
                                .onFailure { fallo = it; paso = PasoEnvioPc.Editando }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(if (p == PasoEnvioPc.Preparando) Res.string.monedero_calculando else Res.string.monedero_revisar)) }
            }
            is PasoEnvioPc.Revisar -> {
                TarjetaPropia(stringResource(Res.string.monedero_revision)) {
                    Text(stringResource(Res.string.monedero_revision_a), style = MaterialTheme.typography.labelMedium)
                    if (destino != null) Text(destino.nombre, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text(p.direccion, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.monedero_revision_importe, formatoXmrPc(p.importe)), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(Res.string.monedero_revision_comision, formatoXmrPc(p.comision)), style = MaterialTheme.typography.bodyMedium)
                    Text(stringResource(Res.string.monedero_revision_total, formatoXmrPc(p.importe + p.comision)), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Button(onClick = { pidiendoSecreto = true }, enabled = !pidiendoSecreto, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_enviar_ya)) }
                TextButton(onClick = { paso = PasoEnvioPc.Editando }) { Text(stringResource(Res.string.monedero_corregir)) }
            }
            PasoEnvioPc.Enviando -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(stringResource(Res.string.monedero_enviando), style = MaterialTheme.typography.bodyMedium)
            }
            is PasoEnvioPc.Hecho -> {
                Text(stringResource(Res.string.monedero_enviado), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                Text(p.txid, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
                Spacer(Modifier.height(10.dp))
                Button(onClick = alCerrar, modifier = Modifier.fillMaxWidth()) { Text(stringResource(Res.string.monedero_listo)) }
            }
        }
        fallo?.let { Text(textoFallo(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
    }

    val revisar = paso as? PasoEnvioPc.Revisar
    if (pidiendoSecreto && revisar != null) {
        DialogoSecreto(servicios, stringResource(Res.string.monedero_secreto_enviar), alConfirmado = {
            pidiendoSecreto = false
            paso = PasoEnvioPc.Enviando
            ambito.launch {
                runCatching {
                    if (destino != null) s.pagarAContacto(destino.peerId, destino.id, revisar.direccion, revisar.importe)
                    else s.confirmar(revisar.direccion, revisar.importe)
                }.onSuccess { paso = PasoEnvioPc.Hecho(it.txid) }.onFailure { fallo = it; paso = PasoEnvioPc.Editando }
            }
        }, alCerrar = { pidiendoSecreto = false })
    }
    if (escaneando) {
        // Escanear es su propia pantalla, como `ScanQrScreen` en el Enviar de
        // Android (MonederoUi.kt) y como al añadir un contacto (O44, O88). Lo
        // leído solo rellena los campos: se revisa y se confirma como siempre.
        PantallaEscanearQr(
            titulo = stringResource(Res.string.monedero_escanear),
            pista = stringResource(Res.string.scan_hint),
            alCancelar = { escaneando = false },
        ) { t ->
            val (d, i) = leerQrMoneroPc(t)
            direccion = d
            if (i != null) importeTexto = formatoXmrPc(i)
            escaneando = false
        }
    }
}

// ---------------- enviar a un contacto del chat ----------------

/**
 * «Enviar Monero» desde un chat (§6.1): abre el monedero, pide la dirección y
 * espera a que el teléfono o el PC del contacto conteste solo; después,
 * [DialogoEnviarPc] con ese destino fijado. Si el suyo está apagado, se dice.
 */
@Composable
internal fun DialogoEnviarMoneroAContacto(servicios: ServiciosEscritorio, peerId: String, nombre: String, alCerrar: () -> Unit) {
    val s = servicios.monedero ?: return alCerrar()
    val vista by s.vista.collectAsState()
    var destino by remember { mutableStateOf<DestinoContactoPc?>(null) }
    var noDisponible by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var id by remember { mutableStateOf<ByteArray?>(null) }

    DisposableEffect(Unit) {
        s.abrir()
        onDispose { s.cerrarDespues() }
    }
    LaunchedEffect(Unit) { runCatching { s.pedirDireccion(peerId) }.onSuccess { id = it }.onFailure { fallo = it } }
    LaunchedEffect(id) {
        val pedido = id ?: return@LaunchedEffect
        launch { s.noDisponibles.collect { (p, i) -> if (p == peerId && i.contentEquals(pedido)) noDisponible = true } }
        s.direcciones.collect { d -> if (d.peerId == peerId && d.id.contentEquals(pedido)) destino = DestinoContactoPc(peerId, nombre, d.id, d.direccion) }
    }

    val d = destino
    if (d != null && vista.alDia) return DialogoEnviarPc(servicios, s, d, alCerrar)
    // La espera, en la misma pantalla entera que Enviar (Android `EnviarMoneroAContacto`): no salta de un diálogo a una pantalla.
    PantallaMonederoEncima(stringResource(Res.string.monedero_enviar), stringResource(Res.string.monedero_enviar_a, nombre), alCerrar = alCerrar) {
        when {
            fallo != null -> Text(textoFallo(fallo!!), color = MaterialTheme.colorScheme.error)
            noDisponible -> Text(stringResource(Res.string.monedero_contacto_apagado, nombre), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            else -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Text(
                    if (d == null) stringResource(Res.string.monedero_esperando_contacto, nombre) else stringResource(Res.string.monedero_sincronizando),
                    style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                )
            }
        }
    }
}

// ---------------- la burbuja del chat ----------------

/**
 * Un pago en el chat (§6.1): el importe, el sentido, el estado y el txid
 * abreviado. El estado es el que sabe el propio monedero de su última
 * sincronización (§19.2): sin explorador y sin red desde el chat.
 */
@Composable
internal fun BurbujaPagoPc(pago: PagoPayload.Enviado, mio: Boolean, monedero: ServicioMonedero?) {
    val estados = monedero?.estados?.collectAsState()?.value
    val txid = remember(pago) { pago.txidHex() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconoPc(Res.drawable.ic_monedero, "", tamano = 26.dp, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(10.dp))
        Column {
            Text("${formatoXmrPc(pago.importe)} XMR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(if (mio) Res.string.monedero_burbuja_enviado else Res.string.monedero_burbuja_recibido), style = MaterialTheme.typography.bodySmall)
            if (estados != null) {
                val e = estados[txid]
                Text(
                    if (e == null) stringResource(Res.string.monedero_estado_sin_ver) else textoEstadoPc(!mio, e.pendiente, e.fallida, e.confirmaciones),
                    style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold,
                )
            }
            Text(txid.take(16) + "…", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
        }
    }
}
