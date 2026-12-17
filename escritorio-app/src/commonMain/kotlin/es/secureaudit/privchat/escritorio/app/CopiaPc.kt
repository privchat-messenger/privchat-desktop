package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.comun.abrirLectura
import es.secureaudit.p2pmsg.comun.leerHasta
import es.secureaudit.p2pmsg.storage.Copia
import es.secureaudit.p2pmsg.storage.Frase
import es.secureaudit.p2pmsg.storage.Mudanza
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.p2pmsg.storage.SelladoPassphrase
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.RestauracionUi
import es.secureaudit.privchat.copia.AjustesCopia
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.Completar
import es.secureaudit.privchat.copia.Restaurador
import es.secureaudit.privchat.copia.ResultadoCopia
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.abrirAlmacenCifrado
import es.secureaudit.privchat.escritorio.app.recursos.*
import org.jetbrains.compose.resources.DrawableResource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * La copia de seguridad periodica en el escritorio y el iPhone
 * (docs/diseno-copia-periodica.md §8): la tarjeta de «Mi identidad» con sus
 * gestos, «Restaurar de una copia» en la entrada, la tarjeta de restauracion
 * en la lista y el aviso de cuarentena en la conversacion. En el PC el
 * secreto que protege configurarla es la frase de desbloqueo; en el iPhone,
 * el PIN (§3.1).
 */

private fun tamanoCopia(bytes: Long): String = when {
    // Sin String.format, que no existe en el iPhone (Kotlin/Native): una cifra decimal a mano.
    bytes >= 1L shl 30 -> (bytes * 10 / (1L shl 30)).let { "${it / 10}.${it % 10} GB" }
    bytes >= 1L shl 20 -> "${bytes shr 20} MB"
    bytes >= 1L shl 10 -> "${bytes shr 10} KB"
    else -> "$bytes B"
}

private fun fechaCopia(segundos: Long): String = formatearDia(diaDe(segundos.toDouble()))

private val TOPES_FICHERO = listOf(10L shl 20, 25L shl 20, 100L shl 20, 0L)
private val TOPES_TOTAL = listOf(256L shl 20, 1L shl 30, 4L shl 30, 0L)

@Composable
private fun topeTexto(bytes: Long): String = if (bytes == 0L) stringResource(Res.string.copia_sin_tope) else tamanoCopia(bytes)

@Composable
private fun describir(r: ResultadoCopia, carpeta: String): String = when (r) {
    is ResultadoCopia.Hecha -> stringResource(Res.string.copia_hecha, tamanoCopia(r.bytes), carpeta) +
        if (r.excluidos > 0) " " + stringResource(Res.string.copia_hecha_excluidos, r.excluidos, tamanoCopia(r.bytesExcluidos)) else ""
    ResultadoCopia.SinCambios -> stringResource(Res.string.copia_sin_cambios)
    ResultadoCopia.CarpetaAusente -> stringResource(Res.string.copia_carpeta_ausente)
    ResultadoCopia.SinDireccionAun -> stringResource(Res.string.copia_sin_direccion)
    ResultadoCopia.NoConfigurada -> stringResource(Res.string.copia_no_configurada)
    // Ni `message` ni `toString()`: están en español o en el inglés de la JVM
    // (§4.125). Lo conocido, con su frase; lo demás, con el nombre de la clase.
    is ResultadoCopia.Fallo -> stringResource(Res.string.copia_fallo, traductorDeErrores()(r.error) ?: nombreDeError(r.error))
}

@Composable
private fun errorDeFrase(e: Throwable?): String {
    // Por el tipo de la excepción (Errores.kt), nunca por su mensaje (§4.125).
    val conocido = e?.let { traductorDeErrores()(it) }
    return conocido ?: stringResource(Res.string.copia_fallo, e?.let { nombreDeError(it) } ?: "")
}

/**
 * Pide el secreto que protege la copia: la frase de desbloqueo en un PC, el
 * PIN en el iPhone. [alConfirmado] solo si es el bueno.
 */
