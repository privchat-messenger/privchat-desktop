@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.copied
import es.secureaudit.privchat.escritorio.app.recursos.donate_btc_explanation
import es.secureaudit.privchat.escritorio.app.recursos.donate_btc_title
import es.secureaudit.privchat.escritorio.app.recursos.donate_copy
import es.secureaudit.privchat.escritorio.app.recursos.donate_fingerprint
import es.secureaudit.privchat.escritorio.app.recursos.donate_fingerprint_check
import es.secureaudit.privchat.escritorio.app.recursos.donate_intro
import es.secureaudit.privchat.escritorio.app.recursos.donate_show_qr
import es.secureaudit.privchat.escritorio.app.recursos.donate_title
import es.secureaudit.privchat.escritorio.app.recursos.donate_verify_explanation
import es.secureaudit.privchat.escritorio.app.recursos.donate_verify_title
import es.secureaudit.privchat.escritorio.app.recursos.donate_why_no_plain_btc
import es.secureaudit.privchat.escritorio.app.recursos.donate_why_no_plain_btc_explanation
import es.secureaudit.privchat.escritorio.app.recursos.donate_xmr_explanation
import es.secureaudit.privchat.escritorio.app.recursos.donate_xmr_title
import org.jetbrains.compose.resources.stringResource

/*
 * Donaciones, calcadas de la app: solo Monero y Bitcoin con Silent Payments,
 * y esa eleccion es el contenido de la pantalla (una direccion normal en una
 * cadena publica dejaria a la vista quien ha donado a una app de mensajeria
 * cifrada, que es justo la lista que esta app existe para no crear). Las
 * direcciones y sus huellas son las MISMAS que en Android: si alguien
 * recompila el programa con otras, la huella no coincide con privchat.wiki.
 */

private const val XMR =
    "45hRduLUQD5Ek4qGgHTuWAZnncwroMET1WsLUDC9AF6DNSt5qMP1Fk7WUsN4EwzJdA1ypfL7TtJQQ8uqutAJWwJy5jzp8Pa"
private const val BTC =
    "sp1qqf2jvtz0k7rsy7f0cka9ejz6e4lmakz6v9zgae02ks0qpck3a6dxzqn73fp9gj6y632q8th2nfv2lv7rua49s5unzjpau3ahp29ssw689vwu9ksy"
private const val HUELLA_XMR = "1D63 68D5 7653 1887"
private const val HUELLA_BTC = "63BB FA03 F806 BC55"

@Composable
fun PantallaDonar(alCerrar: () -> Unit) {
    var qr by remember { mutableStateOf<Pair<String, String>?>(null) }
    var copiado by remember { mutableStateOf<String?>(null) }
    val portapapeles = LocalClipboardManager.current
    val tituloXmr = stringResource(Res.string.donate_xmr_title)
    val tituloBtc = stringResource(Res.string.donate_btc_title)
    // Como `DonateScreen.kt` (revisión 13-11, O61 y O62): barra con «Atrás» y
    // el título en seminegrita, una tarjeta por moneda y otra para «Por qué
    // no BTC» y «Verificar», con lo que hay que comprobar en rojo. La barra
    // ya respeta la zona segura del iPhone.
    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false, usePlatformInsets = false)) {
        PaginaTelefono(stringResource(Res.string.donate_title), alCerrar) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                Text(
                    stringResource(Res.string.donate_intro),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(16.dp))
                Moneda(
                    titulo = tituloXmr,
                    explicacion = stringResource(Res.string.donate_xmr_explanation),
                    direccion = XMR,
                    huella = HUELLA_XMR,
                    copiada = copiado == XMR,
                    alCopiar = { portapapeles.setText(AnnotatedString(XMR)); copiado = XMR },
                    alQr = { qr = tituloXmr to XMR },
                )
                EspacioEntreTarjetas()
                Moneda(
                    titulo = tituloBtc,
                    explicacion = stringResource(Res.string.donate_btc_explanation),
                    direccion = BTC,
                    huella = HUELLA_BTC,
                    copiada = copiado == BTC,
                    alCopiar = { portapapeles.setText(AnnotatedString(BTC)); copiado = BTC },
                    alQr = { qr = tituloBtc to BTC },
                )
                Spacer(Modifier.height(16.dp))
                Tarjeta {
                    EtiquetaSeccion(stringResource(Res.string.donate_why_no_plain_btc))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(Res.string.donate_why_no_plain_btc_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                EspacioEntreTarjetas()
                Tarjeta {
                    EtiquetaSeccion(stringResource(Res.string.donate_verify_title))
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(Res.string.donate_verify_explanation),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    qr?.let { (titulo, direccion) ->
        val imagen = remember(direccion) { pintarQr(direccion, 512) }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { qr = null },
            title = { Text(titulo) },
            text = {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (imagen != null) {
                        Image(bitmap = imagen, contentDescription = direccion, modifier = Modifier.size(260.dp))
                    } else {
                        SelectionContainer { Text(direccion, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { qr = null }) { Text(stringResource(Res.string.cerrar)) } },
        )
    }
}

/** Una moneda en su tarjeta, como `Moneda` de `DonateScreen.kt`. */
@Composable
private fun Moneda(
    titulo: String,
    explicacion: String,
    direccion: String,
    huella: String,
    copiada: Boolean,
    alCopiar: () -> Unit,
    alQr: () -> Unit,
) {
    Tarjeta {
        EtiquetaSeccion(titulo)
        Spacer(Modifier.height(6.dp))
        Text(explicacion, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        SelectionContainer {
            Text(direccion, fontFamily = FontFamily.Monospace, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(8.dp))
        Text(
            stringResource(Res.string.donate_fingerprint, huella),
            fontFamily = FontFamily.Monospace,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(stringResource(Res.string.donate_fingerprint_check), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = alCopiar) { Text(stringResource(if (copiada) Res.string.copied else Res.string.donate_copy, titulo)) }
            TextButton(onClick = alQr) { Text(stringResource(Res.string.donate_show_qr)) }
        }
    }
}
