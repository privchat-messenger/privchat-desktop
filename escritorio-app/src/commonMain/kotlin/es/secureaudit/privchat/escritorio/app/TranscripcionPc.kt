package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.traduccion.GestorModelos
import es.secureaudit.p2pmsg.traduccion.IndiceTraduccion
import es.secureaudit.p2pmsg.traduccion.ModelosConocidos
import es.secureaudit.p2pmsg.traduccion.ServicioTraduccion
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * Bajo una nota de voz recibida (docs/diseno-traduccion-chats.md §9): el chip
 * «Transcribir», la barra mientras se transcribe (cancelable), y después el
 * texto con su etiqueta fija «Transcripción automática, puede contener
 * errores» y, si está en otro idioma, lo mismo que cualquier texto: «Traducir
 * del ruso» y la traducción.
 *
 * Nada se transcribe solo: siempre lo pide la persona. La transcripción no se
 * cita ni se responde: la respuesta cita la nota.
 *
 * @param mensaje el id del mensaje (o la clave del canal).
 * @param bytes la nota descifrada (Ogg Opus), leída solo si hace falta.
 */
@Composable
internal fun TranscripcionNota(
    mensaje: String,
    remitente: String?,
    modifier: Modifier = Modifier,
    colorApagado: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    colorEnlace: Color = MaterialTheme.colorScheme.primary,
    colorFondo: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    bytes: suspend () -> ByteArray?,
) {
    val trad = LocalTraduccionChat.current ?: return
    val servicio = trad.servicio
    if (!servicio.vozDisponible) return
    LaunchedEffect(trad, mensaje) { trad.mirarTranscrita(mensaje) }
    val hecha = trad.transcritas[mensaje]
    if (hecha != null) {
        val ajustes by servicio.ajustes.collectAsState()
        val origen = remember(hecha, ajustes.leerEn) { servicio.ofreceTranscrita(hecha) }
        Column(modifier.padding(top = 4.dp).widthIn(max = 420.dp)) {
            ConTraduccion(mensaje, IndiceTraduccion.TIPO_VOZ, colorApagado = colorApagado, colorEnlace = colorEnlace) { apagado ->
                val texto: @Composable () -> Unit = {
                    if (apagado) Text(hecha.texto, style = MaterialTheme.typography.bodySmall, color = colorApagado)
                    else Text(hecha.texto, style = MaterialTheme.typography.bodyMedium)
                }
                if (enTelefono) texto() else SelectionContainer { texto() }
            }
            Text(
                stringResource(Res.string.voz_etiqueta, textoNombreDeIdioma(hecha.origen)),
                style = MaterialTheme.typography.labelSmall,
                color = colorApagado,
                modifier = Modifier.padding(top = 2.dp),
            )
            if (origen != null && !trad.soloVoz) {
                ChipTraducir(
                    listOf(TraduccionDeChat.Parte(mensaje, IndiceTraduccion.TIPO_VOZ, hecha.texto)),
                    remitente = remitente,
                    colorApagado = colorApagado, colorEnlace = colorEnlace, colorFondo = colorFondo,
                    origenSabido = origen,
                )
            }
            // F3: con la nota ya traducida, oírla en mi idioma con una voz sintética.
            trad.hechas[mensaje to IndiceTraduccion.TIPO_VOZ]?.let { traducida ->
                EscucharTraduccion(mensaje, traducida.texto, traducida.idioma, colorApagado, colorEnlace, colorFondo)
            }
        }
        return
    }

    val paso = trad.pasosVoz[mensaje]
    val chip: @Composable () -> Unit = {
        Text(
            stringResource(Res.string.voz_transcribir),
            style = MaterialTheme.typography.labelMedium,
            color = colorEnlace,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colorFondo)
                .clickable(role = Role.Button) { trad.transcribir(mensaje, bytes) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    val nota: @Composable (String) -> Unit = { texto ->
        Text(texto, style = MaterialTheme.typography.labelSmall, color = colorApagado)
    }
    val cancelar: @Composable (() -> Unit) -> Unit = { alPulsar ->
        Text(
            stringResource(Res.string.cancel),
            style = MaterialTheme.typography.labelSmall,
            color = colorEnlace,
            modifier = Modifier.padding(start = 8.dp).clickable(role = Role.Button, onClick = alPulsar),
        )
    }
    Column(modifier.padding(top = 4.dp, bottom = 2.dp).widthIn(max = 420.dp)) {
        when (paso) {
            null -> chip()
            TraduccionDeChat.PasoVoz.Transcribiendo -> {
                var avance by remember(mensaje) { mutableIntStateOf(0) }
                LaunchedEffect(mensaje) {
                    while (true) {
                        avance = servicio.avanceVoz()
                        delay(200)
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    nota(stringResource(Res.string.voz_transcribiendo, avance))
                    cancelar { servicio.cancelarTranscripcion() }
                }
                Spacer(Modifier.height(2.dp))
                LinearProgressIndicator(progress = { avance / 100f })
            }
            TraduccionDeChat.PasoVoz.SinVoz -> nota(stringResource(Res.string.voz_sin_voz))
            TraduccionDeChat.PasoVoz.NoDisponible -> nota(stringResource(Res.string.no_disponible))
            TraduccionDeChat.PasoVoz.Fallo -> {
                nota(stringResource(Res.string.voz_fallo))
                Spacer(Modifier.height(2.dp))
                chip()
            }
            TraduccionDeChat.PasoVoz.FaltaPaquete -> {
                val modelos by servicio.modelos.estados.collectAsState()
                when (val estado = modelos[ModelosConocidos.ID_VOZ] ?: GestorModelos.Estado.Ausente) {
                    GestorModelos.Estado.Listo -> {
                        // Ya está descargado: lo que la persona pidió se transcribe ahora.
                        LaunchedEffect(mensaje) { trad.transcribir(mensaje, bytes) }
                        nota(stringResource(Res.string.voz_transcribiendo, 0))
                    }
                    is GestorModelos.Estado.Bajando -> Row(verticalAlignment = Alignment.CenterVertically) {
                        nota(
                            if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                            else stringResource(Res.string.voz_descargando, if (estado.total > 0) estado.hechos * 100 / estado.total else 0),
                        )
                        cancelar { trad.cancelarDescargaVoz(mensaje) }
                    }
                    is GestorModelos.Estado.Fallo -> {
                        nota(
                            stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            ),
                        )
                        Spacer(Modifier.height(2.dp))
                        chip()
                    }
                    GestorModelos.Estado.Ausente -> chip()
                }
            }
        }
    }
}

/**
 * «Escuchar la traducción» (F3, docs/diseno-traduccion-chats.md §4.3 y §9.1):
 * la traducción de una nota de voz, dicha por una voz sintética **en el
 * aparato**. Al lado va siempre «Voz sintética»: lo que suena no es la voz de
 * quien mandó la nota. Nada se lee solo y el audio no se guarda.
 *
 * Donde no hay motor o no hay voz para ese idioma: apagado, con «No
 * disponible» y sin motivos.
 */
@Composable
internal fun EscucharTraduccion(
    mensaje: String,
    texto: String,
    idioma: String,
    colorApagado: Color,
    colorEnlace: Color,
    colorFondo: Color,
) {
    val trad = LocalTraduccionChat.current ?: return
    val servicio = trad.servicio
    // Mirar las voces instaladas habla con el sistema: fuera del hilo que pinta, una vez por idioma.
    val admite by produceState<Boolean?>(null, servicio, idioma) {
        value = withContext(Dispatchers.IO) { runCatching { servicio.hablaDisponible && servicio.hablaAdmite(idioma) }.getOrDefault(false) }
    }
    val id = idHabla(mensaje)
    val sonando = Reproduccion.actual == id && Reproduccion.sonando
    LaunchedEffect(sonando) {
        while (Reproduccion.actual == id && Reproduccion.sonando) {
            if (!Altavoz.sonando()) Reproduccion.parar(id)
            delay(200)
        }
    }
    val paso = trad.pasosHabla[mensaje]
    val nota: @Composable (String) -> Unit = { t ->
        Text(t, style = MaterialTheme.typography.labelSmall, color = colorApagado)
    }
    val boton: @Composable (String, Boolean, () -> Unit) -> Unit = { t, activo, alPulsar ->
        Text(
            t,
            style = MaterialTheme.typography.labelMedium,
            color = if (activo) colorEnlace else colorApagado,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(colorFondo)
                .clickable(enabled = activo, role = Role.Button, onClick = alPulsar)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
    val escuchar: @Composable () -> Unit = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            boton(stringResource(Res.string.habla_escuchar), true) { trad.escuchar(mensaje, texto, idioma) }
            Text("  " + stringResource(Res.string.habla_etiqueta), style = MaterialTheme.typography.labelSmall, color = colorApagado)
        }
    }
    Column(Modifier.padding(top = 4.dp)) {
        when {
            admite == null -> {}
            admite == false || paso == TraduccionDeChat.PasoHabla.NoDisponible -> Row(verticalAlignment = Alignment.CenterVertically) {
                boton(stringResource(Res.string.habla_escuchar), false) {}
                Text("  " + stringResource(Res.string.no_disponible), style = MaterialTheme.typography.labelSmall, color = colorApagado)
            }
            sonando || paso == TraduccionDeChat.PasoHabla.Preparando -> Row(verticalAlignment = Alignment.CenterVertically) {
                boton(stringResource(Res.string.habla_parar), true) { trad.pararHabla(mensaje) }
                Text(
                    "  " + stringResource(if (sonando) Res.string.habla_etiqueta else Res.string.habla_preparando),
                    style = MaterialTheme.typography.labelSmall,
                    color = colorApagado,
                )
            }
            paso == TraduccionDeChat.PasoHabla.Fallo -> {
                nota(stringResource(Res.string.habla_fallo))
                Spacer(Modifier.height(2.dp))
                escuchar()
            }
            paso == TraduccionDeChat.PasoHabla.FaltaPaquete -> {
                val modelos by servicio.modelos.estados.collectAsState()
                when (val estado = modelos[ModelosConocidos.ID_HABLA] ?: GestorModelos.Estado.Ausente) {
                    GestorModelos.Estado.Listo -> {
                        // Ya está descargada: lo que la persona pidió suena ahora.
                        LaunchedEffect(mensaje) { trad.escuchar(mensaje, texto, idioma) }
                        nota(stringResource(Res.string.habla_preparando))
                    }
                    is GestorModelos.Estado.Bajando -> Row(verticalAlignment = Alignment.CenterVertically) {
                        nota(
                            if (estado.esperando) stringResource(Res.string.trad_sin_conexion)
                            else stringResource(Res.string.habla_descargando, if (estado.total > 0) estado.hechos * 100 / estado.total else 0),
                        )
                        Text(
                            stringResource(Res.string.cancel),
                            style = MaterialTheme.typography.labelSmall,
                            color = colorEnlace,
                            modifier = Modifier.padding(start = 8.dp).clickable(role = Role.Button) { trad.cancelarDescargaHabla(mensaje) },
                        )
                    }
                    is GestorModelos.Estado.Fallo -> {
                        nota(
                            stringResource(
                                if (estado.motivo == GestorModelos.Motivo.SIN_ESPACIO) Res.string.trad_fallo_espacio
                                else Res.string.trad_fallo_descarga,
                            ),
                        )
                        Spacer(Modifier.height(2.dp))
                        escuchar()
                    }
                    GestorModelos.Estado.Ausente -> escuchar()
                }
            }
            else -> escuchar()
        }
    }
}

/** «Para escuchar la traducción hace falta una descarga» (§7.5): nada se baja sin pedirlo. Solo donde la voz no es la del sistema. */
@Composable
internal fun DialogoPaqueteHabla(trad: TraduccionDeChat) {
    if (trad.pidiendoHabla == null) return
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { trad.ahoraNoHabla() },
        title = { Text(stringResource(Res.string.habla_descarga_titulo)) },
        text = { Text(stringResource(Res.string.habla_descarga_texto, ServicioTraduccion.MIB_HABLA), style = MaterialTheme.typography.bodySmall) },
        confirmButton = { TextButton(onClick = { trad.descargarHabla() }) { Text(stringResource(Res.string.trad_descargar)) } },
        dismissButton = { TextButton(onClick = { trad.ahoraNoHabla() }) { Text(stringResource(Res.string.llamadas_chat_ahora_no)) } },
    )
}

/** «Para transcribir notas de voz hace falta una descarga» (§7.5): nada se baja sin pedirlo. */
@Composable
internal fun DialogoPaqueteVoz(trad: TraduccionDeChat) {
    if (trad.pidiendoVoz == null) return
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { trad.ahoraNoVoz() },
        title = { Text(stringResource(Res.string.voz_descarga_titulo)) },
        text = { Text(stringResource(Res.string.voz_descarga_texto, ServicioTraduccion.MIB_VOZ), style = MaterialTheme.typography.bodySmall) },
        confirmButton = { TextButton(onClick = { trad.descargarVoz() }) { Text(stringResource(Res.string.trad_descargar)) } },
        dismissButton = { TextButton(onClick = { trad.ahoraNoVoz() }) { Text(stringResource(Res.string.llamadas_chat_ahora_no)) } },
    )
}
