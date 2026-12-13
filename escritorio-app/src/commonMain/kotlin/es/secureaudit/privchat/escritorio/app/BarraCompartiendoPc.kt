package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono
import es.secureaudit.privchat.escritorio.app.recursos.ic_microfono_tachado
import es.secureaudit.privchat.escritorio.app.recursos.ic_video
import es.secureaudit.privchat.escritorio.app.recursos.ic_video_tachado
import es.secureaudit.privchat.escritorio.app.recursos.llamada_camara
import es.secureaudit.privchat.escritorio.app.recursos.llamada_silenciar
import es.secureaudit.privchat.escritorio.app.recursos.sala_mantener_boton
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_compartiendo
import es.secureaudit.privchat.escritorio.app.recursos.sala_pantalla_dejar
import es.secureaudit.privchat.escritorio.app.recursos.sala_volver_llamada
import org.jetbrains.compose.resources.stringResource

/**
 * La barra flotante de quien comparte (F-C, docs/diseno-vista-llamada.md §3.3; como Teams y Zoom): encima de todo y
 * pequeña, con «Dejar de compartir», el micrófono, la cámara y «Volver a la llamada». Con ella, la ventana de PrivChat
 * se puede minimizar (y entonces lo que se comparte deja de salir en negro) sin perder el control. Ella misma es una
 * ventana de PrivChat: **no se manda** (se oscurece como las demás).
 *
 * El micrófono, como el de la sala: donde se habla manteniendo (el PC sin auriculares), se mantiene pulsado también aquí.
 */
@Composable
internal fun ContenidoBarraCompartiendoPc(
    microAbierto: Boolean,
    mantenerParaHablar: Boolean,
    camara: Boolean,
    puedeCamara: Boolean,
    /** Sin mantener: alterna. Manteniendo: true al pulsar, false al soltar. */
    alMicro: (Boolean) -> Unit,
    alCamara: () -> Unit,
    alDejar: () -> Unit,
    alVolver: () -> Unit,
) {
    Row(
        Modifier.clip(RoundedCornerShape(14.dp)).background(Color(0xF0151B2E)).padding(start = 14.dp, end = 6.dp).testTag("barra-compartiendo"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(RojoColgarPc))
        Spacer(Modifier.width(8.dp))
        Text(stringResource(Res.string.sala_pantalla_compartiendo), style = MaterialTheme.typography.labelMedium, color = Color.White, maxLines = 1)
        Spacer(Modifier.width(6.dp))
        val textoMicro = stringResource(if (mantenerParaHablar) Res.string.sala_mantener_boton else Res.string.llamada_silenciar)
        if (mantenerParaHablar) {
            // Mantener para hablar: mientras se pulsa, abierto.
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(if (microAbierto) VerdeHablaPc.copy(alpha = 0.35f) else Color.Transparent)
                    .pointerInput(Unit) {
                        detectTapGestures(onPress = {
                            alMicro(true)
                            tryAwaitRelease()
                            alMicro(false)
                        })
                    }.testTag("barra-micro"),
                contentAlignment = Alignment.Center,
            ) {
                IconoPc(if (microAbierto) Res.drawable.ic_microfono else Res.drawable.ic_microfono_tachado, textoMicro, tamano = 20.dp, color = Color.White)
            }
        } else {
            IconButton(onClick = { alMicro(!microAbierto) }, modifier = Modifier.testTag("barra-micro")) {
                IconoPc(if (microAbierto) Res.drawable.ic_microfono else Res.drawable.ic_microfono_tachado, textoMicro, tamano = 20.dp, color = Color.White)
            }
        }
        IconButton(onClick = alCamara, enabled = puedeCamara || camara, modifier = Modifier.testTag("barra-camara")) {
            IconoPc(
                if (camara) Res.drawable.ic_video else Res.drawable.ic_video_tachado, stringResource(Res.string.llamada_camara), tamano = 20.dp,
                color = if (puedeCamara || camara) Color.White else Color.White.copy(alpha = 0.4f),
            )
        }
        TextButton(onClick = alDejar, modifier = Modifier.testTag("barra-dejar")) {
            Text(stringResource(Res.string.sala_pantalla_dejar), color = Color(0xFFFF8A80), maxLines = 1)
        }
        TextButton(onClick = alVolver, modifier = Modifier.testTag("barra-volver")) {
            Text(stringResource(Res.string.sala_volver_llamada), color = Color.White, maxLines = 1)
        }
    }
}

/** La barra en su propia ventana, encima de todo (en el PC); en el iPhone, que no comparte, nada. */
@Composable
internal expect fun BarraCompartiendoPc(visible: Boolean, contenido: @Composable () -> Unit)

/** «Volver a la llamada»: la ventana de PrivChat, restaurada y delante. */
internal expect fun volverALaLlamadaPc()
