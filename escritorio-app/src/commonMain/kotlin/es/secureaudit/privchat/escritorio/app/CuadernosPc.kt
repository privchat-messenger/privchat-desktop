package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.privchat.agenda.Entrada
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.diario.ExportarDiario
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_nota
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_titulo
import es.secureaudit.privchat.escritorio.app.recursos.cuaderno_todas
import es.secureaudit.privchat.escritorio.app.recursos.diario_listo
import es.secureaudit.privchat.escritorio.app.recursos.diario_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.exportar_adjunto
import es.secureaudit.privchat.escritorio.app.recursos.exportar_animo
import es.secureaudit.privchat.escritorio.app.recursos.exportar_aviso
import es.secureaudit.privchat.escritorio.app.recursos.exportar_aviso_si
import es.secureaudit.privchat.escritorio.app.recursos.exportar_boton
import es.secureaudit.privchat.escritorio.app.recursos.exportar_fallo
import es.secureaudit.privchat.escritorio.app.recursos.exportar_fecha
import es.secureaudit.privchat.escritorio.app.recursos.exportar_hecho
import es.secureaudit.privchat.escritorio.app.recursos.exportar_no_disponible
import es.secureaudit.privchat.escritorio.app.recursos.exportar_nota
import es.secureaudit.privchat.escritorio.app.recursos.exportar_perdidos
import es.secureaudit.privchat.escritorio.app.recursos.exportar_progreso
import es.secureaudit.privchat.escritorio.app.recursos.exportar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.exportar_transcripcion
import es.secureaudit.privchat.escritorio.app.recursos.notas_titulo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/**
 * Los cuadernos de Mis notas (docs/diseno-diario-notas.md §8.2): cualquier
 * nota puede llevar una de las cuatro etiquetas de la agenda, con sus mismos
 * nombres y colores. Lo que el menú de una nota y su burbuja necesitan, sin
 * pasarlo de mano en mano; null fuera de Mis notas.
 */
@androidx.compose.runtime.Stable
internal class CuadernosDeNotas {
    /** Los nombres que la persona les puso en la agenda (vacío = el de fábrica). */
    var nombres: List<String> by mutableStateOf(emptyList())

    /** «Cuaderno…» en el menú de la nota. */
    var alElegir: (MessageUi) -> Unit = {}
}

internal val LocalCuadernos = compositionLocalOf<CuadernosDeNotas?> { null }

/** El punto de color y el nombre del cuaderno, en el pie de la burbuja. */
@Composable
internal fun MarcaDeCuaderno(etiqueta: Int, modifier: Modifier = Modifier) {
    val cuadernos = LocalCuadernos.current ?: return
    if (etiqueta !in 1..COLORES_ETIQUETA.size) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(COLORES_ETIQUETA[etiqueta - 1]))
        Spacer(Modifier.width(4.dp))
        Text(
            nombreDeEtiqueta(etiqueta, cuadernos.nombres),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

/** El filtro por cuaderno, bajo las pestañas de Notas y de Diario. 0 = todas. */
@Composable
internal fun FiltroDeCuadernos(actual: Int, nombres: List<String>, alCambiar: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilterChip(selected = actual == 0, onClick = { alCambiar(0) }, label = { Text(stringResource(Res.string.cuaderno_todas)) })
        for (i in 1..Entrada.ETIQUETAS) {
            FilterChip(
                selected = actual == i,
                onClick = { alCambiar(if (actual == i) 0 else i) },
                leadingIcon = { Box(Modifier.size(10.dp).clip(CircleShape).background(COLORES_ETIQUETA[i - 1])) },
                label = { Text(nombreDeEtiqueta(i, nombres), maxLines = 1) },
            )
        }
    }
}

