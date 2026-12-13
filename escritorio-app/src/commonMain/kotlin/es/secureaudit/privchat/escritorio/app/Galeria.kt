package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.comun.abrirEscritura
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import es.secureaudit.p2pmsg.comun.SumideroEnMemoria
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.escritorio.Imagenes
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.adjunto_guardar
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.galeria_archivos
import es.secureaudit.privchat.escritorio.app.recursos.galeria_fotos
import es.secureaudit.privchat.escritorio.app.recursos.galeria_notas
import es.secureaudit.privchat.escritorio.app.recursos.galeria_titulo
import es.secureaudit.privchat.escritorio.app.recursos.galeria_vacia
import es.secureaudit.privchat.escritorio.app.recursos.galeria_videos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource
import androidx.compose.runtime.rememberCoroutineScope

private val EXT_VIDEO = setOf("mp4", "mov", "webm", "mkv", "m4v", "3gp")

private fun extension(nombre: String) = nombre.substringAfterLast('.', "").lowercase()

/**
 * Lo compartido en una conversacion, por tipos, como la galeria de Android:
 * fotos en cuadricula, y videos, notas de voz y archivos en lista. Cada cosa
 * se guarda con el selector de ficheros; nada se escribe en claro en disco
 * por el camino (los bytes se leen del cofre cifrado a memoria).
 */
@Composable
fun DialogoGaleria(
    servicios: ServiciosEscritorio,
    mensajes: List<MessageUi>,
    /** Tocar una foto la abre en el visor (Android: onVerImagen). */
    alVerFoto: (AttachmentUi) -> Unit,
    /**
     * Tocar un video abre el visor de la conversacion con todos sus videos
     * (Android: onVerVideo, O87).
     */
    alVerVideo: (AttachmentUi) -> Unit,
    alCerrar: () -> Unit,
) {
    val conAdjunto = remember(mensajes) { mensajes.filter { m -> m.attachment?.let { a -> !a.unaVez && !a.enCurso } == true } }
    val fotos = remember(conAdjunto) { conAdjunto.filter { extension(it.attachment!!.name) in Imagenes.EXTENSIONES } }
    val videos = remember(conAdjunto) { conAdjunto.filter { extension(it.attachment!!.name) in EXT_VIDEO } }
    val notas = remember(conAdjunto) { conAdjunto.filter { esAudio(it.attachment!!.name) } }
    val archivos = remember(conAdjunto, fotos, videos, notas) { conAdjunto.filter { it !in fotos && it !in videos && it !in notas } }
    val pestanas = listOf(
        Triple(0, stringResource(Res.string.galeria_fotos), fotos.size),
        Triple(1, stringResource(Res.string.galeria_videos), videos.size),
        Triple(2, stringResource(Res.string.galeria_notas), notas.size),
        Triple(3, stringResource(Res.string.galeria_archivos), archivos.size),
    )
    var pestana by remember { mutableStateOf(pestanas.firstOrNull { it.third > 0 }?.first ?: 0) }
    val ambito = rememberCoroutineScope()
    val tituloGuardar = stringResource(Res.string.adjunto_guardar)
    fun guardar(a: AttachmentUi) {
        Ficheros.guardar(tituloGuardar, a.name) { destino ->
            if (destino == null) return@guardar
            ambito.launch {
                withContext(Dispatchers.IO) {
                    runCatching { destino.abrirEscritura().use { servicios.engine.copiarAdjuntoA(a.id, it) } }
                }
                Ficheros.terminar(destino)
            }
        }
    }

    Dialog(onDismissRequest = alCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(Res.string.galeria_titulo),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(start = 8.dp).weight(1f),
                    )
                    TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) }
                }
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for ((indice, titulo, cuantos) in pestanas) {
                        FilterChip(selected = pestana == indice, onClick = { pestana = indice }, label = { Text("$titulo · $cuantos") })
                    }
                }
                Spacer(Modifier.height(8.dp))
                val lista = when (pestana) { 0 -> fotos; 1 -> videos; 2 -> notas; else -> archivos }
                if (lista.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(Res.string.galeria_vacia),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (pestana == 0) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(lista, key = { it.id }) { m ->
                            val a = m.attachment!!
                            // Como en Android: la foto se abre en el visor de
                            // dentro; si no se puede descifrar, la celda de siempre.
                            Box(Modifier.aspectRatio(1f)) {
                                if (esFotoEnApp(a)) {
                                    MiniaturaFoto(servicios, a, alVer = { alVerFoto(a) }, generico = { Miniatura(servicios, a) { guardar(a) } }, compacta = true)
                                } else {
                                    Miniatura(servicios, a) { guardar(a) }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(lista, key = { it.id }) { m ->
                            val a = m.attachment!!
                            // Un video abre el visor de la conversacion; las notas se oyen aqui mismo, como en Android.
                            if (pestana == 1 && esVideoEnApp(a)) {
                                BurbujaVideo(servicios, a, alAbrir = { alVerVideo(a) }) { Text(a.name, style = MaterialTheme.typography.bodySmall) }
                                return@items
                            }
                            if (pestana == 2 && sePuedeOirAqui(a.name)) {
                                Row(
                                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer).padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    BurbujaNotaVoz(servicios, a)
                                    Spacer(Modifier.weight(1f))
                                    Text(m.time, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                return@items
                            }
                            Row(
                                Modifier.fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainer)
                                    .clickable { guardar(a) }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(a.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        tamano(a.sizeBytes) + " · " + m.time,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(Res.string.adjunto_guardar), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Una foto de la cuadricula: se decodifica desde el cofre, con el tope de pixeles de siempre. */
@Composable
private fun Miniatura(servicios: ServiciosEscritorio, a: AttachmentUi, alPulsar: () -> Unit) {
    var imagen by remember(a.id) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(a.id) {
        imagen = withContext(Dispatchers.IO) {
            runCatching {
                val salida = SumideroEnMemoria()
                servicios.engine.copiarAdjuntoA(a.id, salida)
                decodificarImagenAcotada(salida.toByteArray(), 512)
            }.getOrNull()
        }
    }
    Box(
        Modifier.aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        val img = imagen
        if (img != null) {
            Image(bitmap = img, contentDescription = a.name, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            Text(a.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(6.dp))
        }
    }
}
