package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.Camara
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.NoHayCamara
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.hacer_foto
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_flujo
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_nativa
import es.secureaudit.privchat.escritorio.app.recursos.qr_sin_camara
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.image.BufferedImage

/**
 * El visor de la webcam para [DialogoCamaraFoto]: el mismo bucle que
 * `DialogoCamara` (CapturaFoto.kt) sobre la misma [Camara], pero en vez de
 * enviar, **devuelve** el JPEG limpio por [alFoto].
 *
 * Las reglas de siempre: la webcam se abre al entrar aqui y se cierra al
 * disparar o al salir, pase lo que pase; al disparar se copia el ultimo cuadro
 * y se suelta la camara **antes** de limpiar la foto; y lo que sale pasa por
 * [Imagenes], que no deja ningun metadato.
 */
@Composable
internal actual fun VisorCamaraFoto(modifier: Modifier, alFoto: (ByteArray) -> Unit) {
    val camaras = remember { Camara.disponibles() }
    var vista by remember { mutableStateOf<ImageBitmap?>(null) }
    var fallo by remember { mutableStateOf<Camara.Fallo?>(null) }
    /** Puesto a true por el boton; lo lee el bucle del visor. */
    var disparar by remember { mutableStateOf(false) }
    /** Sube si la foto no se pudo limpiar: el visor vuelve a arrancar. */
    var intento by remember { mutableStateOf(0) }
    val entregar by rememberUpdatedState(alFoto)

    // La clave **no depende del disparo**: si dependiera, al disparar se
    // cancelaria esta misma corrutina y nadie copiaria el cuadro.
    LaunchedEffect(intento) {
        val indice = camaras.firstOrNull()?.indice ?: return@LaunchedEffect
        val camara = withContext(Dispatchers.IO) { Camara.abrir(indice) }.getOrElse {
            fallo = (it as? NoHayCamara)?.fallo ?: Camara.Fallo.NO_SE_ABRE
            return@LaunchedEffect
        }
        val argb = IntArray(camara.ancho * camara.alto)
        val lienzo = BufferedImage(camara.ancho, camara.alto, BufferedImage.TYPE_INT_RGB)
        var hayAlgo = false
        var foto: BufferedImage? = null
        try {
            while (isActive && !disparar) {
                val hubo = withContext(Dispatchers.IO) {
                    val cuadro = camara.siguiente() ?: return@withContext false
                    cuadro.aArgb(argb)
                    lienzo.setRGB(0, 0, camara.ancho, camara.alto, argb, 0, camara.ancho)
                    true
                }
                if (hubo) {
                    hayAlgo = true
                    vista = lienzo.toComposeImageBitmap()
                }
                delay(60)
            }
            // Disparar es **copiar** el ultimo cuadro: el lienzo se reutiliza.
            if (disparar && hayAlgo) {
                foto = BufferedImage(camara.ancho, camara.alto, BufferedImage.TYPE_INT_RGB).also {
                    it.setRGB(0, 0, camara.ancho, camara.alto, argb, 0, camara.ancho)
                }
            }
        } finally {
            // NonCancellable por lo mismo que en CapturaFoto.kt: aqui se llega
            // casi siempre ya cancelado, y un withContext normal lanzaria antes
            // de cerrar. El piloto de la webcam no puede quedarse encendido.
            withContext(NonCancellable + Dispatchers.IO) { camara.close() }
        }
        // La webcam ya esta cerrada: ahora se limpia la foto.
        val congelada = foto ?: run { disparar = false; return@LaunchedEffect }
        val jpeg = withContext(Dispatchers.IO) { runCatching { Imagenes.deImagen(congelada).jpeg }.getOrNull() }
        disparar = false
        if (jpeg != null) {
            entregar(jpeg)
        } else {
            vista = null
            intento++
        }
    }

    Box(modifier, contentAlignment = Alignment.Center) {
        val previa = vista
        when {
            previa != null -> Image(
                bitmap = previa,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                // Recortada al centro, como la recortara `Imagenes.paraPerfil`.
                contentScale = ContentScale.Crop,
            )

            camaras.isEmpty() || fallo != null -> Text(
                stringResource(
                    when (fallo) {
                        null, Camara.Fallo.SIN_CAMARA -> Res.string.qr_sin_camara
                        Camara.Fallo.NO_SE_ABRE -> Res.string.qr_error_permiso
                        Camara.Fallo.SIN_FLUJO -> Res.string.qr_error_sin_flujo
                        Camara.Fallo.SIN_NATIVA -> Res.string.qr_error_sin_nativa
                    },
                ),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(16.dp),
            )

            else -> CircularProgressIndicator(color = Color.White)
        }
        if (previa != null) {
            Box(Modifier.fillMaxSize().padding(bottom = 14.dp), contentAlignment = Alignment.BottomCenter) {
                // Solo se levanta la bandera: el bucle la ve, se para y copia.
                Button(enabled = !disparar, onClick = { disparar = true }) {
                    Text(stringResource(Res.string.hacer_foto))
                }
            }
        }
    }
}
