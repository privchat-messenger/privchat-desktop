package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.rememberWindowState
import java.awt.Frame
import java.awt.GraphicsEnvironment

/**
 * La barra flotante de quien comparte (F-C), en una ventana propia sin marco, siempre encima y sin quitar el foco,
 * arriba en el centro de la pantalla principal. Como toda ventana de PrivChat, lo que tapa sale en negro en lo que se
 * manda (`ventanasPropias`): la barra no se ve al otro lado.
 */
@Composable
internal actual fun BarraCompartiendoPc(visible: Boolean, contenido: @Composable () -> Unit) {
    if (!visible) return
    val ancho = 640.dp
    val alto = 56.dp
    val posicion = remember {
        runCatching {
            val b = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds
            WindowPosition((b.x + (b.width - ancho.value) / 2).dp, (b.y + 8).dp)
        }.getOrDefault(WindowPosition(Alignment.TopCenter))
    }
    val estado = rememberWindowState(position = posicion, size = DpSize(ancho, alto))
    Window(
        onCloseRequest = {},
        state = estado,
        title = "PrivChat",
        undecorated = true,
        transparent = true,
        resizable = false,
        focusable = false,
        alwaysOnTop = true,
    ) {
        TemaPrivChat { contenido() }
    }
}

/** La ventana grande de PrivChat (la que tiene marco), restaurada si estaba minimizada, y delante. */
internal actual fun volverALaLlamadaPc() {
    javax.swing.SwingUtilities.invokeLater {
        val principal = Frame.getFrames().firstOrNull { it.isDisplayable && !it.isUndecorated } ?: return@invokeLater
        if (principal.extendedState and Frame.ICONIFIED != 0) principal.extendedState = principal.extendedState and Frame.ICONIFIED.inv()
        principal.isVisible = true
        principal.toFront()
        principal.requestFocus()
    }
}
