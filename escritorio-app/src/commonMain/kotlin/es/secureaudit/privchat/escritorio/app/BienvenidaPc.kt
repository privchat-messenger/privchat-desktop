package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.contacts_paste_invitation
import es.secureaudit.privchat.escritorio.app.recursos.copia_restaurar
import es.secureaudit.privchat.escritorio.app.recursos.ic_anadir_persona
import es.secureaudit.privchat.escritorio.app.recursos.ic_canal
import es.secureaudit.privchat.escritorio.app.recursos.ic_compartir
import es.secureaudit.privchat.escritorio.app.recursos.ic_copiar
import es.secureaudit.privchat.escritorio.app.recursos.ic_guardar
import es.secureaudit.privchat.escritorio.app.recursos.ic_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.ic_movil
import es.secureaudit.privchat.escritorio.app.recursos.ic_unirse
import es.secureaudit.privchat.escritorio.app.recursos.ilustracion_lista_vacia_fondo
import es.secureaudit.privchat.escritorio.app.recursos.ilustracion_lista_vacia_trazo
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_crear_canal
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_enlace
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_escanear
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_grupo_anadir
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_grupo_canales
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_grupo_restaurar
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_texto
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_titulo
import es.secureaudit.privchat.escritorio.app.recursos.lista_vacia_unirse_canal
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * **La lista vacía**, la de Android (`EmptyContacts` en ui/ContactsScreen.kt,
 * revisión 13-11, O49): los mismos textos, iconos, ilustración y medidas. Una
 * cabecera que explica en dos líneas por qué hace falta una invitación, y las
 * acciones agrupadas por intención con el MISMO botón (ancho, alto e icono
 * iguales); solo «Escanear» va relleno, los demás con borde.
 *
 * El tercer grupo, «¿Ya usabas PrivChat?» con «Restaurar de una copia o de
 * una mudanza», lo pidió el usuario el 13-11 como en Android. [alRestaurar]
 * null lo oculta. Si la raíz da [LocalRestaurarEnUnPaso] (O76), el botón abre
 * aquí mismo el diálogo de restaurar y la raíz sustituye esta identidad vacía
 * por lo elegido, en un paso; [alRestaurar] queda para cuando no lo da.
 *
 * En el teléfono, como Android: desde arriba y con scroll. En el panel del PC,
 * centrado en vertical cuando cabe. Sin alturas fijas: con la letra grande o
 * en ruso los textos crecen y los botones con ellos.
 */
