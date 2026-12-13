package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.qr_descripcion
import es.secureaudit.privchat.escritorio.app.recursos.qr_no_cabe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/** El tope de Android (`QrCode.kt` `QR_MAX_SIZE`): a todo el ancho, hasta aquí. */
private val QR_LADO_MAXIMO = 420.dp

/**
 * Un codigo QR pintado en la ventana, siempre sobre blanco (un lector no
 * puede con un QR oscuro sobre oscuro). Se dibuja a 1024 pixeles y se escala
 * sin suavizar: los modulos tienen que quedar nitidos.
 *
 * Con las medidas de Android (`QrCode.kt`, O43 de docs/diseno-apariencia.md):
 * ocupa todo el ancho que haya hasta [lado] (420 dp si no se dice otra cosa),
 * cuadrado, sobre blanco con esquinas de 12 y 10 de margen, y con una
 * descripción para los lectores de pantalla, que sin ella ven un hueco mudo.
 * Cuanto más grande se pinta, más fracción del fotograma ocupa en la cámara de
 * quien lo lee, y eso es lo que decide si lo reconoce.
 */
@Composable
fun CodigoQr(texto: String, lado: Dp = QR_LADO_MAXIMO) {
    var imagen by remember(texto) { mutableStateOf<ImageBitmap?>(null) }
    var listo by remember(texto) { mutableStateOf(false) }
    val descripcion = stringResource(Res.string.qr_descripcion)
    LaunchedEffect(texto) {
        imagen = withContext(Dispatchers.Default) { pintarQr(texto, 1024) }
        listo = true
    }
    val pintable = imagen
    if (pintable == null && listo) {
        Text(stringResource(Res.string.qr_no_cabe), style = MaterialTheme.typography.bodySmall)
        return
    }
    // Mientras se pinta, el hueco blanco ya ocupa su sitio: nada salta al llegar.
    Box(
        modifier = Modifier
            .widthIn(max = lado)
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(10.dp)
            .semantics { contentDescription = descripcion },
        contentAlignment = Alignment.Center,
    ) {
        if (pintable != null) {
            Image(
                bitmap = pintable,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.FillBounds,
                filterQuality = FilterQuality.None,
            )
        }
    }
}
