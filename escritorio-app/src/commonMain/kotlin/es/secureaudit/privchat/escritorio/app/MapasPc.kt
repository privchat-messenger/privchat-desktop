package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.mapa.AjustesMapas
import es.secureaudit.p2pmsg.mapa.GestorMapas
import es.secureaudit.p2pmsg.mapa.ImportarMapa
import es.secureaudit.p2pmsg.mapa.IndiceMapas
import es.secureaudit.p2pmsg.mapa.PlantillaTeselas
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Ajustes → Mapas en el PC y el iPhone (docs/diseno-lugar-en-mapa.md §7,
 * §9.4). La misma pantalla que `MapasAjustesPantalla` de Android
 * (`MapasAjustesUi.kt`): «Cerrar» arriba, el icono en su círculo, el título y
 * lo que es, y las tres tarjetas (O37 y O59 de docs/diseno-apariencia.md). En
 * el iPhone solo se importa MBTiles (un árbol de 100 000 ficheros por el
 * selector de iOS es inviable, §7.1 y §2.4 del diseño de Apariencia); en el
 * PC, MBTiles o carpeta.
 */

private sealed interface PasoImportar {
    class Aviso(val origen: ImportarMapa.Origen, val cerrar: () -> Unit, val original: Fichero?) : PasoImportar
    class Progreso(val hechas: Long, val total: Long) : PasoImportar
    class Mensaje(val texto: String) : PasoImportar
    class Hecho(val teselas: Long, val descartadas: Long, val original: Fichero?) : PasoImportar
}

