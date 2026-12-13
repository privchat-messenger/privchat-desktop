package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.aHex
import es.secureaudit.p2pmsg.crypto.CryptoPrimitives
import es.secureaudit.p2pmsg.storage.SecureStorage
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.cerrar
import es.secureaudit.privchat.escritorio.app.recursos.chat_rename
import es.secureaudit.privchat.escritorio.app.recursos.chat_save
import es.secureaudit.privchat.escritorio.app.recursos.pestana_borrar
import es.secureaudit.privchat.escritorio.app.recursos.pestana_borrar_texto
import es.secureaudit.privchat.escritorio.app.recursos.pestana_menu
import es.secureaudit.privchat.escritorio.app.recursos.pestana_menu_vacio
import es.secureaudit.privchat.escritorio.app.recursos.pestana_nombre
import es.secureaudit.privchat.escritorio.app.recursos.pestana_nueva
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/*
 * Las pestanas personalizadas de la lista (docs/diseno-pestanas.md), como en
 * Android: se crean con el «+» de la fila de chips o desde «Pestanas…» de
 * la pulsacion larga de un chat, donde se mete y saca cada chat con
 * casillas; la pulsacion larga sobre el chip renombra o elimina. Todo local,
 * en la base cifrada: nada viaja.
 */

private const val NOMBRE_MAXIMO = 24

private fun idNuevo(): String = CryptoPrimitives.randomBytes(8).aHex()

/** Crea la pestana [nombre] y devuelve su id. Bloquea (base): desde IO. */
internal fun crearPestana(servicios: ServiciosEscritorio, nombre: String): String {
    val id = idNuevo()
    servicios.ajustes.crearPestana(id, nombre.trim().take(NOMBRE_MAXIMO))
    return id
}

/** Nueva pestana: solo el nombre. */
@Composable
internal fun DialogoPestanaNueva(servicios: ServiciosEscritorio, alCerrar: () -> Unit, alCreada: (String) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.pestana_nueva)) },
        text = {
            OutlinedTextField(
                value = nombre,
                onValueChange = { if (it.length <= NOMBRE_MAXIMO) nombre = it },
                label = { Text(stringResource(Res.string.pestana_nombre)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = nombre.isNotBlank(), onClick = {
                val elegido = nombre
                ambito.launch {
                    val id = withContext(Dispatchers.IO) { runCatching { crearPestana(servicios, elegido) }.getOrNull() }
                    alCerrar()
                    if (id != null) alCreada(id)
                }
            }) { Text(stringResource(Res.string.chat_save)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Renombrar o eliminar una pestana (pulsacion larga sobre el chip). Eliminar no toca ningun chat. */
@Composable
internal fun DialogoEditarPestana(servicios: ServiciosEscritorio, pestana: SecureStorage.Pestana, alCerrar: () -> Unit, alCambiada: (borrada: Boolean) -> Unit) {
    var nombre by remember { mutableStateOf(pestana.nombre) }
    var confirmandoBorrado by remember { mutableStateOf(false) }
    val ambito = rememberCoroutineScope()
    if (confirmandoBorrado) {
        AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { confirmandoBorrado = false },
            title = { Text(stringResource(Res.string.pestana_borrar)) },
            text = { Text(stringResource(Res.string.pestana_borrar_texto), style = MaterialTheme.typography.bodySmall) },
            confirmButton = {
                TextButton(onClick = {
                    ambito.launch {
                        withContext(Dispatchers.IO) { runCatching { servicios.ajustes.borrarPestana(pestana.id) } }
                        alCerrar()
                        alCambiada(true)
                    }
                }) { Text(stringResource(Res.string.pestana_borrar), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmandoBorrado = false }) { Text(stringResource(Res.string.cancel)) } },
        )
        return
    }
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.chat_rename)) },
        text = {
            Column {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { if (it.length <= NOMBRE_MAXIMO) nombre = it },
                    label = { Text(stringResource(Res.string.pestana_nombre)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { confirmandoBorrado = true }) {
                    Text(stringResource(Res.string.pestana_borrar), color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = nombre.isNotBlank() && nombre.trim() != pestana.nombre, onClick = {
                val elegido = nombre.trim()
                ambito.launch {
                    withContext(Dispatchers.IO) { runCatching { servicios.ajustes.renombrarPestana(pestana.id, elegido) } }
                    alCerrar()
                    alCambiada(false)
                }
            }) { Text(stringResource(Res.string.chat_save)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/**
 * «Pestanas…» de un chat: en que pestanas personalizadas esta, con casillas,
 * y crear una nueva desde aqui (que se lo lleva dentro). Un chat puede estar
 * en varias.
 */
@Composable
internal fun DialogoPestanasDeChat(servicios: ServiciosEscritorio, chatId: String, alCerrar: () -> Unit, alCambiado: () -> Unit) {
    var version by remember { mutableStateOf(0) }
    val pestanas = remember(version) { runCatching { servicios.ajustes.listPestanas() }.getOrDefault(emptyList()) }
    val dentro = remember(version) {
        pestanas.filter { p -> runCatching { chatId in servicios.ajustes.chatsDePestana(p.id) }.getOrDefault(false) }.map { it.id }.toMutableSet()
    }
    var marcadas by remember(version) { mutableStateOf(dentro.toSet()) }
    var nueva by remember { mutableStateOf("") }
    val ambito = rememberCoroutineScope()
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.pestana_menu)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (pestanas.isEmpty()) {
                    Text(stringResource(Res.string.pestana_menu_vacio), style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                }
                pestanas.forEach { p ->
                    val marcada = p.id in marcadas
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth().clickable {
                            marcadas = if (marcada) marcadas - p.id else marcadas + p.id
                        },
                    ) {
                        Checkbox(checked = marcada, onCheckedChange = { marcadas = if (it) marcadas + p.id else marcadas - p.id })
                        Text(p.nombre, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = nueva,
                        onValueChange = { if (it.length <= NOMBRE_MAXIMO) nueva = it },
                        label = { Text(stringResource(Res.string.pestana_nueva)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(enabled = nueva.isNotBlank(), onClick = {
                        val nombre = nueva
                        ambito.launch {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val id = crearPestana(servicios, nombre)
                                    servicios.ajustes.setChatEnPestana(id, chatId, true)
                                }
                            }
                            nueva = ""
                            version++
                            alCambiado()
                        }
                    }) { Text("+", style = MaterialTheme.typography.titleMedium) }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val elegidas = marcadas
                ambito.launch {
                    withContext(Dispatchers.IO) {
                        runCatching {
                            for (p in pestanas) {
                                val quiere = p.id in elegidas
                                if (quiere != (p.id in dentro)) servicios.ajustes.setChatEnPestana(p.id, chatId, quiere)
                            }
                        }
                    }
                    alCerrar()
                    alCambiado()
                }
            }) { Text(stringResource(Res.string.chat_save)) }
        },
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cerrar)) } },
    )
}