@Composable
internal fun DialogoSecreto(servicios: ServiciosEscritorio, mensaje: String, alConfirmado: () -> Unit, alCerrar: () -> Unit) {
    if (servicios.conDispositivo) {
        DialogoConfirmarPin(servicios, mensaje, alConfirmado, alCerrar)
        return
    }
    var frase by remember { mutableStateOf("") }
    var trabajando by remember { mutableStateOf(false) }
    var incorrecta by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) alCerrar() },
        title = { Text(stringResource(Res.string.entrada_abrir_titulo)) },
        text = {
            Column {
                Text(mensaje, style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = frase, onValueChange = { frase = it; incorrecta = false }, singleLine = true,
                    label = { Text(stringResource(Res.string.entrada_campo_frase)) },
                    visualTransformation = PasswordVisualTransformation(), enabled = !trabajando,
                    isError = incorrecta,
                )
                if (incorrecta) Text(mensajeDeAlmacen(es.secureaudit.privchat.escritorio.ErrorDeAlmacen.FraseIncorrecta()), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && frase.isNotBlank(), onClick = {
                trabajando = true
                ambito.launch {
                    val ok = withContext(Dispatchers.Default) { val c = frase.toCharArray(); try { servicios.comprobarFrase(c) } finally { c.fill(' ') } }
                    trabajando = false
                    if (ok) alConfirmado() else incorrecta = true
                }
            }) { Text(stringResource(Res.string.chat_save)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

// ---------------- La tarjeta de «Mi identidad» ----------------

@Composable
fun TarjetaCopiaPc(
    servicios: ServiciosEscritorio,
    /** (Teléfono, sin PIN) «Poner un PIN», como el botón de Android: lleva a donde se pone. */
    alPonerPin: (() -> Unit)? = null,
    /** En Mi perfil, el título como las demás tarjetas de allí, con este icono (17-11). */
    icono: DrawableResource? = null,
    alMensaje: (String) -> Unit,
) {
    val ambito = rememberCoroutineScope()
    var version by remember { mutableStateOf(0) }
    val ajustes = servicios.copia.ajustes
    val configurada = remember(version) { ajustes.configurada && ajustes.carpeta != null }
    // Restaurada: la frase es la misma (la mitad publica viajo); falta la carpeta, que es de este aparato.
    val faltaCarpeta = remember(version) { ajustes.configurada && ajustes.carpeta == null }
    val tituloCarpeta = stringResource(Res.string.copia_carpeta_elegir)
    var configurando by remember { mutableStateOf(false) }
    var probando by remember { mutableStateOf(false) }
    var triturando by remember { mutableStateOf(false) }
    var cambiando by remember { mutableStateOf(false) }
    var completando by remember { mutableStateOf(false) }
    var preguntarAnteriores by remember { mutableStateOf(false) }
    var trabajando by remember { mutableStateOf(false) }
    val carpeta = remember(version) { ajustes.carpetaNombre ?: "" }
    val puedeConfigurar = !servicios.conDispositivo || remember(version) { runCatching { servicios.pinActivo() }.getOrDefault(false) }

    // El título de `TarjetaCopia` en Android (fase 1 de docs/diseno-apariencia.md).
    if (icono != null) {
        EtiquetaSeccion(stringResource(Res.string.copia_titulo), icono)
        Spacer(Modifier.height(6.dp))
    } else {
        TituloTarjeta(stringResource(Res.string.copia_titulo))
    }
    if (faltaCarpeta) {
        Text(stringResource(Res.string.copia_falta_carpeta, ajustes.publica?.huella() ?: ""), style = MaterialTheme.typography.bodySmall)
        TextButton(onClick = {
            Ficheros.elegirCarpeta(tituloCarpeta) { testigo, nombre ->
                if (testigo != null) ambito.launch {
                    withContext(Dispatchers.IO) { ajustes.carpeta = testigo; ajustes.carpetaNombre = nombre ?: testigo }
                    version++
                }
            }
        }) { Text(stringResource(Res.string.copia_carpeta_elegir)) }
        TextButton(onClick = { configurando = true }) { Text(stringResource(Res.string.copia_frase_nueva)) }
    } else if (!configurada) {
        Text(stringResource(Res.string.copia_no_configurada), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(Res.string.copia_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (puedeConfigurar) {
            TextButton(onClick = { configurando = true }) { Text(stringResource(Res.string.copia_configurar)) }
        } else {
            Text(stringResource(Res.string.copia_necesita_pin), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (alPonerPin != null) TextButton(onClick = alPonerPin) { Text(stringResource(Res.string.mudanza_poner_pin)) }
        }
    } else {
        val ultima = remember(version) { ajustes.ultimaCopia }
        if (ultima > 0) {
            Text(stringResource(Res.string.copia_ultima, formatearDiaYHora(ultima.toDouble()), tamanoCopia(ajustes.ultimaCopiaBytes), carpeta), style = MaterialTheme.typography.bodySmall)
        } else {
            Text(stringResource(Res.string.copia_ninguna_aun, carpeta), style = MaterialTheme.typography.bodySmall)
        }
        val frecuencia = stringResource(if (ajustes.frecuenciaHoras >= 168) Res.string.copia_frecuencia_semanal else Res.string.copia_frecuencia_diaria).lowercase()
        Text(stringResource(Res.string.copia_siguiente, frecuencia, ajustes.conservar), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val fallo = remember(version) { ajustes.falloDesde }
        if (fallo > 0) Text(stringResource(Res.string.copia_sin_carpeta_desde, carpeta, fechaCopia(fallo)), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        val error = remember(version) { ajustes.ultimoError }
        if (error != null && fallo == 0L) Text(stringResource(Res.string.copia_ultimo_error, error), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        if (remember(version) { servicios.copia.sugerirProbar() }) {
            Text(stringResource(Res.string.copia_probar_sugerir), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (trabajando) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(Res.string.copia_haciendo), style = MaterialTheme.typography.labelSmall)
            }
        } else {
            var resultado by remember { mutableStateOf<ResultadoCopia?>(null) }
            resultado?.let { r -> alMensaje(describir(r, carpeta)); resultado = null }
            androidx.compose.foundation.layout.FlowRow {
                TextButton(onClick = {
                    trabajando = true
                    ambito.launch {
                        val r = withContext(Dispatchers.IO) { servicios.copiaSiToca(forzar = true) ?: ResultadoCopia.NoConfigurada }
                        trabajando = false
                        version++
                        resultado = r
                    }
                }) { Text(stringResource(Res.string.copia_hacer_ahora)) }
                TextButton(onClick = { probando = true }, enabled = ultima > 0) { Text(stringResource(Res.string.copia_probar)) }
                TextButton(onClick = { cambiando = true }) { Text(stringResource(Res.string.copia_cambiar)) }
                TextButton(onClick = { triturando = true }, enabled = ultima > 0) { Text(stringResource(Res.string.copia_triturar)) }
                TextButton(onClick = { completando = true }) { Text(stringResource(Res.string.copia_completar)) }
            }
        }
        if (servicios.conDispositivo) {
            Text(stringResource(Res.string.copia_panico_nota), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val anteriores = remember(version) { ajustes.indiceAnterior.size }
        if (anteriores > 0) Text(stringResource(Res.string.copia_anteriores_quedan, anteriores), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    if (configurando) DialogoConfigurarCopia(servicios, alCerrar = {
        configurando = false
        version++
        if (servicios.copia.ajustes.indiceAnterior.isNotEmpty()) preguntarAnteriores = true
    }, alMensaje = alMensaje)
    if (preguntarAnteriores) DialogoTriturarAnteriores(servicios, alCerrar = { preguntarAnteriores = false; version++ }, alMensaje = alMensaje)
    if (probando) DialogoProbarCopia(servicios, alCerrar = { probando = false; version++ }, alMensaje = alMensaje)
    if (triturando) {
        DialogoSecreto(
            servicios, stringResource(Res.string.copia_triturar_cuerpo, ajustes.indice.size, carpeta),
            alConfirmado = {
                triturando = false
                ambito.launch {
                    val n = withContext(Dispatchers.IO) { servicios.destinoCopia()?.let { servicios.copia.triturarCopias(it) } ?: 0 }
                    version++
                    alMensaje("$n")
                }
            },
            alCerrar = { triturando = false },
        )
    }
    if (cambiando) DialogoCambiarCopia(servicios, alCerrar = { cambiando = false; version++ }, alCambiarFrase = { cambiando = false; configurando = true })
    if (completando) DialogoCompletarCopia(servicios, alCerrar = { completando = false; version++ }, alMensaje = alMensaje)
}

@Composable
private fun OpcionesCopiaPc(
    frecuencia: Int, conservar: Int, topeFichero: Long, topeTotal: Long,
    alFrecuencia: (Int) -> Unit, alConservar: (Int) -> Unit, alTopeFichero: (Long) -> Unit, alTopeTotal: (Long) -> Unit,
) {
    Text(stringResource(Res.string.copia_adjuntos_tope, topeTexto(topeFichero), topeTexto(topeTotal)), style = MaterialTheme.typography.bodySmall)
    androidx.compose.foundation.layout.FlowRow {
        for (t in TOPES_FICHERO) FilterChip(selected = topeFichero == t, onClick = { alTopeFichero(t) }, label = { Text(topeTexto(t)) }, modifier = Modifier.padding(end = 4.dp))
    }
    androidx.compose.foundation.layout.FlowRow {
        for (t in TOPES_TOTAL) FilterChip(selected = topeTotal == t, onClick = { alTopeTotal(t) }, label = { Text(topeTexto(t)) }, modifier = Modifier.padding(end = 4.dp))
    }
    Spacer(Modifier.height(6.dp))
    androidx.compose.foundation.layout.FlowRow {
        FilterChip(selected = frecuencia == 24, onClick = { alFrecuencia(24) }, label = { Text(stringResource(Res.string.copia_frecuencia_diaria)) }, modifier = Modifier.padding(end = 4.dp))
        FilterChip(selected = frecuencia == 168, onClick = { alFrecuencia(168) }, label = { Text(stringResource(Res.string.copia_frecuencia_semanal)) })
    }
    androidx.compose.foundation.layout.FlowRow {
        for (n in listOf(1, 3, 5, 10)) FilterChip(selected = conservar == n, onClick = { alConservar(n) }, label = { Text(stringResource(Res.string.copia_conservar, n)) }, modifier = Modifier.padding(end = 4.dp))
    }
}

/** El flujo de §8: secreto → frase → tres palabras → carpeta → que va → primera copia. */
@Composable
private fun DialogoConfigurarCopia(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alMensaje: (String) -> Unit) {
    val ambito = rememberCoroutineScope()
    var paso by remember { mutableStateOf(0) }
    var frase by remember { mutableStateOf<String?>(null) }
    var privada by remember { mutableStateOf<Copia.ClavePrivada?>(null) }
    var generando by remember { mutableStateOf(false) }
    val posiciones = remember { (1..Frase.PALABRAS_PROPUESTAS).shuffled().take(3).sorted() }
    var respuestas by remember { mutableStateOf(listOf("", "", "")) }
    var intentos by remember { mutableStateOf(0) }
    var mal by remember { mutableStateOf(false) }
    var carpeta by remember { mutableStateOf<Pair<String, String>?>(null) }
    var frecuencia by remember { mutableStateOf(24) }
    var conservar by remember { mutableStateOf(3) }
    var topeFichero by remember { mutableStateOf(AjustesCopia.TOPE_FICHERO_POR_DEFECTO) }
    var topeTotal by remember { mutableStateOf(AjustesCopia.TOPE_TOTAL_POR_DEFECTO) }
    var haciendo by remember { mutableStateOf(false) }
    var resultado by remember { mutableStateOf<ResultadoCopia?>(null) }
    val tituloCarpeta = stringResource(Res.string.copia_carpeta_elegir)

    fun generar() {
        generando = true
        ambito.launch {
            val (f, p) = withContext(Dispatchers.Default) { Copia.generar(Copia.medirParametros()) }
            privada?.borrar()
            frase = f
            privada = p
            generando = false
        }
    }
    fun cancelar() { privada?.borrar(); alCerrar() }

    resultado?.let { r -> alMensaje(describir(r, carpeta?.second ?: "")); resultado = null; alCerrar() }

    when (paso) {
        0 -> DialogoSecreto(servicios, stringResource(Res.string.copia_pin_motivo), alConfirmado = { paso = 1; generar() }, alCerrar = alCerrar)
        1 -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.copia_frase_titulo)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    val f = frase
                    if (f == null || generando) CircularProgressIndicator() else SelectionContainer {
                        Column { f.split(" ").forEachIndexed { i, p -> Text("${i + 1}. $p", style = MaterialTheme.typography.titleMedium, fontFamily = FontFamily.Monospace) } }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(stringResource(Res.string.copia_frase_aviso), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = { TextButton(enabled = frase != null && !generando, onClick = { paso = 2 }) { Text(stringResource(Res.string.copia_frase_apuntada)) } },
            dismissButton = {
                Row {
                    TextButton(enabled = !generando, onClick = { generar() }) { Text(stringResource(Res.string.copia_frase_otra)) }
                    TextButton(onClick = { cancelar() }) { Text(stringResource(Res.string.cancel)) }
                }
            },
        )
        2 -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.copia_comprobar_titulo)) },
            text = {
                Column {
                    Text(stringResource(Res.string.copia_comprobar_cuerpo, posiciones[0], posiciones[1], posiciones[2]), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    for (i in 0..2) {
                        OutlinedTextField(
                            value = respuestas[i], singleLine = true,
                            onValueChange = { v -> respuestas = respuestas.toMutableList().also { it[i] = v } },
                            label = { Text(stringResource(Res.string.copia_comprobar_palabra, posiciones[i])) },
                        )
                        Spacer(Modifier.height(4.dp))
                    }
                    if (mal) Text(stringResource(Res.string.copia_comprobar_mal), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val palabras = frase!!.split(" ")
                    if ((0..2).all { Frase.palabrasDe(respuestas[it]).firstOrNull() == palabras[posiciones[it] - 1] }) {
                        paso = 3
                    } else {
                        intentos++
                        mal = true
                        if (intentos >= 3) { intentos = 0; mal = false; respuestas = listOf("", "", ""); paso = 1 }
                    }
                }) { Text(stringResource(Res.string.chat_save)) }
            },
            dismissButton = { TextButton(onClick = { cancelar() }) { Text(stringResource(Res.string.cancel)) } },
        )
        3 -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.copia_carpeta_titulo)) },
            text = { Text(stringResource(Res.string.copia_carpeta_cuerpo), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = {
                    Ficheros.elegirCarpeta(tituloCarpeta) { testigo, nombre -> if (testigo != null) { carpeta = testigo to (nombre ?: testigo); paso = 4 } }
                }) { Text(stringResource(Res.string.copia_carpeta_elegir)) }
            },
            dismissButton = { TextButton(onClick = { cancelar() }) { Text(stringResource(Res.string.cancel)) } },
        )
        4 -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            title = { Text(stringResource(Res.string.copia_que_titulo)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    OpcionesCopiaPc(frecuencia, conservar, topeFichero, topeTotal, { frecuencia = it }, { conservar = it }, { topeFichero = it }, { topeTotal = it })
                    if (haciendo) {
                        Spacer(Modifier.height(8.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text(stringResource(Res.string.copia_haciendo), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !haciendo, onClick = {
                    haciendo = true
                    val (testigo, nombre) = carpeta!!
                    ambito.launch {
                        val r = withContext(Dispatchers.IO) {
                            val a = servicios.copia.ajustes
                            // Primera vez o «Cambiar la frase»: las de la anterior quedan aparte.
                            servicios.copia.cambiarFrase(privada!!.publica)
                            privada!!.borrar()
                            a.carpeta = testigo
                            a.carpetaNombre = nombre
                            a.frecuenciaHoras = frecuencia
                            a.conservar = conservar
                            a.topeFichero = topeFichero
                            a.topeTotal = topeTotal
                            a.configuradaEn = es.secureaudit.p2pmsg.comun.ahoraMs() / 1000
                            servicios.copiaSiToca(forzar = true) ?: ResultadoCopia.NoConfigurada
                        }
                        haciendo = false
                        resultado = r
                    }
                }) { Text(stringResource(Res.string.copia_activar)) }
            },
            dismissButton = { TextButton(enabled = !haciendo, onClick = { cancelar() }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

/**
 * Tras «Cambiar la frase»: ¿triturar las copias hechas con la anterior? Con el
 * mismo secreto que «Triturar las copias» (PIN en el iPhone, frase en el PC).
 * Si no, siguen abriendose con la frase vieja, y se dice.
 */
@Composable
private fun DialogoTriturarAnteriores(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alMensaje: (String) -> Unit) {
    val ambito = rememberCoroutineScope()
    val n = remember { servicios.copia.ajustes.indiceAnterior.size }
    val carpeta = servicios.copia.ajustes.carpetaNombre ?: ""
    var conSecreto by remember { mutableStateOf(false) }
    var borradas by remember { mutableStateOf<Int?>(null) }
    var conservadas by remember { mutableStateOf(false) }
    borradas?.let { b -> alMensaje(stringResource(Res.string.copia_triturar_hecho, b)); borradas = null; alCerrar() }
    if (conservadas) { alMensaje(stringResource(Res.string.copia_anteriores_quedan, n)); conservadas = false; alCerrar() }
    if (conSecreto) {
        DialogoSecreto(
            servicios, stringResource(Res.string.copia_triturar_anteriores_cuerpo, n, carpeta),
            alConfirmado = {
                conSecreto = false
                ambito.launch {
                    borradas = withContext(Dispatchers.IO) { servicios.destinoCopia()?.let { servicios.copia.triturarAnteriores(it) } ?: 0 }
                }
            },
            alCerrar = { conSecreto = false; conservadas = true },
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = {},
        title = { Text(stringResource(Res.string.copia_triturar_anteriores_titulo)) },
        text = { Text(stringResource(Res.string.copia_triturar_anteriores_cuerpo, n, carpeta), style = MaterialTheme.typography.bodySmall) },
        confirmButton = { TextButton(onClick = { conSecreto = true }) { Text(stringResource(Res.string.copia_triturar_anteriores_si), color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { conservadas = true }) { Text(stringResource(Res.string.copia_triturar_anteriores_no)) } },
    )
}

@Composable
private fun DialogoCambiarCopia(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alCambiarFrase: () -> Unit = {}) {
    val ambito = rememberCoroutineScope()
    val a = servicios.copia.ajustes
    var frecuencia by remember { mutableStateOf(a.frecuenciaHoras) }
    var conservar by remember { mutableStateOf(a.conservar) }
    var topeFichero by remember { mutableStateOf(a.topeFichero) }
    var topeTotal by remember { mutableStateOf(a.topeTotal) }
    var confirmarDesactivar by remember { mutableStateOf(false) }
    val tituloCarpeta = stringResource(Res.string.copia_cambiar_carpeta)
    if (confirmarDesactivar) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { confirmarDesactivar = false },
            title = { Text(stringResource(Res.string.copia_desactivar)) },
            text = { Text(stringResource(Res.string.copia_desactivar_cuerpo), style = MaterialTheme.typography.bodySmall) },
            confirmButton = { TextButton(onClick = { ambito.launch { withContext(Dispatchers.IO) { a.olvidarTodo() }; alCerrar() } }) { Text(stringResource(Res.string.copia_desactivar), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { confirmarDesactivar = false }) { Text(stringResource(Res.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.copia_cambiar)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OpcionesCopiaPc(frecuencia, conservar, topeFichero, topeTotal, { frecuencia = it }, { conservar = it }, { topeFichero = it }, { topeTotal = it })
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = {
                    Ficheros.elegirCarpeta(tituloCarpeta) { testigo, nombre ->
                        if (testigo != null) ambito.launch { withContext(Dispatchers.IO) { a.olvidarAparato(); a.carpeta = testigo; a.carpetaNombre = nombre ?: testigo }; alCerrar() }
                    }
                }) { Text(stringResource(Res.string.copia_cambiar_carpeta)) }
                TextButton(onClick = alCambiarFrase) { Text(stringResource(Res.string.copia_cambiar_frase)) }
                TextButton(onClick = { confirmarDesactivar = true }) { Text(stringResource(Res.string.copia_desactivar), color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                ambito.launch {
                    withContext(Dispatchers.IO) { a.frecuenciaHoras = frecuencia; a.conservar = conservar; a.topeFichero = topeFichero; a.topeTotal = topeTotal }
                    alCerrar()
                }
            }) { Text(stringResource(Res.string.chat_save)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun CampoFrase(frase: String, alCambio: (String) -> Unit, error: String?) {
    OutlinedTextField(value = frase, onValueChange = alCambio, minLines = 2, label = { Text(stringResource(Res.string.copia_probar_frase)) }, isError = error != null, modifier = Modifier.fillMaxWidth())
    if (error != null) Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
}

@Composable
private fun DialogoProbarCopia(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alMensaje: (String) -> Unit) {
    val ambito = rememberCoroutineScope()
    var frase by remember { mutableStateOf("") }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var hecho by remember { mutableStateOf<es.secureaudit.privchat.copia.GestorCopia.Comprobacion?>(null) }
    hecho?.let { c -> alMensaje(stringResource(Res.string.copia_probar_ok, fechaCopia(c.fechaSegundos), c.ficheros, tamanoCopia(c.bytes))); hecho = null; alCerrar() }
    val error = fallo?.let { errorDeFrase(it) }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.copia_probar)) },
        text = { Column { CampoFrase(frase, { frase = it; fallo = null }, error); if (trabajando) CircularProgressIndicator() } },
        confirmButton = {
            TextButton(enabled = !trabajando && frase.isNotBlank(), onClick = {
                trabajando = true
                ambito.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { servicios.copia.probar(servicios.destinoCopia() ?: throw SinCarpetaDeCopia(), frase) } }
                    trabajando = false
                    r.onSuccess { hecho = it }.onFailure { fallo = it }
                }
            }) { Text(stringResource(Res.string.copia_probar)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

@Composable
private fun DialogoCompletarCopia(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alMensaje: (String) -> Unit) {
    val ambito = rememberCoroutineScope()
    var fichero by remember { mutableStateOf<Fichero?>(null) }
    var frase by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var hecho by remember { mutableStateOf<Completar.Resumen?>(null) }
    val tituloElegir = stringResource(Res.string.copia_elegir_fichero)
    hecho?.let {
        var texto = stringResource(Res.string.copia_completar_hecho, it.mensajes, it.adjuntos, it.agenda, it.contactos, it.fotos)
        if (it.adjuntosNoTraidos > 0) texto += " " + stringResource(Res.string.copia_completar_sin_clave, it.adjuntosNoTraidos)
        alMensaje(texto); hecho = null; alCerrar()
    }
    // Cerrar sin terminar: en el iPhone, fuera la copia elegida.
    val cancelar = { fichero?.let(Ficheros::terminar); alCerrar() }
    val error = fallo?.let { errorDeFrase(it) }
    val conPin = servicios.conDispositivo && runCatching { servicios.pinActivo() }.getOrDefault(false)
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) cancelar() },
        title = { Text(stringResource(Res.string.copia_completar)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(Res.string.copia_completar_cuerpo), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                TextButton(enabled = !trabajando, onClick = { Ficheros.abrir(tituloElegir) { f -> fichero?.let(Ficheros::terminar); fichero = f } }) { Text(fichero?.getName() ?: stringResource(Res.string.copia_elegir_fichero)) }
                CampoFrase(frase, { frase = it; fallo = null }, error)
                if (conPin) {
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(value = pin, onValueChange = { pin = it }, singleLine = true, label = { Text(stringResource(Res.string.copia_pin_origen)) }, visualTransformation = PasswordVisualTransformation())
                }
                if (trabajando) CircularProgressIndicator()
            }
        },
        confirmButton = {
            TextButton(enabled = !trabajando && fichero != null && frase.isNotBlank(), onClick = {
                trabajando = true
                val f = fichero!!
                ambito.launch {
                    val r = withContext(Dispatchers.IO) {
                        runCatching {
                            ColocadorDeDirectorio.completar(
                                dir = servicios.carpeta, storage = servicios.ajustes, miPeerId = servicios.engine.peerId,
                                materialVivo = servicios.materialVivo(),
                                entrada = f.abrirLectura(), frase = frase, pin = pin.takeIf { it.isNotBlank() },
                                temporal = Fichero(servicios.carpeta, "copia_completar"), instantanea = Fichero(servicios.carpeta, "copia_previa.db"),
                                abrirAlmacen = ::abrirAlmacenCifrado,
                            ).also { resumen ->
                                servicios.engine.refresh()
                                for (peer in resumen.contactosConInvitacion) runCatching { servicios.engine.rehacerSesion(peer) }
                            }
                        }
                    }
                    trabajando = false
                    // Si falla (una palabra o el PIN mal), el fichero hace falta para el segundo intento.
                    r.onSuccess { Ficheros.terminar(f); hecho = it }.onFailure { fallo = it; Registro.w("Copia", "Completar fallo", it) }
                }
            }) { Text(stringResource(Res.string.copia_completar)) }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = cancelar) { Text(stringResource(Res.string.cancel)) } },
    )
}

// ---------------- Restaurar en la entrada (§5.1) ----------------

/** El boton de la pantalla de estreno: «Restaurar de una copia o de una mudanza». */
@Composable
internal fun BotonRestaurarCopia(dir: Fichero, dispositivo: Sellado?, alAbrir: (AlmacenEscritorio) -> Unit) {
    var restaurando by remember { mutableStateOf(false) }
    TextButton(onClick = { restaurando = true }) { Text(stringResource(Res.string.copia_restaurar)) }
    if (restaurando) DialogoRestaurarCopia(dir, dispositivo, alAbrir) { restaurando = false }
}

/**
 * «Restaurar de una copia o de una mudanza». El fichero dice cuál es (una
 * mudanza empieza por `PCMV`, docs/diseno-copia-periodica.md §3.3) y cada uno
 * sigue su camino, como el selector de Android (`MudanzaHost.alElegir`). La
 * mudanza se trae como en Android (O40, MudanzaPc.kt): su frase de paso, qué
 * hay dentro y el PIN del aparato de origen. Antes se rechazaba mandando a
 * una opción de mudanza que la común no tenía.
 *
 * Con [enUnPaso] (O76: desde la bienvenida, con la identidad recién creada y
 * vacía) no se coloca aquí: se le pasa a la raíz, que cierra la sesión, borra
 * esa identidad sin nadie y coloca lo elegido, como Android desde la lista
 * vacía. Sin él, [dir] tiene que estar sin perfil (la entrada).
 */
@Composable
internal fun DialogoRestaurarCopia(
    dir: Fichero,
    dispositivo: Sellado?,
    alAbrir: (AlmacenEscritorio) -> Unit,
    enUnPaso: RestaurarEnUnPaso? = null,
    alCerrar: () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    val portapapeles = LocalClipboardManager.current
    var fichero by remember { mutableStateOf<Fichero?>(null) }
    var esMudanza by remember { mutableStateOf(false) }
    var frase by remember { mutableStateOf("") }
    var pin by remember { mutableStateOf("") }
    var fraseNueva by remember { mutableStateOf(Frase.proponer()) }
    var copiada by remember { mutableStateOf(false) }
    var fallo by remember { mutableStateOf<Throwable?>(null) }
    var trabajando by remember { mutableStateOf(false) }
    var vista by remember { mutableStateOf<Restaurador.Vista?>(null) }
    var vistaMudanza by remember { mutableStateOf<Mudanza.Manifiesto?>(null) }
    var confirmado by remember { mutableStateOf(false) }
    val tituloElegir = stringResource(Res.string.copia_elegir_fichero)
    // Cerrar sin terminar: en el iPhone, fuera la copia elegida.
    val cancelar = { fichero?.let(Ficheros::terminar); alCerrar() }
    val error = fallo?.let { if (esMudanza) textoDeErrorDeMudanza(it) else errorDeFrase(it) }
    val abierta = vista != null || vistaMudanza != null

    // En un PC la copia o la mudanza llegan sin sello: hace falta una frase de
    // desbloqueo NUEVA para este perfil, como al estrenar.
    val fraseDeEstePerfil: @Composable () -> Unit = {
        if (dispositivo == null) {
            Spacer(Modifier.height(10.dp))
            Text(stringResource(Res.string.entrada_estrenar_frase), style = MaterialTheme.typography.labelLarge)
            SelectionContainer { Text(fraseNueva, style = MaterialTheme.typography.titleMedium) }
            Row {
                TextButton(onClick = { fraseNueva = Frase.proponer(); copiada = false }) { Text(stringResource(Res.string.entrada_generar)) }
                TextButton(onClick = { portapapeles.setText(AnnotatedString(fraseNueva)); copiada = true }) { Text(stringResource(if (copiada) Res.string.entrada_copiada else Res.string.entrada_copiar)) }
            }
            Text(stringResource(Res.string.entrada_estrenar_aviso), style = MaterialTheme.typography.bodySmall)
        }
    }

    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { if (!trabajando) cancelar() },
        title = { Text(stringResource(if (esMudanza) Res.string.mudanza_importar_titulo else Res.string.copia_restaurar_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val v = vista
                val vm = vistaMudanza
                if (!abierta) {
                    TextButton(onClick = {
                        Ficheros.abrir(tituloElegir) { f ->
                            fichero?.let(Ficheros::terminar)
                            fichero = f
                            fallo = null
                            esMudanza = f != null && runCatching { f.abrirLectura().use { e -> val b = ByteArray(8); e.leerHasta(b, 0, 8); Restaurador.esMudanza(b) } }.getOrDefault(false)
                        }
                    }) { Text(fichero?.getName() ?: stringResource(Res.string.copia_elegir_fichero)) }
                    if (esMudanza) {
                        // La mudanza, como el diálogo de Android: su frase de paso, que no es la de 13 palabras.
                        Text(stringResource(Res.string.mudanza_importar_body), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = frase, onValueChange = { frase = it; fallo = null }, singleLine = true,
                            label = { Text(stringResource(Res.string.mudanza_frase_label)) },
                            visualTransformation = PasswordVisualTransformation(), isError = error != null,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (error != null) Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    } else {
                        Text(stringResource(Res.string.copia_restaurar_frase), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(8.dp))
                        CampoFrase(frase, { frase = it; fallo = null }, error)
                    }
                } else if (vm != null) {
                    // Lo que hay dentro, antes de escribir nada en este aparato (Android `mudanza_importar_resumen`).
                    Text(
                        stringResource(Res.string.mudanza_importar_resumen, fechaCopia(vm.fechaSegundos), vm.versionApp, vm.peerId, vm.ficheros.size, tamanoCopia(vm.bytesTotales)) + " " +
                            stringResource(if (vm.conMensajes) Res.string.mudanza_importar_con_mensajes else Res.string.mudanza_importar_sin_mensajes),
                        style = MaterialTheme.typography.bodySmall,
                    )
                    Spacer(Modifier.height(8.dp))
                    CampoPin(pin, stringResource(Res.string.copia_pin_origen), { pin = it; fallo = null }, enabled = !trabajando)
                    // Android siempre lo pide (allí exportar exige PIN); una mudanza hecha en un PC no lo lleva.
                    Text(stringResource(Res.string.mudanza_pin_origen_nota), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    fraseDeEstePerfil()
                    if (error != null) Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                } else if (v != null) {
                    val m = v.manifiesto
                    val dias = ((es.secureaudit.p2pmsg.comun.ahoraMs() / 1000 - m.fechaSegundos) / 86_400).toInt().coerceAtLeast(0)
                    Text(stringResource(Res.string.copia_dentro_titulo, fechaCopia(m.fechaSegundos), stringResource(Res.string.copia_hace_dias, dias), m.versionApp, m.plataforma), style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(stringResource(Res.string.copia_dentro_recuento, m.peerId.take(8), m.recuento.contactos, m.recuento.grupos, m.recuento.canalesPropios + m.recuento.canalesSuscritos, m.recuento.canalesPropios, m.recuento.mensajes, m.recuento.adjuntos), style = MaterialTheme.typography.bodySmall)
                    if (m.adjuntosExcluidos > 0) Text(stringResource(Res.string.copia_dentro_excluidos, m.adjuntosExcluidos, tamanoCopia(m.bytesExcluidos)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Text(stringResource(Res.string.copia_dentro_aviso, fechaCopia(m.fechaSegundos), m.recuento.canalesPropios), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = confirmado, onCheckedChange = { confirmado = it })
                        Text(stringResource(Res.string.copia_dentro_confirmar), style = MaterialTheme.typography.bodySmall)
                    }
                    Text(stringResource(Res.string.copia_dentro_confirmar_nota), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(stringResource(Res.string.copia_dos_aparatos), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (m.conPin) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(value = pin, onValueChange = { pin = it }, singleLine = true, label = { Text(stringResource(Res.string.copia_pin_origen)) }, visualTransformation = PasswordVisualTransformation())
                    }
                    fraseDeEstePerfil()
                    if (error != null) Text(error, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                }
                if (trabajando) {
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.width(18.dp).height(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            stringResource(
                                when {
                                    !abierta -> Res.string.copia_restaurar_abrir
                                    esMudanza -> Res.string.mudanza_importando
                                    else -> Res.string.copia_restaurando
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!abierta) {
                val fraseValida = if (esMudanza) frase.length >= Mudanza.MIN_FRASE else frase.isNotBlank()
                TextButton(enabled = !trabajando && fichero != null && fraseValida, onClick = {
                    trabajando = true
                    fallo = null
                    val f = fichero!!
                    val mudanza = esMudanza
                    val laFrase = frase
                    ambito.launch {
                        if (mudanza) {
                            val r = withContext(Dispatchers.Default) { runCatching { mirarMudanza(f, laFrase) } }
                            trabajando = false
                            r.onSuccess { vistaMudanza = it }.onFailure { fallo = it }
                        } else {
                            val r = withContext(Dispatchers.Default) { runCatching { f.abrirLectura().use { Restaurador.mirar(it, laFrase) } } }
                            trabajando = false
                            r.onSuccess { vista = it }.onFailure { fallo = it }
                        }
                    }
                }) { Text(stringResource(Res.string.copia_restaurar_abrir)) }
            } else {
                val listo = esMudanza || (confirmado && (vista?.manifiesto?.conPin != true || pin.isNotBlank()))
                TextButton(enabled = !trabajando && listo, onClick = {
                    fallo = null
                    val f = fichero!!
                    val pinOrigen = pin.takeIf { it.isNotBlank() }
                    val laFrase = frase
                    val nueva = fraseNueva
                    val mudanza = esMudanza
                    val colocar: (Fichero, Sellado?) -> AlmacenEscritorio = { d, aparato ->
                        if (mudanza) importarMudanzaEnLimpio(d, aparato, f, laFrase, pinOrigen, nueva)
                        else restaurarEnLimpio(d, aparato, f, laFrase, pinOrigen, nueva)
                    }
                    if (enUnPaso != null) {
                        // La raíz cierra esta sesión, borra la identidad vacía y coloca (O76).
                        alCerrar()
                        enUnPaso.pedir(PeticionRestaurar(mudanza, colocar) { Ficheros.terminar(f) })
                    } else {
                        trabajando = true
                        ambito.launch {
                            val r = withContext(Dispatchers.Default) { runCatching { colocar(dir, dispositivo) } }
                            trabajando = false
                            // Si falla (el PIN mal), el fichero hace falta para el segundo intento.
                            r.onSuccess { Ficheros.terminar(f); alCerrar(); alAbrir(it) }.onFailure { fallo = it; Registro.w("Copia", "Restaurar fallo", it) }
                        }
                    }
                }) { Text(stringResource(if (esMudanza) Res.string.mudanza_importar_confirmar else Res.string.copia_restaurar_boton)) }
            }
        },
        dismissButton = { TextButton(enabled = !trabajando, onClick = cancelar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * Coloca la copia en [dir] (vacio) y abre el almacen. En un PC se crea antes
 * el sello con [fraseNueva]; en el iPhone se usa el Llavero ([dispositivo]).
 * Si algo falla, el directorio queda sin identidad, no con media: si lanza,
 * lo deshace [AlmacenEscritorio.restaurando]; si el proceso muere a mitad,
 * su marca hace que lo deshaga el siguiente arranque (2.24.1). Y es una
 * operacion de claves: no se cruza con nada que reescriba el material.
 */
internal fun restaurarEnLimpio(dir: Fichero, dispositivo: Sellado?, fichero: Fichero, fraseCopia: String, pin: String?, fraseNueva: String): AlmacenEscritorio {
    // Tipos propios y no frases: la pantalla las traduce por su clase (Errores.kt).
    if (AlmacenEscritorio.existe(dir)) throw YaHayPerfil()
    dir.mkdirs()
    val temporal = Fichero(dir, "copia_tmp")
    var ajustesDeLaCopia = ""
    try {
        AlmacenEscritorio.restaurando(dir) {
            val manifiesto = fichero.abrirLectura().use { Restaurador.extraer(it, fraseCopia, temporal) }
            ajustesDeLaCopia = manifiesto.ajustesJson
            if (manifiesto.conPin && pin.isNullOrEmpty()) throw FaltaPinDeOrigen()
            val sellado: Sellado = dispositivo ?: SelladoPassphrase.crear(
                dir, fraseNueva.toCharArray(), SelladoPassphrase.MEMORIA_KIB_ESCRITORIO, SelladoPassphrase.ITERACIONES_ESCRITORIO,
            )
            ColocadorDeDirectorio.colocar(dir, temporal, manifiesto, sellado, pin, ::abrirAlmacenCifrado)
            // En un PC (sin aparato) no hay modo PIN: lo protege la frase nueva.
            // Todo o nada desde la 2.24.1 (`CambioDePin.quitar`).
            if (dispositivo == null && pin != null) ColocadorDeDirectorio.quitarPinTrasColocar(dir, sellado, pin, ganchosRestauracion, ::abrirAlmacenCifrado)
        }
    } finally {
        Restaurador.triturar(temporal)
    }
    val almacen = if (dispositivo != null) AlmacenEscritorio.abrirConDispositivo(dir, dispositivo, pin) else AlmacenEscritorio.abrir(dir, fraseNueva.toCharArray())
    // O26: la apariencia de una copia de Android solo viene en el manifiesto.
    runCatching { es.secureaudit.privchat.escritorio.Preferencias(almacen.storage).importarAparienciaDeCopia(ajustesDeLaCopia) }
    return almacen
}

/** Solo pruebas: los ganchos del paso a modo sin PIN de una restauracion en un PC (para cortarla a mitad). */
internal var ganchosRestauracion: es.secureaudit.p2pmsg.storage.CambioDePin.Ganchos = es.secureaudit.p2pmsg.storage.CambioDePin.Ganchos.NINGUNO

// ---------------- La tarjeta de restauracion y la cuarentena ----------------

@Composable
fun TarjetaRestauracionPc(ui: RestauracionUi, alCerrar: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(8.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(stringResource(Res.string.copia_rest_titulo, fechaCopia(ui.fechaCopiaSegundos)), style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(Res.string.copia_rest_sesiones, ui.rehechas, ui.total), style = MaterialTheme.typography.bodySmall)
            if (ui.enCurso) Text(stringResource(Res.string.copia_rest_en_curso), style = MaterialTheme.typography.labelSmall)
            if (ui.pendientesMias > 0) Text(stringResource(Res.string.copia_rest_pendientes_mias, ui.pendientesMias), style = MaterialTheme.typography.bodySmall)
            if (ui.esperando.isNotEmpty()) Text(stringResource(Res.string.copia_rest_esperando, ui.esperando.size, ui.esperando.joinToString(", ")), style = MaterialTheme.typography.bodySmall)
            if (ui.canalesCortados > 0) Text(stringResource(Res.string.copia_rest_canales, ui.canalesCortados), style = MaterialTheme.typography.bodySmall)
            if (ui.invitacionesRevocadas > 0) Text(stringResource(Res.string.copia_rest_invitaciones, ui.invitacionesRevocadas), style = MaterialTheme.typography.bodySmall)
            if (ui.adjuntosExcluidos > 0) Text(stringResource(Res.string.copia_rest_adjuntos, ui.adjuntosExcluidos, tamanoCopia(ui.bytesExcluidos)), style = MaterialTheme.typography.bodySmall)
            TextButton(onClick = alCerrar) { Text(stringResource(Res.string.copia_rest_cerrar)) }
        }
    }
}

/** El texto de la banda de cuarentena de una conversacion (§8), para la lista de avisos de `Conversacion`. */
@Composable
fun textoCuarentena(c: ContactUi): String =
    stringResource(Res.string.copia_cuarentena_titulo) + " " +
        stringResource(if (c.puedoRehacerSesion) Res.string.copia_cuarentena_mia else Res.string.copia_cuarentena_suya, c.nombreCorto)
