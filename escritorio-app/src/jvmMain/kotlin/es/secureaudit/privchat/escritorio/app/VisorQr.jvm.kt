package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.Camara
import es.secureaudit.privchat.escritorio.NoHayCamara
import es.secureaudit.privchat.escritorio.Qr
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.buscando_qr
import es.secureaudit.privchat.escritorio.app.recursos.no_es_una_imagen
import es.secureaudit.privchat.escritorio.app.recursos.portapapeles_sin_imagen
import es.secureaudit.privchat.escritorio.app.recursos.qr_apunta
import es.secureaudit.privchat.escritorio.app.recursos.qr_desde_fichero
import es.secureaudit.privchat.escritorio.app.recursos.qr_desde_portapapeles
import es.secureaudit.privchat.escritorio.app.recursos.qr_elige_camara
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_flujo
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_nativa
import es.secureaudit.privchat.escritorio.app.recursos.qr_nada_en_la_imagen
import es.secureaudit.privchat.escritorio.app.recursos.qr_no_cabe
import es.secureaudit.privchat.escritorio.app.recursos.qr_sin_camara
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.datatransfer.DataFlavor
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

@Composable
actual fun VisorQr(alLeer: (String) -> Unit, pista: (@Composable () -> Unit)?) {
    // Enumerar camaras **carga la biblioteca nativa** y habla con el sistema:
    // eso no puede pasar dentro de la composicion. Hasta que la lista llega,
    // la pantalla dice que esta mirando.
    var camaras by remember { mutableStateOf<List<Camara.Dispositivo>?>(null) }
    var elegida by remember { mutableStateOf(-1) }
    LaunchedEffect(Unit) {
        val lista = withContext(Dispatchers.IO) { Camara.disponibles() }
        camaras = lista
        elegida = lista.firstOrNull()?.indice ?: -1
    }
    val dispositivos = camaras.orEmpty()
    var imagen by remember { mutableStateOf<ImageBitmap?>(null) }
    var fallo by remember { mutableStateOf<Camara.Fallo?>(null) }
    var nada by remember { mutableStateOf(false) }
    val tituloDesdeFichero = stringResource(Res.string.qr_desde_fichero)
    var buscando by remember { mutableStateOf(false) }
    var noEsImagen by remember { mutableStateOf(false) }
    var portapapelesVacio by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()

    // Un cuadro cada ~80 ms: de sobra para enganchar un QR que alguien sostiene
    // delante, y la tercera parte de trabajo que a 30 por segundo.
    LaunchedEffect(elegida) {
        imagen = null
        fallo = null
        if (elegida < 0) return@LaunchedEffect
        val abierta = withContext(Dispatchers.IO) { Camara.abrir(elegida) }
        val camara = abierta.getOrElse {
            fallo = (it as? NoHayCamara)?.fallo ?: Camara.Fallo.NO_SE_ABRE
            return@LaunchedEffect
        }
        val argb = IntArray(camara.ancho * camara.alto)
        val luma = ByteArray(camara.ancho * camara.alto)
        val lienzo = BufferedImage(camara.ancho, camara.alto, BufferedImage.TYPE_INT_RGB)
        try {
            while (isActive) {
                val leido = withContext(Dispatchers.IO) {
                    val cuadro = camara.siguiente() ?: return@withContext null
                    cuadro.aArgb(argb)
                    lienzo.setRGB(0, 0, camara.ancho, camara.alto, argb, 0, camara.ancho)
                    cuadro.luminancia(luma)
                    Qr.leer(luma, camara.ancho, camara.alto)
                }
                // El `BufferedImage` es siempre el mismo; `toComposeImageBitmap`
                // copia, asi que lo que ve Compose es estable.
                imagen = lienzo.toComposeImageBitmap()
                if (leido != null) {
                    alLeer(leido)
                    return@LaunchedEffect
                }
                delay(80)
            }
        } finally {
            // **NonCancellable, y no es un adorno**: esto vive en un `finally`
            // de una corrutina que casi siempre llega aqui **ya cancelada**
            // --se cierra el dialogo, se cambia de camara--, y un `withContext`
            // normal empieza por `ensureActive()`: lanzaria antes de ejecutar
            // el bloque y la camara no se cerraria **nunca**. El piloto de la
            // webcam se quedaria encendido con la pantalla cerrada.
            withContext(NonCancellable + Dispatchers.IO) { camara.close() }
        }
    }

    Column(modifier = Modifier.width(360.dp)) {
        if (dispositivos.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(Res.string.qr_elige_camara), style = MaterialTheme.typography.bodySmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dispositivos.forEach { d ->
                    TextButton(onClick = { elegida = d.indice }) {
                        Text(
                            d.nombre,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (d.indice == elegida) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier.fillMaxWidth().height(220.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            val vista = imagen
            when {
                vista != null -> Image(
                    bitmap = vista,
                    contentDescription = null,
                    modifier = Modifier.fillMaxWidth(),
                    contentScale = ContentScale.Fit,
                )

                camaras != null && dispositivos.isEmpty() -> Text(
                    stringResource(Res.string.qr_sin_camara),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )

                fallo != null -> Text(
                    stringResource(
                        when (fallo) {
                            Camara.Fallo.SIN_CAMARA -> Res.string.qr_sin_camara
                            Camara.Fallo.NO_SE_ABRE -> Res.string.qr_error_permiso
                            Camara.Fallo.SIN_FLUJO -> Res.string.qr_error_sin_flujo
                            else -> Res.string.qr_error_sin_nativa
                        },
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(12.dp),
                )

                else -> Text(stringResource(Res.string.qr_apunta), style = MaterialTheme.typography.bodySmall)
            }
        }
        // La pista entre el visor y los botones (O80), como `ScanQrScreen.kt` de Android.
        if (pista != null) {
            Spacer(Modifier.height(16.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { pista() }
            Spacer(Modifier.height(10.dp))
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Buscar un QR en una imagen grande **no es instantaneo**: se
            // recorre pixel a pixel y se pasa el detector dos veces. Hacerlo en
            // el hilo que pinta congela la ventana sin decir nada, asi que va a
            // un hilo de trabajo y mientras tanto se dice que se esta buscando.
            TextButton(enabled = !buscando, onClick = {
                Ficheros.abrir(tituloDesdeFichero) { fichero ->
                    if (fichero == null) return@abrir
                    nada = false
                    noEsImagen = false
                    val img = leerImagen(fichero)
                    Ficheros.terminar(fichero)
                    if (img == null) {
                        noEsImagen = true
                        return@abrir
                    }
                    buscando = true
                    ambito.launch {
                        val texto = withContext(Dispatchers.IO) { Qr.leer(img) }
                        buscando = false
                        if (texto != null) alLeer(texto) else nada = true
                    }
                }
            }) { Text(stringResource(Res.string.qr_desde_fichero)) }
            TextButton(enabled = !buscando, onClick = {
                val img = imagenDelPortapapeles()
                nada = false
                noEsImagen = false
                if (img == null) {
                    // El portapapeles no traia ninguna imagen. Decir «aqui no
                    // hay ningun QR» seria decir otra cosa.
                    portapapelesVacio = true
                    return@TextButton
                }
                portapapelesVacio = false
                buscando = true
                ambito.launch {
                    val texto = withContext(Dispatchers.IO) { Qr.leer(img) }
                    buscando = false
                    if (texto != null) alLeer(texto) else nada = true
                }
            }) { Text(stringResource(Res.string.qr_desde_portapapeles)) }
        }
        if (buscando) {
            Text(stringResource(Res.string.buscando_qr), style = MaterialTheme.typography.bodySmall)
        }
        if (noEsImagen) {
            Text(
                stringResource(Res.string.no_es_una_imagen),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (portapapelesVacio) {
            Text(
                stringResource(Res.string.portapapeles_sin_imagen),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        if (nada) {
            Text(
                stringResource(Res.string.qr_nada_en_la_imagen),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/**
 * Una imagen del disco. El selector va por [Ficheros], que en Linux **no usa
 * el dialogo del sistema**: cargar GTK dentro del proceso lo mata (ver alli).
 */
private fun leerImagen(fichero: java.io.File): BufferedImage? =
    runCatching { ImageIO.read(fichero) }.getOrNull()

private fun imagenDelPortapapeles(): BufferedImage? = runCatching {
    val contenido = java.awt.Toolkit.getDefaultToolkit().systemClipboard.getContents(null)
    if (contenido?.isDataFlavorSupported(DataFlavor.imageFlavor) != true) return null
    val imagen = contenido.getTransferData(DataFlavor.imageFlavor) as? java.awt.Image ?: return null
    val ancho = imagen.getWidth(null)
    val alto = imagen.getHeight(null)
    if (ancho <= 0 || alto <= 0) return null
    val destino = BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB)
    val g = destino.createGraphics()
    try {
        g.drawImage(imagen, 0, 0, null)
    } finally {
        g.dispose()
    }
    destino
}.getOrNull()
