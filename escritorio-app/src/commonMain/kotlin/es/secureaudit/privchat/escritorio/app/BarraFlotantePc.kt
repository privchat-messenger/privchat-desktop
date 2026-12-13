package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.comun.ImagenAnimada
import org.jetbrains.compose.resources.DrawableResource

/**
 * La barra de escribir flotante (O97 de docs/diseno-apariencia.md, 14-11), la
 * de Android (ui/BarraFlotante.kt): una píldora y, fuera, un botón redondo
 * con el color de la app.
 */
@Composable
internal fun BotonRedondoPc(icono: DrawableResource, descripcion: String, habilitado: Boolean = true, alPulsar: () -> Unit) {
    // O105 (15-11): SIN `Modifier.alpha`. Con él, el botón que nacía apagado (un
    // grupo con el campo vacío) se quedaba TRANSPARENTE del todo al pasar a
    // activo (al escribir): reproducido en BotonRedondoPcTest, de 0,5 a 1 el
    // fondo dejaba de pintarse. Apagado se dice con el icono a media tinta.
    Box(
        Modifier
            .size(52.dp)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.primary)
            .clickable(enabled = habilitado, onClickLabel = descripcion, onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        IconoPc(
            icono,
            descripcion,
            tamano = 22.dp,
            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = if (habilitado) 1f else 0.5f),
        )
    }
}

/** Una franja encima de la píldora (cita, edición), como tarjeta flotante y no de borde a borde. */
@Composable
internal fun Modifier.tarjetaSobrePildora(): Modifier = this
    .fillMaxWidth()
    .padding(start = 8.dp, end = 66.dp, top = 4.dp)
    .clip(RoundedCornerShape(16.dp))
    .background(MaterialTheme.colorScheme.surfaceContainerHigh)

/**
 * O99: lo que NO debe acabar en JPEG. Un GIF o WebP **animado** sale animado
 * pero limpio ([ImagenAnimada.limpiar]); del teclado o del portapapeles, una
 * imagen con transparencia es una **pegatina** en PNG. null = foto normal
 * (`Imagenes.procesarParaEnvio`). Devuelve (nombre, bytes).
 */
internal fun prepararImagenEspecial(bytes: ByteArray, delTeclado: Boolean): Pair<String, ByteArray>? {
    val sello = es.secureaudit.p2pmsg.comun.ahoraMs().toString()
    if (ImagenAnimada.esAnimada(bytes)) {
        val (formato, limpio) = ImagenAnimada.limpiar(bytes) ?: return null
        val pegatina = delTeclado && pegatinaPng(limpio, 64) != null
        val prefijo = if (pegatina) ImagenAnimada.PREFIJO_PEGATINA else ImagenAnimada.PREFIJO_GIF
        return "$prefijo$sello.${formato.extension}" to limpio
    }
    if (!delTeclado) return null
    val png = pegatinaPng(bytes, 512) ?: return null
    return "${ImagenAnimada.PREFIJO_PEGATINA}$sello.png" to png
}

/** Los servicios de GIF de los que se acepta una dirección pegada (Win+. usa GIPHY; Tenor es el de Gboard). */
private val RE_GIF_WEB = Regex("""<img[^>]+src="(https://(?:media\d*\.giphy\.com|i\.giphy\.com|media\.tenor\.com|media\d*\.tenor\.com)/[^"\s<>]+\.(?:gif|webp))"""", RegexOption.IGNORE_CASE)

/** La dirección del GIF en un HTML pegado, si es de un servicio de GIF conocido; si no, null. */
internal fun urlGifConocida(html: String): String? = RE_GIF_WEB.find(html)?.groupValues?.get(1)

/**
 * Descarga por Tor (fallo 126, 14-11) el GIF que el panel de Windows dejó
 * como dirección. El GET por Tor admite 1 MiB, así que de GIPHY se piden
 * primero sus versiones reducidas de la misma dirección (`200.webp`,
 * `200.gif`) y después la original. Devuelve los bytes solo si es una imagen
 * animada; null si no (y entonces se manda el fotograma quieto). Bloquea: IO.
 */
internal fun descargarGifPorTor(tor: es.secureaudit.p2pmsg.transport.TorTransport, url: String): ByteArray? {
    val m = Regex("""^https://([^/]+)(/.*)$""").find(url) ?: return null
    val host = m.groupValues[1]
    val ruta = m.groupValues[2]
    val candidatas = if (host.contains("giphy.com") && ruta.substringAfterLast('/').startsWith("giphy")) {
        val base = ruta.substringBeforeLast('/')
        listOf("$base/200.webp", "$base/200.gif", ruta)
    } else {
        listOf(ruta)
    }
    for (r in candidatas) {
        val respuesta = tor.torHttpGetBytes(host, 443, true, r, accept = "image/webp,image/gif", userAgent = "",
            tope = es.secureaudit.p2pmsg.transport.TOPE_GET, plazoMs = 60_000) ?: continue
        if (respuesta.codigo == 200 && ImagenAnimada.esAnimada(respuesta.cuerpo)) return respuesta.cuerpo
    }
    return null
}
