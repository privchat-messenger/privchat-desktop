@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_candado
import es.secureaudit.privchat.escritorio.app.recursos.ic_escudo
import es.secureaudit.privchat.escritorio.app.recursos.ic_movil
import es.secureaudit.privchat.escritorio.app.recursos.ic_red
import es.secureaudit.privchat.escritorio.app.recursos.ic_verificar
import es.secureaudit.privchat.escritorio.app.recursos.pres_c1
import es.secureaudit.privchat.escritorio.app.recursos.pres_c2
import es.secureaudit.privchat.escritorio.app.recursos.pres_c3
import es.secureaudit.privchat.escritorio.app.recursos.pres_c4
import es.secureaudit.privchat.escritorio.app.recursos.pres_c5
import es.secureaudit.privchat.escritorio.app.recursos.pres_casi_siempre
import es.secureaudit.privchat.escritorio.app.recursos.pres_col_otras
import es.secureaudit.privchat.escritorio.app.recursos.pres_col_privchat
import es.secureaudit.privchat.escritorio.app.recursos.pres_empezar
import es.secureaudit.privchat.escritorio.app.recursos.pres_en_servidor
import es.secureaudit.privchat.escritorio.app.recursos.pres_f1
import es.secureaudit.privchat.escritorio.app.recursos.pres_f2
import es.secureaudit.privchat.escritorio.app.recursos.pres_f3
import es.secureaudit.privchat.escritorio.app.recursos.pres_f4
import es.secureaudit.privchat.escritorio.app.recursos.pres_f5
import es.secureaudit.privchat.escritorio.app.recursos.pres_f6
import es.secureaudit.privchat.escritorio.app.recursos.pres_ninguno
import es.secureaudit.privchat.escritorio.app.recursos.pres_no
import es.secureaudit.privchat.escritorio.app.recursos.pres_no_volver
import es.secureaudit.privchat.escritorio.app.recursos.pres_pocas
import es.secureaudit.privchat.escritorio.app.recursos.pres_saltar
import es.secureaudit.privchat.escritorio.app.recursos.pres_si
import es.secureaudit.privchat.escritorio.app.recursos.pres_siguiente
import es.secureaudit.privchat.escritorio.app.recursos.pres_t1
import es.secureaudit.privchat.escritorio.app.recursos.pres_t2
import es.secureaudit.privchat.escritorio.app.recursos.pres_t3
import es.secureaudit.privchat.escritorio.app.recursos.pres_t4
import es.secureaudit.privchat.escritorio.app.recursos.pres_t5
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * La presentacion de Android (1.18.0), tal cual: cinco paginas que se pasan
 * con el dedo o con «Siguiente», «Saltar», y «No volver a mostrar». La
 * ultima lleva la tabla frente a «las de siempre» y lo que cuesta. En el
 * telefono sale al estrenar; en cualquier sitio, desde Ajustes.
 */
private class Pagina(val icono: DrawableResource, val titulo: StringResource, val cuerpo: StringResource)

private val PAGINAS = listOf(
    Pagina(Res.drawable.ic_red, Res.string.pres_t1, Res.string.pres_c1),
    Pagina(Res.drawable.ic_candado, Res.string.pres_t2, Res.string.pres_c2),
    Pagina(Res.drawable.ic_escudo, Res.string.pres_t3, Res.string.pres_c3),
    Pagina(Res.drawable.ic_movil, Res.string.pres_t4, Res.string.pres_c4),
    Pagina(Res.drawable.ic_verificar, Res.string.pres_t5, Res.string.pres_c5),
)

@Composable
fun PantallaPresentacion(alCerrar: (noVolverAMostrar: Boolean) -> Unit) {
    Dialog(onDismissRequest = { alCerrar(false) }, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        Presentacion(alCerrar)
    }
}

@Composable
private fun Presentacion(alCerrar: (Boolean) -> Unit) {
    val estado = rememberPagerState { PAGINAS.size }
    var noVolver by remember { mutableStateOf(true) }
    val ambito = rememberCoroutineScope()
    val ultima = estado.currentPage == PAGINAS.size - 1
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        // La zona segura del iPhone: «Saltar» no queda bajo la barra de estado (O62).
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { alCerrar(noVolver) }) { Text(stringResource(Res.string.pres_saltar)) }
            }
            HorizontalPager(state = estado, modifier = Modifier.weight(1f).fillMaxWidth()) { i ->
                PaginaPresentacion(PAGINAS[i], conTabla = i == PAGINAS.size - 1)
            }
            Row(
                Modifier.align(Alignment.CenterHorizontally).padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                repeat(PAGINAS.size) { i ->
                    Box(
                        Modifier
                            .size(if (i == estado.currentPage) 10.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (i == estado.currentPage) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
                            ),
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = noVolver, onCheckedChange = { noVolver = it })
                Text(stringResource(Res.string.pres_no_volver), style = MaterialTheme.typography.bodyMedium)
            }
            Button(
                onClick = {
                    if (ultima) alCerrar(noVolver) else ambito.launch { estado.animateScrollToPage(estado.currentPage + 1) }
                },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            ) {
                Text(stringResource(if (ultima) Res.string.pres_empezar else Res.string.pres_siguiente))
            }
        }
    }
}

@Composable
private fun PaginaPresentacion(pagina: Pagina, conTabla: Boolean) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.size(84.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            IconoPc(pagina.icono, stringResource(pagina.titulo), Modifier.size(42.dp))
        }
        Spacer(Modifier.height(22.dp))
        Text(
            stringResource(pagina.titulo),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(14.dp))
        if (conTabla) {
            TablaFrenteALasDeSiempre()
            Spacer(Modifier.height(14.dp))
        }
        Text(
            stringResource(pagina.cuerpo),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
    }
}

/** La tabla honesta: cada casilla es verdad para PrivChat y, en general, para las grandes. */
@Composable
private fun TablaFrenteALasDeSiempre() {
    val filas = listOf(
        Triple(Res.string.pres_f1, Res.string.pres_no, Res.string.pres_si),
        Triple(Res.string.pres_f2, Res.string.pres_no, Res.string.pres_si),
        Triple(Res.string.pres_f3, Res.string.pres_no, Res.string.pres_casi_siempre),
        Triple(Res.string.pres_f4, Res.string.pres_ninguno, Res.string.pres_en_servidor),
        Triple(Res.string.pres_f5, Res.string.pres_si, Res.string.pres_pocas),
        Triple(Res.string.pres_f6, Res.string.pres_si, Res.string.pres_no),
    )
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(12.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Spacer(Modifier.weight(1.5f))
            Text(
                stringResource(Res.string.pres_col_privchat),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(Res.string.pres_col_otras),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
        }
        for ((fila, nuestro, suyo) in filas) {
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(fila), style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1.5f))
                Text(
                    stringResource(nuestro),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                Text(
                    stringResource(suyo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
