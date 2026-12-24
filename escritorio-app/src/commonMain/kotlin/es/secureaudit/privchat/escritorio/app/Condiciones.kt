@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_condiciones
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_soporte
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_soporte_texto
import es.secureaudit.privchat.escritorio.app.recursos.ajustes_soporte_web
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_1
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_2
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_3
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_4
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_5
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_6
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_aceptar
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_intro
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_pie
import es.secureaudit.privchat.escritorio.app.recursos.condiciones_titulo
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_asunto
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_cuerpo_nota
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_cuerpo_paso
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_cuerpo_que
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_tipo_canal
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_tipo_contacto
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_tipo_grupo
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_tipo_historia
import es.secureaudit.privchat.escritorio.app.recursos.denuncia_tipo_otro
import es.secureaudit.privchat.escritorio.app.recursos.denunciar_cortar
import es.secureaudit.privchat.escritorio.app.recursos.denunciar_escribir
import es.secureaudit.privchat.escritorio.app.recursos.denunciar_texto
import es.secureaudit.privchat.escritorio.app.recursos.denunciar_titulo
import es.secureaudit.privchat.escritorio.app.recursos.web_soporte
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import es.secureaudit.privchat.escritorio.enPrivChatLive
import es.secureaudit.privchat.escritorio.app.recursos.no_disponible

/**
 * Lo que la pauta 1.2 de la App Store pide a una app donde la gente publica
 * (rechazos de macOS del 20-09 y del 02-10-2026), hecho sin tocar el modelo
 * de amenazas: las condiciones de uso que hay que aceptar antes de entrar,
 * «Denunciar» en los menus y el contacto dentro de la app.
 *
 * Nada de esto anade un servidor ni manda nada por su cuenta. La denuncia es
 * un borrador de correo que la persona ve entero antes de enviarlo: PrivChat
 * no puede leer lo que denuncia, asi que solo nos llega lo que ella escriba.
 */
const val CORREO_SOPORTE = "privchat.wiki@proton.me"

private val PUNTOS = listOf(
    Res.string.condiciones_1,
    Res.string.condiciones_2,
    Res.string.condiciones_3,
    Res.string.condiciones_4,
    Res.string.condiciones_5,
    Res.string.condiciones_6,
)

/**
 * Las condiciones a pantalla completa. Con [soloLectura] apagado es la puerta
 * del primer arranque: no se puede cerrar de otra forma que aceptando (en un
 * PC queda cerrar la ventana, que es no usar la app). Encendido, es la misma
 * pantalla abierta desde Ajustes, con «Cerrar».
 */
@Composable
fun PantallaCondiciones(soloLectura: Boolean, alCerrar: () -> Unit) {
    Dialog(
        onDismissRequest = { if (soloLectura) alCerrar() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            usePlatformInsets = false,
            dismissOnBackPress = soloLectura,
            dismissOnClickOutside = false,
        ),
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            // La zona segura del iPhone: nada bajo la barra de estado (O62).
            Box(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 640.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp)) {
                    Text(
                        stringResource(Res.string.condiciones_titulo),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(stringResource(Res.string.condiciones_intro), style = MaterialTheme.typography.bodyLarge)
                        for (punto in PUNTOS) {
                            Text(
                                // El 4 lleva la direccion de contacto; a los demas el argumento les sobra.
                                conTitulo(stringResource(punto, CORREO_SOPORTE), MaterialTheme.colorScheme.onSurface),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    if (!soloLectura) {
                        Text(
                            stringResource(Res.string.condiciones_pie),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                    Button(onClick = alCerrar, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(if (soloLectura) Res.string.cerrar else Res.string.condiciones_aceptar))
                    }
                }
            }
        }
    }
}

/**
 * Cada punto es «Titulo. Cuerpo» en una sola cadena (asi el traductor ve la
 * frase entera): el titulo, hasta el primer punto, va en negrita. En chino el
 * punto es «。».
 */
private fun conTitulo(texto: String, colorTitulo: Color): AnnotatedString {
    val corte = listOf(texto.indexOf(". "), texto.indexOf("。")).filter { it >= 0 }.minOrNull()
        ?: return AnnotatedString(texto)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = colorTitulo)) { append(texto.substring(0, corte + 1)) }
        append(texto.substring(corte + 1))
    }
}

/** Que se denuncia: solo cambia una palabra del borrador. */
enum class QueSeDenuncia(internal val nombre: StringResource) {
    CONTACTO(Res.string.denuncia_tipo_contacto),
    GRUPO(Res.string.denuncia_tipo_grupo),
    CANAL(Res.string.denuncia_tipo_canal),
    HISTORIA(Res.string.denuncia_tipo_historia),
    OTRO(Res.string.denuncia_tipo_otro),
}

