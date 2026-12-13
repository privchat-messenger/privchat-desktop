package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_fijado
import es.secureaudit.privchat.escritorio.app.recursos.ic_mas
import es.secureaudit.privchat.escritorio.app.recursos.ic_temporizador
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource

/**
 * Los iconos de la ventana: **los mismos ficheros que la app**.
 *
 * La regla de la casa (`docs/guia-iconos.md`) es **cero caracteres-icono**, y
 * no es estética. Un «⋯» o un «📌» dependen de la fuente que tenga instalada
 * cada máquina: cambian de dibujo, a veces no están y sale un cuadrado, no se
 * pueden teñir, y un lector de pantalla los lee en voz alta como lo que son.
 *
 * Antes aquí había tres trazos dibujados a mano porque no había nada más. Ya no
 * hace falta: Compose Multiplatform lee **el formato de vector de Android tal
 * cual**, así que los 53 iconos de `app/src/main/res/drawable` viajan a
 * `composeResources/drawable` sin tocar un solo trazo. Eso importa más de lo que
 * parece: un icono que significa «verificado» tiene que ser **el mismo dibujo**
 * en el teléfono y en el PC, o son dos señales distintas para lo mismo.
 *
 * Los ficheros vienen con el trazo en blanco; el color lo pone el tema al
 * pintarlos, con [Icon] y su `tint`. Por eso nunca se dibujan con un color
 * dentro: el rojo de «esto no se deshace» y el verde de «verificado» los decide
 * la paleta, en un sitio.
 */
@Composable
fun IconoPc(
    recurso: DrawableResource,
    descripcion: String,
    modifier: Modifier = Modifier,
    tamano: Dp = 20.dp,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Icon(
        painter = painterResource(recurso),
        contentDescription = descripcion,
        modifier = modifier.size(tamano),
        tint = color,
    )
}

/**
 * Lo de dentro de un botón de texto: **su icono y su nombre**, como «Mi
 * identidad» y «Ajustes» (08-11-2026: Buscar, Opciones,
 * Adjuntar, Programar envío y Ver mi dirección eran solo texto). El icono es
 * decorativo (el nombre ya lo lee el lector de pantalla) y se apaga con el
 * botón cuando no se puede pulsar.
 */
@Composable
fun RowScope.IconoYTexto(
    icono: DrawableResource,
    texto: String,
    activo: Boolean = true,
    estilo: TextStyle = MaterialTheme.typography.labelLarge,
) {
    IconoPc(
        icono, "", tamano = 18.dp,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = if (activo) 1f else 0.38f),
    )
    Spacer(Modifier.width(6.dp))
    Text(texto, style = estilo)
}

/** Los tres puntos de «más opciones». */
@Composable
fun IconoOpciones(
    descripcion: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) = IconoPc(Res.drawable.ic_mas, descripcion, modifier, color = color)

/** La chincheta de «fijado». */
@Composable
fun IconoFijado(
    descripcion: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) = IconoPc(Res.drawable.ic_fijado, descripcion, modifier, tamano = 14.dp, color = color)

/**
 * «Pendiente»: el mismo reloj de arena que en el teléfono.
 *
 * Antes era un círculo relleno, que no quiere decir nada por sí solo. El de la
 * app dice «esto está esperando», que es lo que pasa.
 */
@Composable
fun IconoPendiente(
    descripcion: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
) = IconoPc(Res.drawable.ic_temporizador, descripcion, modifier, tamano = 14.dp, color = color)
