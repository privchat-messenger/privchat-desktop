package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.secureaudit.p2pmsg.comun.formatearDecimales
import es.secureaudit.p2pmsg.comun.usableSpace
import es.secureaudit.privchat.chat.Almacenamiento
import es.secureaudit.privchat.chat.ArchivoChat
import es.secureaudit.privchat.chat.ClaseArchivo
import es.secureaudit.privchat.chat.DirectoGuardado
import es.secureaudit.privchat.chat.MedidaAlmacen
import es.secureaudit.privchat.chat.ParteAlmacen
import es.secureaudit.privchat.chat.UsoChat
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * **Ajustes → Almacenamiento** (19-11-2026): qué ocupa PrivChat en este
 * aparato, chat a chat, y cómo liberar sitio. Común a PC, Mac e iPhone sobre
 * [PantallaPropia] (pantalla entera en el iPhone, ventana sobre Ajustes en el
 * PC). Aquí solo se pinta: la medida y el borrado viven en :nucleo
 * ([Almacenamiento], `ChatEngine.usoDeArchivos` y `ChatEngine.borrarArchivos`).
 * Todo lo que lee el disco o borra va fuera del hilo que pinta, y después se
 * vuelve a medir.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaAlmacenamiento(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alAbrirMapas: () -> Unit) {
    val ambito = rememberCoroutineScope()
    val estadoMotor by servicios.engine.state.collectAsState()
    var medida by remember { mutableStateOf<MedidaAlmacen?>(null) }
    var libre by remember { mutableStateOf(0L) }
    var trabajando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<AvisoAlmacen?>(null) }
    // El detalle de un chat (null: la lista) con su filtro y lo marcado.
    var chatAbierto by remember { mutableStateOf<String?>(null) }
    var filtro by remember { mutableStateOf<ClaseArchivo?>(null) }
    var seleccion by remember { mutableStateOf<Set<String>>(emptySet()) }
    var borrandoUno by remember { mutableStateOf<ArchivoChat?>(null) }
    var borrandoSeleccion by remember { mutableStateOf(false) }
    // Los directos guardados de mis canales (D, 29-11-2026), con su papelera.
    var directos by remember { mutableStateOf<List<DirectoGuardado>>(emptyList()) }
    var borrandoDirecto by remember { mutableStateOf<DirectoGuardado?>(null) }
    val canalesEstado by servicios.canales.state.collectAsState()

    // Lee el disco: siempre fuera del hilo que pinta. Si falla, se queda lo de antes.
    suspend fun medir() {
        val r = withContext(Dispatchers.IO) {
            runCatching {
                Almacenamiento.medir(carpetasAlmacen(servicios), servicios.engine.usoDeArchivos()) to
                    runCatching { servicios.carpeta.usableSpace }.getOrDefault(0L)
            }
        }
        r.getOrNull()?.let { (m, l) -> medida = m; libre = l }
        directos = withContext(Dispatchers.IO) { runCatching { servicios.directosCanal.guardados() }.getOrDefault(emptyList()) }
        // (Solo capturas: dos directos guardados de mentira, y su línea en la cuenta.)
        withContext(Dispatchers.IO) { runCatching { DirectoCanalDePrueba.guardadosDeDemo(servicios) }.getOrNull() }?.let { demo ->
            directos = demo
            medida = medida?.let { m -> m.copy(partes = m.partes + (ParteAlmacen.DIRECTOS to demo.sumOf { it.bytes })) }
        }
    }

    LaunchedEffect(Unit) { medir() }
    LaunchedEffect(aviso) {
        if (aviso != null) {
            delay(5_000)
            aviso = null
        }
    }

    fun borrar(ids: Collection<String>, bytes: Long) {
        if (ids.isEmpty() || trabajando) return
        trabajando = true
        ambito.launch {
            withContext(Dispatchers.IO) { runCatching { servicios.engine.borrarArchivos(ids) } }
            medir()
            seleccion = emptySet()
            aviso = AvisoAlmacen(bytes)
            trabajando = false
        }
    }

    // Lo guardado de un directo: deja de servirse, su tarjeta deja de ofrecerlo y se borra de este aparato.
    fun borrarDirecto(d: DirectoGuardado) {
        if (trabajando) return
        trabajando = true
        ambito.launch {
            val borrado = withContext(Dispatchers.IO) { runCatching { servicios.directosCanal.borrarGuardado(d.idHex) }.getOrDefault(false) }
            medir()
            if (borrado) aviso = AvisoAlmacen(d.bytes)
            trabajando = false
        }
    }

    fun vaciarTemporales() {
        if (trabajando) return
        trabajando = true
        ambito.launch {
            val liberado = withContext(Dispatchers.IO) {
                runCatching { Almacenamiento.vaciarTemporales(carpetasAlmacen(servicios)) }.getOrDefault(0L)
            }
            medir()
            aviso = AvisoAlmacen(liberado)
            trabajando = false
        }
    }

    // El nombre que pinta la lista de chats del PC: Mis notas, el contacto o el grupo.
    val tituloNotas = stringResource(Res.string.notas_titulo)
    val sinNombre = stringResource(Res.string.almacen_chat_sin_nombre)
    fun nombreDeChat(id: String): String = when {
        estadoMotor.notas?.peerId == id -> tituloNotas
        else -> estadoMotor.contact(id)?.name ?: estadoMotor.grupo(id)?.nombre ?: sinNombre
    }

    val nombresClase = nombresDeClaseAlmacen()
    val m = medida
    val abierto = chatAbierto
    val delChat = remember(m, abierto) { if (m != null && abierto != null) m.archivos.deChat(abierto) else emptyList() }
    // El chat se ha quedado vacío tras borrar: de vuelta a la lista.
    if (abierto != null && m != null && delChat.isEmpty()) {
        LaunchedEffect(m, abierto) { chatAbierto = null; filtro = null; seleccion = emptySet() }
    }
    val visibles = if (filtro == null) delChat else delChat.filter { it.clase == filtro }
    val seleccionables = visibles.filterNot { it.conAgenda }.map { it.msgId }.toSet()
    val todoMarcado = seleccion.isNotEmpty() && seleccion.containsAll(seleccionables)

    // Abajo y fijo, solo en el detalle: marcar todo (sin los de la agenda) y borrar lo marcado.
    val pieDetalle: (@Composable ColumnScope.() -> Unit)? = if (abierto != null && delChat.isNotEmpty()) {
        {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    enabled = !trabajando && (todoMarcado || seleccionables.isNotEmpty()),
                    onClick = { seleccion = if (todoMarcado) emptySet() else seleccionables },
                ) {
                    Text(stringResource(if (todoMarcado) Res.string.almacen_quitar_seleccion else Res.string.almacen_seleccionar_todo))
                }
                Spacer(Modifier.weight(1f))
                Button(enabled = seleccion.isNotEmpty() && !trabajando, onClick = { borrandoSeleccion = true }) {
                    Text(stringResource(Res.string.almacen_borrar_n, seleccion.size))
                }
            }
        }
    } else {
        null
    }

    PantallaPropia(
        icono = Res.drawable.ic_almacenamiento,
        titulo = stringResource(Res.string.almacen_titulo),
        resumen = stringResource(Res.string.ajustes_grupo_almacen_resumen),
        alCerrar = alCerrar,
        pie = pieDetalle,
    ) {
        when {
            m == null -> {
                Spacer(Modifier.height(12.dp))
                CircularProgressIndicator()
                Spacer(Modifier.height(10.dp))
                Pista(stringResource(Res.string.almacen_midiendo))
            }

            abierto != null && delChat.isNotEmpty() -> {
                // ---- Detalle de un chat ----
                val totalChat = delChat.sumOf { it.bytes }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    BotonAtras { chatAbierto = null; filtro = null; seleccion = emptySet() }
                    Spacer(Modifier.width(4.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            nombreDeChat(abierto),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Pista(stringResource(Res.string.almacen_archivos_y_tamano, delChat.size, tamanoAlmacen(totalChat)))
                    }
                }
                LineaAvisoAlmacen(aviso)
                Spacer(Modifier.height(10.dp))
                val clases = ClaseArchivo.entries.filter { c -> delChat.any { it.clase == c } }
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = filtro == null,
                        onClick = { filtro = null },
                        label = { Text(stringResource(Res.string.almacen_todos)) },
                    )
                    for (c in clases) {
                        FilterChip(
                            selected = filtro == c,
                            onClick = {
                                filtro = c
                                // Lo marcado que deja de verse se desmarca: no se borra lo que no se ve.
                                val ids = delChat.filter { it.clase == c }.map { it.msgId }.toSet()
                                seleccion = seleccion.intersect(ids)
                            },
                            label = { Text(nombresClase.getValue(c)) },
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Tarjeta {
                    visibles.forEachIndexed { i, a ->
                        if (i > 0) Spacer(Modifier.height(4.dp))
                        val marcado = a.msgId in seleccion
                        val cambiar = { seleccion = if (marcado) seleccion - a.msgId else seleccion + a.msgId }
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(enabled = !trabajando, onClick = cambiar),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(checked = marcado, onCheckedChange = { cambiar() }, enabled = !trabajando)
                            TextoEmoji(emojiDeClase(a.clase), 20.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Pista(tamanoAlmacen(a.bytes) + " · " + formatearDia(diaDe(a.fecha)))
                                    if (a.conAgenda) {
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            stringResource(Res.string.almacen_en_agenda),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (delChat.any { it.conAgenda }) {
                    Spacer(Modifier.height(8.dp))
                    Pista(stringResource(Res.string.almacen_agenda_hint))
                }
            }

            else -> {
                // ---- Resumen ----
                Tarjeta {
                    Text(
                        stringResource(Res.string.almacen_ocupa, tamanoAlmacen(m.total)),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Pista(stringResource(Res.string.almacen_libre, tamanoAlmacen(libre)))
                    Spacer(Modifier.height(12.dp))
                    BarraApiladaAlmacen(m)
                    Spacer(Modifier.height(12.dp))
                    val partes = ParteAlmacen.entries.filter {
                        (m.partes[it] ?: 0L) > 0L || it == ParteAlmacen.MENSAJES || it == ParteAlmacen.ARCHIVOS
                    }
                    partes.forEachIndexed { i, p ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        FilaParteAlmacen(
                            parte = p,
                            bytes = m.partes[p] ?: 0L,
                            accion = when (p) {
                                ParteAlmacen.MAPAS -> stringResource(Res.string.almacen_gestionar) to alAbrirMapas
                                ParteAlmacen.TEMPORALES -> stringResource(Res.string.almacen_vaciar) to { vaciarTemporales() }
                                else -> null
                            },
                            activo = !trabajando,
                        )
                    }
                }
                LineaAvisoAlmacen(aviso)
                EspacioEntreTarjetas()

                // ---- Los directos guardados de mis canales ----
                if (directos.isNotEmpty()) {
                    Tarjeta {
                        EtiquetaSeccion(stringResource(Res.string.almacen_parte_directos))
                        Spacer(Modifier.height(8.dp))
                        val txtBorrar = stringResource(Res.string.almacen_borrar)
                        directos.forEachIndexed { i, d ->
                            if (i > 0) Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextoEmoji(if (d.conVideo) "🎬" else "🎤", 20.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        canalesEstado.propio(d.canalId)?.nombre?.takeIf { it.isNotBlank() } ?: sinNombre,
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    val hasta = d.hastaMs
                                    Text(
                                        formatearDiaYHora(d.empezoMs / 1000.0) + " · " + when {
                                            d.emitiendose -> stringResource(Res.string.almacen_directo_emitiendo)
                                            hasta != null -> stringResource(Res.string.directo_canal_guardado_hasta, formatearDiaYHora(hasta / 1000.0))
                                            else -> stringResource(Res.string.directo_canal_tarjeta_terminado)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(tamanoAlmacen(d.bytes), style = MaterialTheme.typography.bodySmall)
                                // El que se está emitiendo ocupa disco pero no se borra hasta terminarlo.
                                IconButton(enabled = !trabajando && !d.emitiendose, onClick = { borrandoDirecto = d }) {
                                    IconoPc(Res.drawable.ic_borrar, txtBorrar, tamano = 20.dp)
                                }
                            }
                        }
                    }
                    EspacioEntreTarjetas()
                }

                // ---- Por chat ----
                val porChat = m.archivos.porChat
                Tarjeta {
                    EtiquetaSeccion(stringResource(Res.string.almacen_por_chat))
                    Spacer(Modifier.height(8.dp))
                    if (porChat.isEmpty()) {
                        Pista(stringResource(Res.string.almacen_sin_archivos))
                    } else {
                        val mayor = porChat.first().bytes.coerceAtLeast(1L)
                        porChat.forEachIndexed { i, u ->
                            if (i > 0) Spacer(Modifier.height(6.dp))
                            FilaChatAlmacen(
                                uso = u,
                                nombre = nombreDeChat(u.chatId),
                                fraccion = u.bytes.toFloat() / mayor,
                                nombresClase = nombresClase,
                                alAbrir = { chatAbierto = u.chatId; filtro = null; seleccion = emptySet() },
                            )
                        }
                    }
                }

                // ---- Los más grandes ----
                val grandes = m.archivos.masGrandes(10)
                if (grandes.isNotEmpty()) {
                    EspacioEntreTarjetas()
                    Tarjeta {
                        EtiquetaSeccion(stringResource(Res.string.almacen_mas_grandes))
                        Spacer(Modifier.height(8.dp))
                        val txtBorrar = stringResource(Res.string.almacen_borrar)
                        grandes.forEachIndexed { i, a ->
                            if (i > 0) Spacer(Modifier.height(4.dp))
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                TextoEmoji(emojiDeClase(a.clase), 20.sp)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(a.nombre, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        nombreDeChat(a.chatId) + " · " + formatearDia(diaDe(a.fecha)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(tamanoAlmacen(a.bytes), style = MaterialTheme.typography.bodySmall)
                                IconButton(enabled = !trabajando, onClick = { borrandoUno = a }) {
                                    IconoPc(Res.drawable.ic_borrar, txtBorrar, tamano = 20.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ---- Confirmaciones (sin rojo: se dice qué pasa y basta) ----
    borrandoUno?.let { a ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { borrandoUno = null },
            title = { Text(stringResource(Res.string.almacen_borrar_uno_titulo)) },
            text = { Text(stringResource(Res.string.almacen_borrar_uno_texto, tamanoAlmacen(a.bytes)), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { borrandoUno = null; borrar(listOf(a.msgId), a.bytes) }) { Text(stringResource(Res.string.almacen_borrar)) }
            },
            dismissButton = { TextButton(onClick = { borrandoUno = null }) { Text(stringResource(Res.string.almacen_cancelar)) } },
        )
    }
    borrandoDirecto?.let { d ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { borrandoDirecto = null },
            title = { Text(stringResource(Res.string.almacen_directo_borrar_titulo)) },
            text = { Text(stringResource(Res.string.almacen_directo_borrar_texto, tamanoAlmacen(d.bytes)), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = { borrandoDirecto = null; borrarDirecto(d) }) { Text(stringResource(Res.string.almacen_borrar)) }
            },
            dismissButton = { TextButton(onClick = { borrandoDirecto = null }) { Text(stringResource(Res.string.almacen_cancelar)) } },
        )
    }
    if (borrandoSeleccion) {
        val marcados = delChat.filter { it.msgId in seleccion }
        val bytes = marcados.sumOf { it.bytes }
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { borrandoSeleccion = false },
            // Con uno solo, la frase en singular («Se borra…»): «1 archivos» no.
            title = { Text(stringResource(if (marcados.size == 1) Res.string.almacen_borrar_uno_titulo else Res.string.almacen_borrar_titulo)) },
            text = {
                Text(
                    if (marcados.size == 1) stringResource(Res.string.almacen_borrar_uno_texto, tamanoAlmacen(bytes))
                    else stringResource(Res.string.almacen_borrar_texto, marcados.size, tamanoAlmacen(bytes)),
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = {
                TextButton(
                    enabled = marcados.isNotEmpty(),
                    onClick = { borrandoSeleccion = false; borrar(marcados.map { it.msgId }, bytes) },
                ) { Text(stringResource(Res.string.almacen_borrar)) }
            },
            dismissButton = { TextButton(onClick = { borrandoSeleccion = false }) { Text(stringResource(Res.string.almacen_cancelar)) } },
        )
    }
}

/** Lo que se ha liberado (0: nada que vaciar). Sin `data`: dos avisos iguales son dos avisos. */
private class AvisoAlmacen(val bytes: Long)

/** La línea de «X liberados» o «No había nada que vaciar», bajo la tarjeta. */
@Composable
private fun LineaAvisoAlmacen(aviso: AvisoAlmacen?) {
    if (aviso == null) return
    Spacer(Modifier.height(8.dp))
    Text(
        if (aviso.bytes > 0L) stringResource(Res.string.almacen_liberado, tamanoAlmacen(aviso.bytes))
        else stringResource(Res.string.almacen_nada_que_vaciar),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** La barra de 12 dp con un trozo por parte, proporcional a lo que ocupa. */
@Composable
private fun BarraApiladaAlmacen(m: MedidaAlmacen) {
    val trozos = ParteAlmacen.entries.mapNotNull { p -> (m.partes[p] ?: 0L).takeIf { it > 0L }?.let { p to it } }
    Row(
        Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        for ((p, bytes) in trozos) {
            Box(Modifier.weight(bytes.toFloat()).fillMaxHeight().background(colorParteAlmacen(p)))
        }
    }
}

/** Una fila de la leyenda: punto, nombre, tamaño, qué es y, si lo hay, su botón. */
@Composable
private fun FilaParteAlmacen(parte: ParteAlmacen, bytes: Long, accion: Pair<String, () -> Unit>?, activo: Boolean) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 5.dp).size(10.dp).clip(CircleShape).background(colorParteAlmacen(parte)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(nombreParteAlmacen(parte)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Text(tamanoAlmacen(bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            }
            Pista(stringResource(pistaParteAlmacen(parte)))
            if (accion != null) {
                TextButton(enabled = activo, onClick = accion.second) { Text(accion.first) }
            }
        }
    }
}

/** Un chat de «Archivos por chat»: nombre, cuántos y cuánto, la barra y el reparto. */
@Composable
private fun FilaChatAlmacen(
    uso: UsoChat,
    nombre: String,
    fraccion: Float,
    nombresClase: Map<ClaseArchivo, String>,
    alAbrir: () -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(onClick = alAbrir).padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                nombre,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Pista(stringResource(Res.string.almacen_archivos_y_tamano, uso.archivos, tamanoAlmacen(uso.bytes)))
        }
        Spacer(Modifier.height(4.dp))
        Box(
            Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                Modifier.fillMaxWidth(fraccion.coerceIn(0.01f, 1f)).fillMaxHeight()
                    .background(MaterialTheme.colorScheme.primary),
            )
        }
        Spacer(Modifier.height(4.dp))
        Pista(
            uso.porClase.entries.sortedByDescending { it.value }
                .joinToString(" · ") { (c, b) -> nombresClase.getValue(c) + " " + tamanoAlmacen(b) },
        )
    }
}

/** Los nombres de cada clase, en el idioma de la app. */
@Composable
private fun nombresDeClaseAlmacen(): Map<ClaseArchivo, String> = mapOf(
    ClaseArchivo.FOTO to stringResource(Res.string.almacen_clase_foto),
    ClaseArchivo.VIDEO to stringResource(Res.string.almacen_clase_video),
    ClaseArchivo.VOZ to stringResource(Res.string.almacen_clase_voz),
    ClaseArchivo.AUDIO to stringResource(Res.string.almacen_clase_audio),
    ClaseArchivo.DOCUMENTO to stringResource(Res.string.almacen_clase_documento),
    ClaseArchivo.OTRO to stringResource(Res.string.almacen_clase_otro),
    ClaseArchivo.HISTORIA to stringResource(Res.string.almacen_parte_historias),
)

private fun emojiDeClase(c: ClaseArchivo): String = when (c) {
    ClaseArchivo.FOTO -> "📷"
    ClaseArchivo.VIDEO -> "🎬"
    ClaseArchivo.VOZ -> "🎤"
    ClaseArchivo.AUDIO -> "🎵"
    ClaseArchivo.DOCUMENTO -> "📄"
    ClaseArchivo.OTRO, ClaseArchivo.HISTORIA -> "📎"
}

/** Un color fijo por parte, ninguno rojo. */
private fun colorParteAlmacen(p: ParteAlmacen): Color = when (p) {
    ParteAlmacen.MENSAJES -> Color(0xFF7CC4FF)
    ParteAlmacen.ARCHIVOS -> Color(0xFF5EE3A1)
    ParteAlmacen.HISTORIAS -> Color(0xFFFF8CC6)
    ParteAlmacen.CANALES -> Color(0xFFB9A2FF)
    ParteAlmacen.DIRECTOS -> Color(0xFF4FD1C5)
    ParteAlmacen.MAPAS -> Color(0xFFFFC857)
    ParteAlmacen.MONEDERO -> Color(0xFFFFA36B)
    ParteAlmacen.RED_TOR -> Color(0xFF9AA4AE)
    ParteAlmacen.TEMPORALES -> Color(0xFF6B7785)
}

private fun nombreParteAlmacen(p: ParteAlmacen): StringResource = when (p) {
    ParteAlmacen.MENSAJES -> Res.string.almacen_parte_mensajes
    ParteAlmacen.ARCHIVOS -> Res.string.almacen_parte_archivos
    ParteAlmacen.HISTORIAS -> Res.string.almacen_parte_historias
    ParteAlmacen.CANALES -> Res.string.almacen_parte_canales
    ParteAlmacen.DIRECTOS -> Res.string.almacen_parte_directos
    ParteAlmacen.MAPAS -> Res.string.almacen_parte_mapas
    ParteAlmacen.MONEDERO -> Res.string.almacen_parte_monedero
    ParteAlmacen.RED_TOR -> Res.string.almacen_parte_tor
    ParteAlmacen.TEMPORALES -> Res.string.almacen_parte_temporales
}

private fun pistaParteAlmacen(p: ParteAlmacen): StringResource = when (p) {
    ParteAlmacen.MENSAJES -> Res.string.almacen_parte_mensajes_hint
    ParteAlmacen.ARCHIVOS -> Res.string.almacen_parte_archivos_hint
    ParteAlmacen.HISTORIAS -> Res.string.almacen_parte_historias_hint
    ParteAlmacen.CANALES -> Res.string.almacen_parte_canales_hint
    ParteAlmacen.DIRECTOS -> Res.string.almacen_parte_directos_hint
    ParteAlmacen.MAPAS -> Res.string.almacen_parte_mapas_hint
    ParteAlmacen.MONEDERO -> Res.string.almacen_parte_monedero_hint
    ParteAlmacen.RED_TOR -> Res.string.almacen_parte_tor_hint
    ParteAlmacen.TEMPORALES -> Res.string.almacen_parte_temporales_hint
}

/** B, KB, MB o GB con un decimal en el formato del sistema (`tamanoLegiblePc` no llega a GB). */
private fun tamanoAlmacen(b: Long): String = when {
    b < 1024L -> "$b B"
    b < 1024L * 1024 -> formatearDecimales(b / 1024.0, 1) + " KB"
    b < 1024L * 1024 * 1024 -> formatearDecimales(b / (1024.0 * 1024), 1) + " MB"
    else -> formatearDecimales(b / (1024.0 * 1024 * 1024), 1) + " GB"
}
