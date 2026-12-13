package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import es.secureaudit.p2pmsg.escaner.Cuadrilatero

/**
 * El PC no escanea con la cámara: elige imágenes (decisión del usuario,
 * 13-11, O65). La pantalla común nunca la llama aquí; si lo hiciera, dice
 * que no hay cámara y vuelve.
 */
@Composable
internal actual fun VistaCamaraEscaner(
    modifier: Modifier,
    alEstado: (EstadoCamaraEscaner, MandoCamaraEscaner?) -> Unit,
    alFotograma: (hoja: Cuadrilatero?, aspecto: Float) -> Unit,
) {
    LaunchedEffect(Unit) { alEstado(EstadoCamaraEscaner.FALLO, null) }
}
