package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.Camara
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.NoHayCamara
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.attach_camera
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.enviar
import es.secureaudit.privchat.escritorio.app.recursos.hacer_foto
import es.secureaudit.privchat.escritorio.app.recursos.pie_de_foto
import es.secureaudit.privchat.escritorio.app.recursos.qr_apunta
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_permiso
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_flujo
import es.secureaudit.privchat.escritorio.app.recursos.qr_error_sin_nativa
import es.secureaudit.privchat.escritorio.app.recursos.qr_sin_camara
import es.secureaudit.privchat.escritorio.app.recursos.repetir_foto
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_explicacion
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_interruptor
import es.secureaudit.privchat.escritorio.app.recursos.una_vez_no_soportado
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import java.awt.image.BufferedImage

/**
 * Hacer una foto con la webcam y mandarla.
 *
 * La camara se abre **al abrir este dialogo y se cierra al salir**, sin
 * excepcion: mientras esto no este delante, el piloto de la webcam esta
 * apagado. Y en cuanto se dispara, el visor **se para**: no tiene ningun
 * sentido seguir grabando mientras se decide si esa foto se envia.
 *
 * Lo que sale de aqui pasa por [Imagenes], que le quita **todos** los
 * metadatos y le pone un nombre generado. Eso importa mas de lo que parece:
 * una foto sin limpiar lleva dentro el aparato y, a veces, las coordenadas.
 */
@Composable
actual fun DialogoCamara(
    servicios: ServiciosEscritorio,
    chatId: String,
    esGrupo: Boolean,
    soportaUnaVez: Boolean,
    /** El nombre local del contacto: la explicacion de «un solo uso» lo nombra. */
    nombre: String,
    alCerrar: () -> Unit,
) {
    val camaras = remember { Camara.disponibles() }
    var vista by remember { mutableStateOf<ImageBitmap?>(null) }
    var fallo by remember { mutableStateOf<Camara.Fallo?>(null) }
    /** La foto congelada. Mientras sea null, el visor sigue vivo. */
    var capturada by remember { mutableStateOf<BufferedImage?>(null) }
    /** Puesto a true por el boton de disparar; lo lee el bucle del visor. */
    var disparar by remember { mutableStateOf(false) }
    /** Sube al repetir, y con eso el visor vuelve a arrancar. */
    var intento by remember { mutableStateOf(0) }
    var pie by remember { mutableStateOf("") }
    var unaVez by remember { mutableStateOf(false) }
    var enviando by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()

    // El visor. **La clave del efecto no depende de la foto**: si dependiera,
    // al disparar se cancelaria esta misma corrutina y no quedaria nadie para
    // copiar el cuadro. El disparo se lee dentro del bucle.
    LaunchedEffect(intento) {
        val indice = camaras.firstOrNull()?.indice ?: return@LaunchedEffect
        val abierta = withContext(Dispatchers.IO) { Camara.abrir(indice) }
        val camara = abierta.getOrElse {
            fallo = (it as? NoHayCamara)?.fallo ?: Camara.Fallo.NO_SE_ABRE
            return@LaunchedEffect
        }
        val argb = IntArray(camara.ancho * camara.alto)
        val lienzo = BufferedImage(camara.ancho, camara.alto, BufferedImage.TYPE_INT_RGB)
        var hayAlgo = false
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
            // Disparar es **copiar** el ultimo cuadro: el lienzo se reutiliza,
            // y quedarse con el seria quedarse con lo que la camara escriba
            // despues.
            if (disparar && hayAlgo) {
                capturada = BufferedImage(camara.ancho, camara.alto, BufferedImage.TYPE_INT_RGB).also {
                    it.setRGB(0, 0, camara.ancho, camara.alto, argb, 0, camara.ancho)
                }
            }
            disparar = false
        } finally {
            // Pase lo que pase --incluido cerrar el dialogo a mitad-- la
            // webcam se cierra. El piloto no puede quedarse encendido.
            // **NonCancellable, y no es un adorno**: esto vive en un `finally`
            // de una corrutina que casi siempre llega aqui **ya cancelada**
            // --se cierra el dialogo, se cambia de camara--, y un `withContext`
            // normal empieza por `ensureActive()`: lanzaria antes de ejecutar
            // el bloque y la camara no se cerraria **nunca**. El piloto de la
            // webcam se quedaria encendido con la pantalla cerrada.
            withContext(NonCancellable + Dispatchers.IO) { camara.close() }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!enviando) alCerrar() },
        title = { Text(stringResource(Res.string.attach_camera)) },
        text = {
            Column(modifier = Modifier.width(420.dp)) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(260.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    val congelada = capturada
                    val previa = vista
                    when {
                        congelada != null -> Image(
                            bitmap = remember(congelada) { congelada.toComposeImageBitmap() },
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Fit,
                        )

                        previa != null -> Image(
                            bitmap = previa,
                            contentDescription = null,
                            modifier = Modifier.fillMaxWidth(),
                            contentScale = ContentScale.Fit,
                        )

                        camaras.isEmpty() -> Text(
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
                if (capturada != null) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = pie,
                        onValueChange = { pie = it },
                        label = { Text(stringResource(Res.string.pie_de_foto)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    // Un solo uso: no existe en grupos, y en 1:1 solo si el
                    // otro extremo ha ensenado que sabe recibirlo. Si no, se
                    // dice por que no esta, en vez de esconderlo.
                    if (!esGrupo) {
                        Spacer(Modifier.height(6.dp))
                        if (soportaUnaVez) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(checked = unaVez, onCheckedChange = { unaVez = it })
                                Column {
                                    Text(
                                        stringResource(Res.string.una_vez_interruptor),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                    Text(
                                        stringResource(Res.string.una_vez_explicacion),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else {
                            Text(
                                stringResource(Res.string.una_vez_no_soportado, nombre),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                val congelada = capturada
                if (congelada == null) {
                    TextButton(
                        enabled = vista != null && !disparar,
                        // Solo se levanta la bandera: el bucle del visor la ve,
                        // se para y copia el ultimo cuadro.
                        onClick = { disparar = true },
                    ) { Text(stringResource(Res.string.hacer_foto)) }
                } else {
                    TextButton(
                        enabled = !enviando,
                        onClick = { capturada = null; vista = null; intento++ },
                    ) {
                        Text(stringResource(Res.string.repetir_foto))
                    }
                    TextButton(
                        enabled = !enviando,
                        onClick = {
                            enviando = true
                            val texto = pie
                            val sola = unaVez
                            ambito.launch {
                                withContext(Dispatchers.IO) {
                                    runCatching {
                                        val foto = Imagenes.deImagen(congelada)
                                        servicios.engine.sendAttachment(
                                            chatId,
                                            foto.nombre,
                                            foto.jpeg,
                                            texto,
                                            sola,
                                        )
                                    }
                                }
                                alCerrar()
                            }
                        },
                    ) { Text(stringResource(Res.string.enviar)) }
                }
            }
        },
        dismissButton = {
            TextButton(enabled = !enviando, onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
        },
    )
}