@Composable
internal fun BienvenidaVacia(
    alEscanear: () -> Unit,
    alPegar: () -> Unit,
    alEnlace: () -> Unit,
    alCrearCanal: () -> Unit,
    alUnirseCanal: () -> Unit,
    alRestaurar: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val enUnPaso = LocalRestaurarEnUnPaso.current
    var restaurando by remember { mutableStateOf(false) }
    BoxWithConstraints(modifier.fillMaxSize()) {
        val alto = maxHeight
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                .let { if (enTelefono) it else it.heightIn(min = alto) }
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (enTelefono) Arrangement.Top else Arrangement.Center,
        ) {
            // La ilustración de Android: dos capas de 144 × 120 teñidas con el
            // tema (la mancha en primaryContainer y el trazo en primary). Es
            // decorativa: el título ya lo dice todo.
            Box(Modifier.size(width = 144.dp, height = 120.dp), contentAlignment = Alignment.Center) {
                Icon(
                    painterResource(Res.drawable.ilustracion_lista_vacia_fondo), contentDescription = null,
                    tint = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.fillMaxSize(),
                )
                Icon(
                    painterResource(Res.drawable.ilustracion_lista_vacia_trazo), contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary, modifier = Modifier.fillMaxSize(),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(Res.string.lista_vacia_titulo),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(Res.string.lista_vacia_texto),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GrupoBienvenida(Res.drawable.ic_anadir_persona, stringResource(Res.string.lista_vacia_grupo_anadir)) {
                AccionBienvenida(Res.drawable.ic_invitacion, stringResource(Res.string.lista_vacia_escanear), principal = true, alPulsar = alEscanear)
                AccionBienvenida(Res.drawable.ic_copiar, stringResource(Res.string.contacts_paste_invitation), alPulsar = alPegar)
                AccionBienvenida(Res.drawable.ic_compartir, stringResource(Res.string.lista_vacia_enlace), alPulsar = alEnlace)
            }
            // Los canales no necesitan contactos: el arranque también es suyo.
            GrupoBienvenida(Res.drawable.ic_canal, stringResource(Res.string.lista_vacia_grupo_canales)) {
                AccionBienvenida(Res.drawable.ic_canal, stringResource(Res.string.lista_vacia_crear_canal), alPulsar = alCrearCanal)
                AccionBienvenida(Res.drawable.ic_unirse, stringResource(Res.string.lista_vacia_unirse_canal), alPulsar = alUnirseCanal)
            }
            if (alRestaurar != null) {
                GrupoBienvenida(Res.drawable.ic_movil, stringResource(Res.string.lista_vacia_grupo_restaurar)) {
                    AccionBienvenida(
                        Res.drawable.ic_guardar, stringResource(Res.string.copia_restaurar),
                        alPulsar = if (enUnPaso != null) ({ restaurando = true }) else alRestaurar,
                    )
                }
            }
        }
    }
    if (restaurando && enUnPaso != null) {
        DialogoRestaurarCopia(enUnPaso.dir, enUnPaso.dispositivo, alAbrir = {}, enUnPaso = enUnPaso) { restaurando = false }
    }
}

/**
 * «Restaurar» desde la bienvenida en un paso (O76 de docs/diseno-apariencia.md).
 * Restaurar pide un perfil sin identidad (`restaurarEnLimpio`,
 * `importarMudanzaEnLimpio`), y la de la bienvenida es una recién creada y
 * vacía. Como Android desde la lista vacía (`AppServices.factoryReset` y
 * después colocar), quien la sustituye es la raíz, que es quien puede cerrar
 * la sesión abierta y abrir la nueva: el diálogo le pasa lo elegido en
 * [pedir] y se cierra.
 */
internal class RestaurarEnUnPaso(
    /** La carpeta del perfil abierto, que es donde se colocará. */
    val dir: Fichero,
    /** El sellado del aparato (iPhone), o null en un PC (frase de desbloqueo nueva). */
    val dispositivo: Sellado?,
    val pedir: (PeticionRestaurar) -> Unit,
)

/**
 * Lo elegido en el diálogo: [colocar] escribe la copia o la mudanza en una
 * carpeta sin perfil y abre el almacén (bloquea: desde IO); [alFinal], en el
 * hilo que pinta al acabar, bien o mal (en el iPhone borra la copia que hizo
 * el selector de ficheros).
 */
internal class PeticionRestaurar(
    val esMudanza: Boolean,
    val colocar: (dir: Fichero, dispositivo: Sellado?) -> AlmacenEscritorio,
    val alFinal: () -> Unit,
)

/** Lo pone la raíz con la sesión abierta (no en la demostración); null = el camino de antes. */
internal val LocalRestaurarEnUnPaso = staticCompositionLocalOf<RestaurarEnUnPaso?> { null }

/** Un grupo de acciones: título breve con icono (los dos en primary) y sus botones debajo, como `GrupoBienvenida`. */
@Composable
private fun GrupoBienvenida(icono: DrawableResource, titulo: String, botones: @Composable ColumnScope.() -> Unit) {
    Spacer(Modifier.height(24.dp))
    Column(Modifier.fillMaxWidth().widthIn(max = 480.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.semantics { heading() }, verticalAlignment = Alignment.CenterVertically) {
            IconoDeBienvenida(icono, 18.dp, MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text(titulo, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }
        botones()
    }
}

/**
 * Un botón de la bienvenida, como `AccionBienvenida`: a ancho completo, de al
 * menos 52 dp, con su icono a la izquierda. El principal relleno; los demás
 * con borde. El texto parte por palabras si la letra es grande.
 */
@Composable
private fun AccionBienvenida(icono: DrawableResource, texto: String, principal: Boolean = false, alPulsar: () -> Unit) {
    val forma = Modifier.fillMaxWidth().heightIn(min = 52.dp)
    val relleno = PaddingValues(horizontal = 16.dp, vertical = 10.dp)
    val dentro: @Composable RowScope.() -> Unit = {
        IconoDeBienvenida(icono, 20.dp, LocalContentColor.current)
        Spacer(Modifier.width(12.dp))
        Text(texto, modifier = Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
    }
    if (principal) {
        Button(onClick = alPulsar, modifier = forma, contentPadding = relleno, content = dentro)
    } else {
        OutlinedButton(onClick = alPulsar, modifier = forma, contentPadding = relleno, content = dentro)
    }
}

/** El icono sin descripción (el texto de al lado ya lo dice), como `IconoDecorativo` de Android. */
@Composable
private fun IconoDeBienvenida(icono: DrawableResource, tamano: Dp, tinte: androidx.compose.ui.graphics.Color) {
    Icon(painterResource(icono), contentDescription = null, modifier = Modifier.size(tamano), tint = tinte)
}
