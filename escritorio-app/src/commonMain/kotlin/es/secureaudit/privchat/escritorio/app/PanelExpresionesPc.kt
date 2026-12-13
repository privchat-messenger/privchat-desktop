package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_emojis
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_gif
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_peg
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_pegar
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_sin_gif
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_sin_peg
import es.secureaudit.privchat.escritorio.app.recursos.expresiones_win
import org.jetbrains.compose.resources.stringResource

/**
 * El panel de emojis, GIF y pegatinas del ESCRITORIO (O99, pedido por el
 * usuario el 15-11: en el PC no hay teclado que los traiga). Respeta lo
 * decidido el 14-11: **ni buscador de GIF propio ni tienda ni creador de
 * pegatinas**. Lo que ofrece:
 *
 * - Emojis: los del sistema, sin red.
 * - GIF y Pegatinas: los que ya se han enviado o recibido en cualquier chat
 *   (están cifrados en este equipo), para volver a mandarlos con un toque.
 * - En Windows, el aviso de Win+. para buscar GIF nuevos (se bajan por Tor
 *   al pegarlos, fallo 126).
 *
 * En el iPhone no se pinta: allí está el teclado.
 */
@Composable
internal fun PanelExpresiones(
    servicios: ServiciosEscritorio,
    alEmoji: (String) -> Unit,
    alReenviar: (AttachmentUi) -> Unit,
) {
    var pestana by rememberSaveable { mutableIntStateOf(0) }
    val estado by servicios.engine.state.collectAsState()
    // Lo usado, de lo más reciente a lo más antiguo, sin repetir el mismo fichero.
    val usados = remember(estado) {
        estado.conversations.values.asSequence().flatten()
            .filter { it.attachment != null && !it.attachment!!.unaVez && !it.attachment!!.enCurso }
            .sortedByDescending { it.createdAt }
            .mapNotNull { it.attachment }
            .distinctBy { it.name }
            .toList()
    }
    val gifs = remember(usados) { usados.filter { esGifUsado(it.name) }.take(60) }
    val pegatinas = remember(usados) { usados.filter { ImagenAnimada.esPegatina(it.name) }.take(60) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 4.dp).height(340.dp),
    ) {
        Column {
            SecondaryTabRow(selectedTabIndex = pestana, containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Tab(selected = pestana == 0, onClick = { pestana = 0 }, text = { Text(stringResource(Res.string.expresiones_emojis)) })
                Tab(selected = pestana == 1, onClick = { pestana = 1 }, text = { Text(stringResource(Res.string.expresiones_gif)) })
                Tab(selected = pestana == 2, onClick = { pestana = 2 }, text = { Text(stringResource(Res.string.expresiones_peg)) })
            }
            when (pestana) {
                0 -> LazyVerticalGrid(GridCells.Adaptive(44.dp), Modifier.fillMaxSize().padding(8.dp)) {
                    items(EMOJIS) { e ->
                        Box(
                            Modifier.aspectRatio(1f).clickable { alEmoji(e) },
                            contentAlignment = Alignment.Center,
                        ) { Text(e, fontSize = 24.sp) }
                    }
                }
                else -> {
                    val lista = if (pestana == 1) gifs else pegatinas
                    Column(Modifier.fillMaxSize()) {
                        if (lista.isEmpty()) {
                            Text(
                                stringResource(if (pestana == 1) Res.string.expresiones_sin_gif else Res.string.expresiones_sin_peg),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                            )
                        } else {
                            LazyVerticalGrid(GridCells.Adaptive(96.dp), Modifier.weight(1f).padding(8.dp)) {
                                items(lista, key = { it.id }) { a ->
                                    Box(Modifier.aspectRatio(1f).padding(4.dp)) {
                                        MiniaturaFoto(servicios, a, alVer = { alReenviar(a) }, generico = {}, compacta = true)
                                    }
                                }
                            }
                        }
                        // Para lo nuevo: el panel de Windows y, en todos, pegar.
                        Text(
                            (if (pestana == 1 && panelGifDelSistema) stringResource(Res.string.expresiones_win) + " " else "") +
                                stringResource(Res.string.expresiones_pegar),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Un GIF que se mandó o recibió: los que salen como `gif-…`, o cualquier .gif. */
internal fun esGifUsado(nombre: String): Boolean {
    val n = nombre.substringAfterLast('/')
    return !ImagenAnimada.esPegatina(n) && (n.startsWith(ImagenAnimada.PREFIJO_GIF) || n.endsWith(".gif", ignoreCase = true))
}

/** Los emojis del panel: caras, gestos, corazones, animales, comida, cosas y símbolos de uso diario. */
private val EMOJIS: List<String> = (
    "😀 😃 😄 😁 😆 😅 😂 🤣 😊 😇 🙂 🙃 😉 😌 😍 🥰 😘 😗 😙 😚 😋 😛 😝 😜 🤪 🤨 🧐 🤓 😎 🥳 😏 😒 😞 😔 😟 😕 🙁 😣 😖 😫 😩 🥺 😢 😭 😤 😠 😡 🤯 😳 🥵 🥶 😱 😨 😰 😥 😓 🤗 🤔 🤭 🤫 🤥 😶 😐 😑 😬 🙄 😯 😦 😧 😮 😲 🥱 😴 🤤 😪 😵 🤐 🥴 🤢 🤮 🤧 😷 🤒 🤕 🤑 🤠 😈 👻 💀 🤖 👽 💩 " +
        "👍 👎 👌 🤌 ✌️ 🤞 🤟 🤘 👋 🤙 💪 🙏 👏 🙌 🤝 ✋ 👀 " +
        "❤️ 🧡 💛 💚 💙 💜 🖤 🤍 💔 💕 💖 💯 🔥 ✨ ⭐ 🎉 🎊 🎁 🎂 " +
        "🐶 🐱 🐭 🐰 🦊 🐻 🐼 🐨 🐯 🦁 🐮 🐷 🐸 🐵 🐔 🐧 🐦 🦉 🐢 🐍 🐙 🐟 🐬 🦋 🌸 🌹 🌻 🌲 🌈 ☀️ 🌙 ⛅ ❄️ ☔ " +
        "🍎 🍊 🍋 🍉 🍓 🍒 🥑 🍕 🍔 🍟 🌮 🍣 🍰 🍫 🍿 ☕ 🍵 🍺 🍷 🥂 " +
        "⚽ 🏀 🎮 🎵 🎧 📷 💻 📱 🔒 🔑 ✈️ 🚗 🏠 ⏰ 📅 ✅ ❌ ❓ ❗ ➡️"
    ).split(' ').filter { it.isNotBlank() }
