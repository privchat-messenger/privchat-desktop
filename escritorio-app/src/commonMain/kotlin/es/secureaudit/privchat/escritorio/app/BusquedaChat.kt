package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.*
import org.jetbrains.compose.resources.stringResource

/**
 * La búsqueda dentro del chat (§18.5, O106, 15-11), como la de Android y
 * WhatsApp: una píldora flotante en lugar de la cabecera. «←» la cierra; vacía,
 * el calendario; con texto, «3 de 12» y ↑ ↓ (↑ la anterior, más antigua; ↓ la
 * siguiente). Intro = anterior; en el PC, F3 = anterior y Mayús+F3 =
 * siguiente; Esc cierra. La conversación ya no se filtra: se salta a cada
 * coincidencia con contexto.
 */
@Composable
internal fun BarraBusquedaChat(
    consulta: String,
    alCambiar: (String) -> Unit,
    /** Cuántos mensajes casan. */
    total: Int,
    /** Cuál se enseña, de 0 (el más antiguo) a total-1 (el más reciente). */
    actual: Int,
    alAnterior: () -> Unit,
    alSiguiente: () -> Unit,
    alCerrar: () -> Unit,
    alCalendario: () -> Unit,
) {
    val foco = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { foco.requestFocus() } }
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shadowElevation = 3.dp,
            modifier = Modifier.weight(1f),
        ) {
            Row(Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = alCerrar) {
                    IconoPc(Res.drawable.ic_atras, stringResource(Res.string.buscar_cerrar), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurface)
                }
                val sinBorde = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                )
                OutlinedTextField(
                    value = consulta,
                    onValueChange = alCambiar,
                    placeholder = { Text(stringResource(Res.string.buscar_placeholder)) },
                    singleLine = true,
                    colors = sinBorde,
                    modifier = Modifier.weight(1f).focusRequester(foco).onPreviewKeyEvent { e ->
                        if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                        when {
                            e.key == Key.Enter || e.key == Key.NumPadEnter -> { alAnterior(); true }
                            e.key == Key.F3 && e.isShiftPressed -> { alSiguiente(); true }
                            e.key == Key.F3 -> { alAnterior(); true }
                            e.key == Key.Escape -> { alCerrar(); true }
                            else -> false
                        }
                    },
                )
                if (consulta.isBlank()) {
                    IconButton(onClick = alCalendario) {
                        IconoPc(Res.drawable.ic_calendario, stringResource(Res.string.buscar_fecha), tamano = 22.dp)
                    }
                } else {
                    Text(
                        if (total == 0) stringResource(Res.string.buscar_sin_resultados)
                        else stringResource(Res.string.buscar_n_de_m, actual + 1, total),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                    IconButton(onClick = alAnterior, enabled = total > 0 && actual > 0) {
                        IconoPc(
                            Res.drawable.ic_bajar, stringResource(Res.string.buscar_anterior), tamano = 22.dp,
                            modifier = Modifier.rotate(180f),
                            color = if (total > 0 && actual > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    }
                    IconButton(onClick = alSiguiente, enabled = total > 0 && actual < total - 1) {
                        IconoPc(
                            Res.drawable.ic_bajar, stringResource(Res.string.buscar_siguiente), tamano = 22.dp,
                            color = if (total > 0 && actual < total - 1) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                        )
                    }
                }
            }
        }
    }
}

/**
 * El calendario de la búsqueda (§18.5): un día hasta hoy. [alElegir] recibe
 * el día local elegido; quien llama salta al primer mensaje de ese día o al
 * siguiente que haya.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DialogoFechaBusqueda(alCerrar: () -> Unit, alElegir: (DiaLocal) -> Unit) {
    val hoy = remember { diaDeHoy() }
    // El DatePicker habla en milisegundos UTC a medianoche: hoy entero es lo último que se puede elegir.
    val ultimo = remember(hoy) { (diasDesdeEpoca(hoy.anio, hoy.mes, hoy.dia) + 1) * 86_400_000L - 1 }
    val estado = rememberDatePickerState(
        initialSelectedDateMillis = ultimo - 86_399_999L,
        yearRange = 2020..hoy.anio,
        selectableDates = object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean = utcTimeMillis <= ultimo
            override fun isSelectableYear(year: Int): Boolean = year <= hoy.anio
        },
    )
    DatePickerDialog(
        onDismissRequest = alCerrar,
        confirmButton = {
            TextButton(onClick = {
                val ms = estado.selectedDateMillis
                val dia = 86_400_000L
                if (ms != null) alElegir(fechaDeDias(if (ms >= 0) ms / dia else (ms - dia + 1) / dia)) else alCerrar()
            }) { Text(stringResource(Res.string.buscar_fecha_ir)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    ) {
        DatePicker(state = estado)
    }
}
