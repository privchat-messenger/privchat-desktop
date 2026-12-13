package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.attach_camera
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.escaner_usar
import es.secureaudit.privchat.escritorio.app.recursos.repetir_foto
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** Lado de la vista previa congelada: de sobra para un cuadrado en pantalla. */
private const val LADO_PREVIA_FOTO = 1024

/**
 * Hacer una foto con la camara y **devolverla** a quien la pide, sin mandarla
 * a ningun chat (O74 de docs/diseno-apariencia.md): la foto del grupo y la del
 * canal, como `CapturaFotoScreen` + `RecorteFotoScreen` de Android.
 *
 * El visor y lo congelado se ven en un **cuadrado recortado al centro**, que es
 * exactamente lo que despues hace `Imagenes.paraPerfil`: lo que se ve dentro
 * del cuadrado es lo que queda.
 *
 * [alFoto] recibe un JPEG **ya limpio** (vuelto a codificar por `Imagenes`, sin
 * ningun metadato: ni aparato, ni fecha, ni coordenadas) y de 2048 de lado como
 * mucho; quien lo pide le pasa su propio recorte (`Imagenes.paraPerfil`). Se
 * llama en el hilo principal y **el dialogo no se cierra solo**: lo cierra
 * quien lo abrio, igual que con [alCerrar].
 *
 * La camara se abre al abrir esto y se cierra al disparar o al salir, sin
 * excepcion (lo garantiza cada [VisorCamaraFoto]).
 */
@Composable
fun DialogoCamaraFoto(alFoto: (ByteArray) -> Unit, alCerrar: () -> Unit) {
    /** El JPEG limpio. Mientras sea null, el visor sigue vivo. */
    var capturada by remember { mutableStateOf<ByteArray?>(null) }
    /** Sube al repetir: el visor se monta de nuevo y vuelve a abrir la camara. */
    var intento by remember { mutableStateOf(0) }
    val lista = capturada
    // Descodificar no se hace en el hilo que pinta: en el iPhone son 2048 de lado.
    val previa by produceState<ImageBitmap?>(null, lista) {
        value = if (lista == null) null else withContext(Dispatchers.Default) {
            runCatching { decodificarImagenAcotada(lista, LADO_PREVIA_FOTO) }.getOrNull()
        }
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        // En el telefono, a pantalla completa como la camara de Android; en el
        // PC, una tarjeta como los demas dialogos.
        Surface(
            modifier = if (enTelefono) Modifier.fillMaxSize() else Modifier.width(440.dp),
            shape = if (enTelefono) RectangleShape else RoundedCornerShape(28.dp),
            color = if (enTelefono) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(Modifier.padding(bottom = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.attach_camera),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
                }
                Box(
                    Modifier.fillMaxWidth().aspectRatio(1f).background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    if (lista == null) {
                        key(intento) {
                            VisorCamaraFoto(Modifier.fillMaxSize()) { jpeg -> capturada = jpeg }
                        }
                    } else {
                        previa?.let {
                            Image(
                                bitmap = it,
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop,
                            )
                        }
                    }
                }
                if (lista != null) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                    ) {
                        TextButton(onClick = { capturada = null; intento++ }) {
                            Text(stringResource(Res.string.repetir_foto))
                        }
                        TextButton(onClick = { alFoto(lista) }) { Text(stringResource(Res.string.escaner_usar)) }
                    }
                }
            }
        }
    }
}

/**
 * El visor de [DialogoCamaraFoto], con su boton de disparar: la webcam en el
 * PC, la camara trasera en el iPhone. Ocupa [modifier] entero y ensena el
 * visor **recortado al centro** (lo que cabe en el cuadrado). La camara se
 * abre al entrar en la composicion y se cierra al disparar o al salir.
 *
 * [alFoto] recibe el JPEG ya limpio (sin metadatos, 2048 de lado como mucho),
 * en el hilo principal. No manda nada a ningun sitio.
 */
@Composable
internal expect fun VisorCamaraFoto(modifier: Modifier, alFoto: (ByteArray) -> Unit)