/**
 * Mapas: pantalla entera en el iPhone y ventana de [PantallaPropia] en el PC.
 * Se abre desde el grupo «Mapas» de Ajustes y desde el visor de un lugar
 * («Añadir mapas», [DialogoMapas]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PantallaMapas(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    val g: GestorMapas = servicios.mapas
    val ambito = rememberCoroutineScope()
    val cambios by g.cambios.collectAsState()
    val ajustes = remember(cambios) { g.ajustes() }
    val importados = remember(cambios) { g.importados() }
    var estadoCache by remember { mutableStateOf(g.estadoCache()) }
    var plantilla by remember { mutableStateOf(ajustes.plantilla) }
    var error by remember { mutableStateOf<String?>(null) }
    var avisoPublico by remember { mutableStateOf(false) }
    var paso by remember { mutableStateOf<PasoImportar?>(null) }
    var borrando by remember { mutableStateOf<IndiceMapas.Fuente?>(null) }
    var cancelar by remember { mutableStateOf(false) }

    val txtHttp = stringResource(Res.string.mapas_servidor_http_rechazado)
    val txtMarcadores = stringResource(Res.string.mapas_servidor_plantilla_invalida)
    val txtParam = stringResource(Res.string.mapas_servidor_sin_parametros)
    val txtSub = stringResource(Res.string.mapas_servidor_subdominios)
    val txtGuardado = stringResource(Res.string.mapas_servidor_guardado)
    val txtInvalido = stringResource(Res.string.mapas_importar_invalido)
    val txtVectorial = stringResource(Res.string.mapas_importar_vectorial)
    val txtGrande = stringResource(Res.string.mapas_importar_grande)
    val txtEspacio = stringResource(Res.string.mapas_importar_sin_espacio)
    val tituloAbrir = stringResource(Res.string.mapas_importar)

    fun motivoTexto(m: ImportarMapa.Motivo): String = when (m) {
        ImportarMapa.Motivo.VECTORIAL -> txtVectorial
        ImportarMapa.Motivo.DEMASIADO_GRANDE -> txtGrande
        ImportarMapa.Motivo.SIN_ESPACIO -> txtEspacio
        else -> txtInvalido
    }

    fun preparar(abrir: () -> Pair<ImportarMapa.Origen, () -> Unit>, original: Fichero?) {
        ambito.launch {
            val r = withContext(Dispatchers.Default) { runCatching { abrir() } }
            paso = r.fold(
                onSuccess = { (o, c) -> PasoImportar.Aviso(o, c, original) },
                onFailure = { e ->
                    original?.let { Ficheros.terminar(it) }
                    PasoImportar.Mensaje((e as? ImportarMapa.Invalido)?.motivo?.let(::motivoTexto) ?: txtInvalido)
                },
            )
        }
    }

    // La forma de «Mi Buzón» y «Malla» en Android (pedido del usuario,
    // 25-10-2026): «Cerrar» arriba, el icono en su círculo (más lleno con mapas
    // en línea o importados), el título y lo que es, y debajo las tarjetas.
    PantallaPropia(
        icono = Res.drawable.ic_lugar,
        titulo = stringResource(Res.string.mapas_titulo),
        resumen = stringResource(Res.string.mapas_ajustes_resumen),
        alCerrar = alCerrar,
        activo = ajustes.enLinea || importados.isNotEmpty(),
    ) {
        // ---- Importados ----
        TarjetaPropia(stringResource(Res.string.mapas_importados)) {
            if (importados.isEmpty()) {
                Text(stringResource(Res.string.mapas_ninguno), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            for (f in importados) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(Res.string.mapas_fila, f.nombre, f.minzoom, f.maxzoom, f.teselas.toInt(), tamanoLegible(f.bytes)) +
                            (f.atribucion?.let { " · $it" } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { borrando = f }) { Text(stringResource(Res.string.mapas_borrar)) }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(stringResource(Res.string.mapas_importar_formatos), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    Ficheros.abrir(tituloAbrir) { f ->
                        if (f == null) return@abrir
                        preparar({
                            val db = servicios.abrirMbtilesParaImportar(f.getAbsolutePath())
                            try {
                                ImportarMapa.mbtiles(db, f.getName()) to { runCatching { db.cerrar() }; Unit }
                            } catch (e: Throwable) {
                                runCatching { db.cerrar() }; throw e
                            }
                        }, f)
                    }
                }) { Text("$tituloAbrir (MBTiles)") }
                // z/x/y no existe en el iPhone (§2.4 de docs/diseno-apariencia.md).
                if (!enTelefono) OutlinedButton(onClick = {
                    Ficheros.elegirCarpeta(tituloAbrir) { testigo, _ ->
                        if (testigo == null) return@elegirCarpeta
                        preparar({ ImportarMapa.carpeta(ImportarMapa.NodoFichero(Fichero(testigo))) to {} }, null)
                    }
                }) { Text("$tituloAbrir (z/x/y)") }
            }
        }
        Spacer(Modifier.height(12.dp))

        // ---- En línea por Tor ----
        TarjetaPropia(stringResource(Res.string.mapas_en_linea)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (ajustes.enLinea) Res.string.enabled else Res.string.disabled),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ajustes.enLinea) colorVerificado else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                val etiquetaInterruptor = stringResource(Res.string.mapas_en_linea)
                Switch(
                    // Con nombre para el lector de pantalla (§12, accesibilidad).
                    modifier = Modifier.semantics { contentDescription = etiquetaInterruptor },
                    checked = ajustes.enLinea,
                    enabled = g.plantillaValida() != null || ajustes.enLinea,
                    onCheckedChange = { on ->
                        if (on) {
                            val p = g.plantillaValida()
                            if (p != null && !p.esOnion && !g.avisoPublicoVisto) avisoPublico = true else g.ponerEnLinea(true)
                        } else g.ponerEnLinea(false)
                    },
                )
            }
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = plantilla,
                onValueChange = { plantilla = it.trim(); error = null },
                label = { Text(stringResource(Res.string.mapas_servidor)) },
                placeholder = { Text(stringResource(Res.string.mapas_servidor_pista), fontFamily = FontFamily.Monospace) },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            TextButton(onClick = {
                error = when (val r = g.guardarPlantilla(plantilla)) {
                    is PlantillaTeselas.Resultado.Valida -> txtGuardado
                    is PlantillaTeselas.Resultado.Invalida -> when (r.motivo) {
                        PlantillaTeselas.Motivo.VACIA -> txtGuardado
                        PlantillaTeselas.Motivo.HTTP_CLARO -> txtHttp
                        PlantillaTeselas.Motivo.PARAMETROS, PlantillaTeselas.Motivo.USUARIO -> txtParam
                        PlantillaTeselas.Motivo.SUBDOMINIOS -> txtSub
                        else -> txtMarcadores
                    }
                }
                estadoCache = g.estadoCache()
            }) { Text(stringResource(Res.string.mapas_servidor_guardar)) }
            Text(stringResource(Res.string.mapas_servidor_nota), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(Res.string.mapas_servidor_user_agent, g.userAgent),
                style = MaterialTheme.typography.labelSmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(12.dp))

        // ---- Caché ----
        TarjetaPropia(stringResource(Res.string.mapas_cache)) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (mb in AjustesMapas.TOPES_MB) {
                    FilterChip(selected = ajustes.topeMb == mb, onClick = { g.ponerTope(mb); estadoCache = g.estadoCache() }, label = { Text("$mb MB") })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(Res.string.mapas_cache_estado, estadoCache.first.toInt(), tamanoLegible(estadoCache.second)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { ambito.launch { withContext(Dispatchers.Default) { g.borrarCacheEnLinea() }; estadoCache = g.estadoCache(); error = null } }) {
                    Text(stringResource(Res.string.mapas_cache_borrar))
                }
            }
        }
        // Android deja 24 al final; PantallaPropia pone 16.
        Spacer(Modifier.height(8.dp))
    }

    if (avisoPublico) AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = { avisoPublico = false },
        title = { Text(stringResource(Res.string.mapas_aviso_publico_titulo)) },
        text = { Text(stringResource(Res.string.mapas_servidor_nota)) },
        confirmButton = { TextButton(onClick = { avisoPublico = false; g.avisoPublicoVisto = true; g.ponerEnLinea(true) }) { Text(stringResource(Res.string.mapas_aviso_entendido)) } },
        dismissButton = { TextButton(onClick = { avisoPublico = false }) { Text(stringResource(Res.string.cancel)) } },
    )
    borrando?.let { f ->
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { borrando = null },
            text = { Text(stringResource(Res.string.mapas_borrar_confirmar, f.nombre)) },
            confirmButton = { TextButton(onClick = { borrando = null; ambito.launch { withContext(Dispatchers.Default) { g.borrarFuente(f.id) } } }) { Text(stringResource(Res.string.mapas_borrar)) } },
            dismissButton = { TextButton(onClick = { borrando = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
    when (val p = paso) {
        is PasoImportar.Aviso -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            title = { Text(p.origen.nombre) },
            text = { Text(stringResource(Res.string.mapas_importar_aviso, p.origen.recuento.first.toInt(), tamanoLegible(p.origen.recuento.second))) },
            confirmButton = {
                TextButton(onClick = {
                    cancelar = false
                    paso = PasoImportar.Progreso(0, p.origen.recuento.first)
                    ambito.launch {
                        val r = withContext(Dispatchers.Default) {
                            try {
                                g.importar(p.origen, progreso = { h, t -> ambito.launch { paso = PasoImportar.Progreso(h, t) } }, cancelado = { cancelar })
                            } finally {
                                p.cerrar()
                                // En el iPhone el selector deja una copia: fuera en cuanto se ha leído.
                                if (enTelefono) p.original?.let { Ficheros.terminar(it) }
                            }
                        }
                        paso = when (r) {
                            // En el PC el original es un fichero de la persona: se ofrece borrarlo (§7.1), nunca solo.
                            is GestorMapas.ResultadoImportacion.Hecha -> PasoImportar.Hecho(r.teselas, r.descartadas, p.original.takeIf { !enTelefono })
                            is GestorMapas.ResultadoImportacion.Rechazada -> PasoImportar.Mensaje(motivoTexto(r.motivo))
                            GestorMapas.ResultadoImportacion.Cancelada -> null
                        }
                    }
                }) { Text(stringResource(Res.string.mapas_importar_continuar)) }
            },
            dismissButton = { TextButton(onClick = { p.cerrar(); p.original?.let { Ficheros.terminar(it) }; paso = null }) { Text(stringResource(Res.string.cancel)) } },
        )
        is PasoImportar.Progreso -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = {},
            text = {
                Column {
                    Text(stringResource(Res.string.mapas_importando, p.hechas.toInt(), p.total.toInt()))
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { if (p.total == 0L) 0f else p.hechas.toFloat() / p.total }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { TextButton(onClick = { cancelar = true }) { Text(stringResource(Res.string.cancel)) } },
        )
        is PasoImportar.Hecho -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { paso = null },
            text = {
                Column {
                    Text(stringResource(Res.string.mapas_importado, p.teselas.toInt(), p.descartadas.toInt()))
                    if (p.original != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(stringResource(Res.string.mapas_importar_borrar_original), fontWeight = FontWeight.SemiBold)
                        // Decision del usuario del 25-10-2026: borrado normal, y
                        // decirlo. En SSD y flash ni triturar lo garantiza.
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(Res.string.mapas_importar_borrar_original_ssd),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            },
            confirmButton = {
                if (p.original != null) TextButton(onClick = { runCatching { p.original.delete() }; paso = null }) { Text(stringResource(Res.string.mapas_borrar)) }
                else TextButton(onClick = { paso = null }) { Text(stringResource(Res.string.close)) }
            },
            dismissButton = { if (p.original != null) TextButton(onClick = { paso = null }) { Text(stringResource(Res.string.close)) } },
        )
        is PasoImportar.Mensaje -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { paso = null },
            text = { Text(p.texto) },
            confirmButton = { TextButton(onClick = { paso = null }) { Text(stringResource(Res.string.close)) } },
        )
        null -> {}
    }
}

/**
 * Mapas fuera de Ajustes: desde el visor de un lugar («Añadir mapas»). La
 * misma [PantallaMapas] que abre el grupo «Mapas» de Ajustes.
 */
@Composable
fun DialogoMapas(servicios: ServiciosEscritorio, alCerrar: () -> Unit) {
    PantallaMapas(servicios, alCerrar)
}
