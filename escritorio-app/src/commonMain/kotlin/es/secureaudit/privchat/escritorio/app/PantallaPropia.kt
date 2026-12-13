package es.secureaudit.privchat.escritorio.app

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.stringResource

/**
 * El latido del círculo de [PantallaPropia]: crece hasta [escala] y vuelve,
 * [ms] cada medio ciclo, sin parar. Con animaciones reducidas (Ajustes →
 * Apariencia o el sistema) se queda quieto, como en Android.
 */
internal data class Latido(val escala: Float, val ms: Int) {
    companion object {
        /** El radar de «En persona» mientras busca (`EnPersonaPantalla.kt`, `Radar`). */
        val RADAR = Latido(1.08f, 900)

        /** El sello del paquete mientras se prepara (`PaqueteUi.kt`, `Sello`). */
        val SELLO = Latido(1.06f, 1400)
    }
}

/**
 * La forma de las pantallas propias de Android (`MiBuzonPantalla.kt`,
 * `MallaPantalla.kt`, `MapasAjustesUi.kt`, `MonederoUi.kt`,
 * `EnPersonaPantalla.kt`): «Cerrar» arriba a la derecha, el icono en su
 * círculo (más lleno cuando la cosa está en marcha), el título
 * `headlineSmall`, lo que es, y debajo las tarjetas; abajo, si lo hay, el
 * botón grande fijo. O37 de docs/diseno-apariencia.md: «aunque sea solo el
 * icono, debe estar en todas igual».
 *
 * En el iPhone ocupa la pantalla entera, como en Android. En el PC es una
 * ventana del tamaño del marco de Ajustes ([MarcoOpcionesPc]), con lo mismo
 * dentro.
 */
@Composable
internal fun PantallaPropia(
    icono: DrawableResource,
    titulo: String,
    resumen: String?,
    alCerrar: () -> Unit,
    /** En marcha: el círculo se ve más lleno (0,26 frente a 0,14, como en Android). */
    activo: Boolean = false,
    /** El círculo: 96 dp con icono de 48 en casi todas; 80 y 40 en el Monedero. */
    tamCirculo: Dp = 96.dp,
    tamIcono: Dp = 48.dp,
    /** Alfa fijo del círculo (el Monedero usa 0,18 siempre); null: según [activo]. */
    alfa: Float? = null,
    /** El botón grande de abajo, fuera de lo que se desplaza (Emparejar, Encender…). */
    pie: (@Composable ColumnScope.() -> Unit)? = null,
    /** El círculo late ([Latido.RADAR], [Latido.SELLO]); null: quieto. */
    latido: Latido? = null,
    /** Color del icono (`onSurfaceVariant` para el radar apagado); null: `primary`. */
    colorIcono: Color? = null,
    /** Color de [resumen] (`primary` con el enlace hecho); null: `onSurfaceVariant`. */
    colorResumen: Color? = null,
    /** Texto del botón de arriba («Cancelar» en el paquete hasta guardarlo); null: «Cerrar». */
    textoCerrar: String? = null,
    contenido: @Composable ColumnScope.() -> Unit,
) {
    val dentro: @Composable () -> Unit = {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = alCerrar) { Text(textoCerrar ?: stringResource(Res.string.cerrar)) }
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CabeceraPropia(icono, titulo, resumen, activo, tamCirculo, tamIcono, alfa, latido, colorIcono, colorResumen)
                Spacer(Modifier.height(18.dp))
                contenido()
                Spacer(Modifier.height(16.dp))
            }
            if (pie != null) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp), content = pie)
            }
        }
    }
    if (enTelefono) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) { dentro() }
        }
    } else {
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
            ) { dentro() }
        }
    }
}

/** El icono en su círculo, el título y lo que es: la cabecera de [PantallaPropia]. */
@Composable
internal fun CabeceraPropia(
    icono: DrawableResource,
    titulo: String,
    resumen: String?,
    activo: Boolean = false,
    tamCirculo: Dp = 96.dp,
    tamIcono: Dp = 48.dp,
    alfa: Float? = null,
    latido: Latido? = null,
    colorIcono: Color? = null,
    colorResumen: Color? = null,
) {
    // Sin latido, o con animaciones reducidas, no se crea la transición: nada pide fotogramas.
    val escala = if (latido != null && !animacionesReducidas()) {
        val pulso = rememberInfiniteTransition(label = "latido")
        val e by pulso.animateFloat(
            initialValue = 1f,
            targetValue = latido.escala,
            animationSpec = infiniteRepeatable(tween(latido.ms), RepeatMode.Reverse),
            label = "escala",
        )
        e
    } else {
        1f
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(tamCirculo).scale(escala).clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = alfa ?: if (activo) 0.26f else 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            IconoPc(icono, "", tamano = tamIcono, color = colorIcono ?: MaterialTheme.colorScheme.primary)
        }
        Spacer(Modifier.height(14.dp))
        Text(titulo, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (resumen != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                resumen,
                style = MaterialTheme.typography.bodyMedium,
                color = colorResumen ?: MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * La tarjeta de las pantallas propias de Android (`TarjetaBuzon`,
 * `TarjetaMapas`…): `surfaceContainer`, esquinas de 16, 14 de relleno y el
 * título `titleSmall` en seminegrita.
 */
@Composable
internal fun TarjetaPropia(titulo: String?, contenido: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(14.dp),
    ) {
        if (titulo != null) {
            Text(titulo, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
        }
        contenido()
    }
}
