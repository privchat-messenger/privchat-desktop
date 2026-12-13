package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * El borrador por chat en el escritorio y el iPhone (docs/implementacion.md
 * §4.125): el mismo esquema que Android (`ui/Borradores.kt`). En memoria en
 * cada cambio; en la base cifrada un segundo y medio después de dejar de
 * escribir, al vaciarse (recién enviado) y al salir del chat. Nunca a cada
 * tecla y nunca fuera de la base.
 */
@Composable
internal fun GuardarBorradorPc(servicios: ServiciosEscritorio, chatId: String, texto: String) {
    val actual by rememberUpdatedState(texto)
    SideEffect { runCatching { servicios.estadoChats.ponerBorrador(chatId, texto) } }
    LaunchedEffect(chatId, texto) {
        if (texto.isNotEmpty()) delay(1_500)
        guardarBorradorPc(servicios, chatId, texto)
    }
    DisposableEffect(chatId) {
        onDispose { guardarBorradorPc(servicios, chatId, actual) }
    }
}

/** Fuera de la composición: el guardado que sale de un `onDispose` no se cancela con la pantalla. */
private val escritorBorradores = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

private fun guardarBorradorPc(servicios: ServiciosEscritorio, chatId: String, texto: String) {
    runCatching { servicios.estadoChats.ponerBorrador(chatId, texto) }
    escritorBorradores.launch { runCatching { servicios.estadoChats.guardarBorrador(chatId, texto) } }
}
