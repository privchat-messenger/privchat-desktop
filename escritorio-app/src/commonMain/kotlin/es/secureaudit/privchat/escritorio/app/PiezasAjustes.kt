package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.ic_atras
import es.secureaudit.privchat.escritorio.app.recursos.volver
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/*
 * Las piezas de las pantallas de opciones, copiadas de Android con sus medidas
 * (docs/diseno-apariencia.md §3.1, fase 1). Hasta la 1.18.x el escritorio y el
 * iPhone pintaban los Ajustes como texto suelto sobre el fondo; Android los
 * pinta en tarjetas, y la diferencia era lo que «daba pena» (usuario, 12-11).
 * Cada pieza dice de dónde viene: si Android cambia la suya, se cambia esta.
 */

/** `app/.../ui/Components.kt` `Card`: fondo `surfaceContainer`, esquinas de 16 y márgenes de 16. */
@Composable
internal fun Tarjeta(modifier: Modifier = Modifier, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(16.dp))
            .padding(16.dp),
        content = contenido,
    )
}

/** El hueco entre tarjetas de Android (`Spacer(Modifier.height(12.dp))`). */
@Composable
internal fun EspacioEntreTarjetas() {
    Spacer(Modifier.height(12.dp))
}

/** El título dentro de una tarjeta (`titleSmall` y 6 dp, como en `AjustesPrivacidad.kt`). */
@Composable
internal fun TituloTarjeta(texto: String) {
    Text(texto, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(6.dp))
}

/**
 * `app/.../ui/Components.kt` `SectionLabel`: MAYÚSCULAS, `labelSmall`, gris y
 * con 1 sp de espaciado; con icono, de 14 dp delante y del mismo color.
 */
@Composable
internal fun EtiquetaSeccion(texto: String, icono: DrawableResource? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (icono != null) {
            IconoPc(icono, "", tamano = 14.dp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.width(6.dp))
        }
        Text(
            texto.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            letterSpacing = 1.sp,
        )
    }
}

/**
 * La explicación pegada bajo una fila de Android (`bodySmall` gris, sin hueco
 * encima). [Explicacion] deja 4 dp antes: sirve para textos sueltos.
 */
@Composable
internal fun Pista(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** La letra pequeña de Android (`labelSmall` gris): lo que cuesta o lo que no se promete. */
@Composable
internal fun Salvedad(texto: String, error: Boolean = false) {
    Text(
        texto,
        style = MaterialTheme.typography.labelSmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Las fichas de Android (`FilterChip` separados 6 dp): el tema, los plazos… */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> FichasOpcion(opciones: List<Pair<T, String>>, elegida: T, alElegir: (T) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for ((valor, etiqueta) in opciones) {
            FilterChip(
                selected = valor == elegida,
                onClick = { if (valor != elegida) alElegir(valor) },
                label = { Text(etiqueta) },
            )
        }
    }
}

/**
 * `BotonAtras` de Android: la flecha de 24 dp en el color del texto (fase 1).
 * Una sola pieza para la barra del PC ([MarcoOpcionesPc]) y la del teléfono
 * ([PaginaTelefono]).
 */
@Composable
internal fun BotonAtras(alVolver: () -> Unit) {
    IconButton(onClick = alVolver) {
        IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver), tamano = 24.dp, color = MaterialTheme.colorScheme.onSurface)
    }
}

/**
 * El marco de las pantallas de opciones en el PC (Ajustes, Mi identidad): una
 * ventana sobre la principal de 640 dp de ancho y todo el alto que haya (hasta
 * 760), con el fondo `background` para que las tarjetas se distingan como en
 * Android, la barra de arriba como la `TopAppBar` de Android (← y el título) y
 * «Cerrar» abajo. El `AlertDialog` de Material no sirve: tiene un tope fijo de
 * 560 dp de ancho y pinta su fondo con el mismo tono que las tarjetas.
 */
@Composable
internal fun MarcoOpcionesPc(
    titulo: String,
    /** null en la primera página: entonces no hay flecha. */
    alVolver: (() -> Unit)?,
    alCerrar: () -> Unit,
    /** Píxeles que bajar al abrir (solo capturas). */
    desplazamientoInicial: Int = 0,
    /** Lo que se queda fijo bajo la barra, fuera de lo que se desplaza (la muestra de Apariencia, O35). */
    fijo: (@Composable () -> Unit)? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .heightIn(max = 760.dp)
                .fillMaxHeight(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .height(56.dp)
                        .padding(horizontal = if (alVolver != null) 4.dp else 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (alVolver != null) {
                        BotonAtras(alVolver)
                        Spacer(Modifier.width(4.dp))
                    }
                    Text(
                        titulo,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (fijo != null) {
                    Box(Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp)) { fijo() }
                }
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState(desplazamientoInicial)).padding(16.dp),
                    content = contenido,
                )
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
                }
            }
        }
    }
}

/**
 * Una tarjeta que lleva a otra página (Mi Buzón y la Malla en
 * `AjustesSinInternet.kt`): etiqueta, una línea de qué es y el botón.
 */
@Composable
internal fun TarjetaAcceso(titulo: String, texto: String, boton: String, activa: Boolean = true, alAbrir: () -> Unit) {
    Tarjeta {
        EtiquetaSeccion(titulo)
        Spacer(Modifier.height(4.dp))
        Text(texto, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton(onClick = alAbrir, enabled = activa) { Text(boton) }
    }
}