/**
 * «Denunciar»: cuenta la verdad (no vemos el contenido, la denuncia es un
 * correo que escribe la persona) y ofrece al lado lo que SI corta el abuso en
 * el acto y en este aparato: [cortar] es el rotulo de esa accion (bloquear,
 * salir del grupo, dejar el canal, no ver sus historias) y [alCortar] la abre
 * con su confirmacion de siempre. Sin ellos solo queda el correo.
 */
@Composable
fun DialogoDenunciar(
    que: QueSeDenuncia,
    alCerrar: () -> Unit,
    cortar: String? = null,
    alCortar: (() -> Unit)? = null,
) {
    val asunto = stringResource(Res.string.denuncia_asunto)
    val cuerpo = listOf(
        stringResource(Res.string.denuncia_cuerpo_que, stringResource(que.nombre)),
        "",
        stringResource(Res.string.denuncia_cuerpo_paso),
        "",
        "",
        "",
        stringResource(Res.string.denuncia_cuerpo_nota),
    ).joinToString("\n")
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.denunciar_titulo)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                SelectionContainer {
                    Text(stringResource(Res.string.denunciar_texto, CORREO_SOPORTE), style = MaterialTheme.typography.bodyMedium)
                }
                if (cortar != null && alCortar != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        stringResource(Res.string.denunciar_cortar),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    TextButton(onClick = { alCerrar(); alCortar() }) {
                        Text(cortar, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            // PrivChat Live no lleva programa de correo (P22): la dirección sigue a la vista para copiarla.
            if (enPrivChatLive) TextButton(onClick = {}, enabled = false) { Text(stringResource(Res.string.no_disponible)) }
            else TextButton(onClick = {
                abrirEnlace(enlaceDeCorreo(CORREO_SOPORTE, asunto, cuerpo))
                alCerrar()
            }) { Text(stringResource(Res.string.denunciar_escribir)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * El grupo «Soporte y denuncias» de Ajustes: la direccion a la vista (se
 * puede seleccionar y copiar), las condiciones, la pagina de soporte y la
 * denuncia que no nace de ningun chat.
 */
@Composable
internal fun SeccionSoporte() {
    var condiciones by remember { mutableStateOf(false) }
    var denunciando by remember { mutableStateOf(false) }
    var soporteEnQr by remember { mutableStateOf(false) }
    val soporte = stringResource(Res.string.web_soporte)
    // Sin rótulo: el grupo ya se llama así (`SoporteYDenuncias` de Android tampoco lo lleva).
    SelectionContainer {
        Text(
            stringResource(Res.string.ajustes_soporte_texto, CORREO_SOPORTE),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    Spacer(Modifier.height(4.dp))
    Column {
        TextButton(onClick = { denunciando = true }) { Text(stringResource(Res.string.denunciar_titulo)) }
        // PrivChat Live no lleva navegador (P22): la dirección, como QR para el teléfono (L51).
        TextButton(onClick = { if (enPrivChatLive) soporteEnQr = true else abrirEnlace(soporte) }) {
            Text(stringResource(Res.string.ajustes_soporte_web))
        }
        TextButton(onClick = { condiciones = true }) { Text(stringResource(Res.string.ajustes_condiciones)) }
    }
    if (condiciones) PantallaCondiciones(soloLectura = true) { condiciones = false }
    if (soporteEnQr) AvisoEnlacePc(soporte) { soporteEnQr = false }
    if (denunciando) DialogoDenunciar(QueSeDenuncia.OTRO, alCerrar = { denunciando = false })
}

/**
 * `mailto:` con asunto y cuerpo. Se codifica a mano (UTF-8, todo lo que no sea
 * letra, cifra o `-._~` como `%XX`) porque el codigo comun no tiene
 * `URLEncoder`, y porque el de Java pone `+` en los espacios, que un programa
 * de correo ensena tal cual.
 */
internal fun enlaceDeCorreo(direccion: String, asunto: String, cuerpo: String): String =
    "mailto:$direccion?subject=${porCiento(asunto)}&body=${porCiento(cuerpo.replace("\n", "\r\n"))}"

internal fun porCiento(texto: String): String {
    val salida = StringBuilder()
    for (octeto in texto.encodeToByteArray()) {
        val c = octeto.toInt() and 0xFF
        val libre = c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code ||
            c == '-'.code || c == '.'.code || c == '_'.code || c == '~'.code
        if (libre) {
            salida.append(c.toChar())
        } else {
            salida.append('%').append(HEX[c shr 4]).append(HEX[c and 0x0F])
        }
    }
    return salida.toString()
}

private const val HEX = "0123456789ABCDEF"