/** «Cuaderno»: en cuál va la nota, o en ninguno. */
@Composable
internal fun DialogoCuaderno(actual: Int, nombres: List<String>, onElegir: (Int) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = { Text(stringResource(Res.string.cuaderno_titulo)) },
        text = {
            Column {
                for (i in 0..Entrada.ETIQUETAS) {
                    Row(
                        Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { onElegir(i); onDismiss() }.padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = actual == i, onClick = null, modifier = Modifier.padding(8.dp))
                        if (i > 0) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(COLORES_ETIQUETA[i - 1]))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (i == 0) stringResource(Res.string.cuaderno_ninguno) else nombreDeEtiqueta(i, nombres))
                    }
                }
                Text(
                    stringResource(Res.string.cuaderno_nota),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Escribe Mis notas, sin cifrar, en el fichero que se le da. Bloquea: fuera del hilo que pinta. */
internal typealias ExportadorDeNotas = (destino: Fichero, textos: ExportarDiario.Textos, avance: (Int, Int) -> Unit) -> ExportarDiario.Resultado

/**
 * «Exportar para leer» (docs/diseno-diario-notas.md §8.3), en los ajustes del
 * diario: un `.zip` sin cifrar con un texto por mes y los adjuntos. Antes de
 * nada, el aviso con todas las letras. [exportar] null = no disponible aquí.
 */
@Composable
internal fun FilaExportarNotas(exportar: ExportadorDeNotas?, nombres: List<String>) {
    // 0 nada · 1 el aviso · 2 exportando · 3 hecho · 4 fallo
    var paso by remember { mutableStateOf(0) }
    var avance by remember { mutableStateOf(0 to 0) }
    var resultado by remember { mutableStateOf<ExportarDiario.Resultado?>(null) }
    var trabajo by remember { mutableStateOf<Job?>(null) }
    val ambito = rememberCoroutineScope()
    val titulo = stringResource(Res.string.exportar_titulo)
    val textos = ExportarDiario.Textos(
        titulo = stringResource(Res.string.notas_titulo),
        adjunto = stringResource(Res.string.exportar_adjunto),
        noDisponible = stringResource(Res.string.exportar_no_disponible),
        cuaderno = stringResource(Res.string.cuaderno_titulo),
        animo = stringResource(Res.string.exportar_animo),
        transcripcion = stringResource(Res.string.exportar_transcripcion),
        fecha = stringResource(Res.string.exportar_fecha),
        cuadernos = (1..Entrada.ETIQUETAS).map { nombreDeEtiqueta(it, nombres) },
    )
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 8.dp)) {
            Text(titulo, style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(if (exportar == null) Res.string.diario_no_disponible else Res.string.exportar_nota),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(enabled = exportar != null && paso == 0, onClick = { paso = 1 }) { Text(stringResource(Res.string.exportar_boton)) }
    }
    if (exportar == null) return
    when (paso) {
        1 -> AlertDialog(
            onDismissRequest = { paso = 0 },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(titulo) },
            text = { Text(stringResource(Res.string.exportar_aviso)) },
            dismissButton = { TextButton(onClick = { paso = 0 }) { Text(stringResource(Res.string.cancel)) } },
            confirmButton = {
                TextButton(onClick = {
                    paso = 0
                    Ficheros.guardar(titulo, ExportarDiario.nombreZip(FormatoAgenda.ahora(), ((es.secureaudit.p2pmsg.comun.ahoraMs() / 1000) % 60).toInt())) { destino ->
                        if (destino == null) return@guardar
                        avance = 0 to 0
                        paso = 2
                        trabajo = ambito.launch(Dispatchers.IO) {
                            try {
                                resultado = exportar(destino, textos) { hechas, total ->
                                    if (!isActive) throw ExportarDiario.Cancelado()
                                    avance = hechas to total
                                }
                                Ficheros.terminar(destino)
                                paso = 3
                            } catch (_: ExportarDiario.Cancelado) {
                                // A medias no vale para nada, y va sin cifrar: fuera.
                                runCatching { destino.delete() }
                                paso = 0
                            } catch (e: Exception) {
                                runCatching { destino.delete() }
                                paso = if (isActive) 4 else 0
                            }
                        }
                    }
                }) { Text(stringResource(Res.string.exportar_aviso_si), color = MaterialTheme.colorScheme.error) }
            },
        )
        2 -> AlertDialog(
            onDismissRequest = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(titulo) },
            text = {
                Column {
                    Text(stringResource(Res.string.exportar_progreso, avance.first, avance.second))
                    Spacer(Modifier.size(12.dp))
                    if (avance.second > 0) {
                        LinearProgressIndicator(progress = { avance.first.toFloat() / avance.second }, modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    }
                }
            },
            confirmButton = { TextButton(onClick = { trabajo?.cancel() }) { Text(stringResource(Res.string.cancel)) } },
        )
        3, 4 -> AlertDialog(
            onDismissRequest = { paso = 0 },
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            title = { Text(titulo) },
            text = {
                val r = resultado
                if (paso == 4 || r == null) {
                    Text(stringResource(Res.string.exportar_fallo))
                } else {
                    Column {
                        Text(stringResource(Res.string.exportar_hecho, r.notas, r.adjuntos))
                        if (r.adjuntosPerdidos > 0) {
                            Text(stringResource(Res.string.exportar_perdidos, r.adjuntosPerdidos), modifier = Modifier.padding(top = 8.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { paso = 0 }) { Text(stringResource(Res.string.diario_listo)) } },
        )
    }
}
