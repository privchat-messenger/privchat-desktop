package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.escritorio.app.recursos.Res
import org.jetbrains.compose.resources.ExperimentalResourceApi
import java.awt.RenderingHints
import java.awt.Taskbar
import java.awt.geom.RoundRectangle2D
import java.awt.image.BufferedImage
import javax.imageio.ImageIO

/**
 * El icono del Dock del Mac con el color elegido (Ajustes → Apariencia,
 * 19-11-2026). En Windows y Linux basta con el icono de la ventana; en el Mac
 * el Dock no lo mira y hace falta `Taskbar.setIconImage`, que solo dura
 * mientras la app está abierta (el Finder y el Launchpad siguen con el del
 * paquete).
 *
 * El dibujo es cuadrado; en el Dock se pinta como los iconos del Mac, un
 * cuadrado redondeado de 824 sobre 1024 con su margen. El verde no se pone
 * mientras no se haya cambiado nada: así, sin tocar el ajuste, el Dock enseña
 * el icono del paquete tal cual.
 */
internal object IconoDock {
    @Volatile private var tocado = false

    @OptIn(ExperimentalResourceApi::class)
    suspend fun poner(color: Acento) {
        if (color == Acento.VERDE && !tocado) return
        val barra = runCatching {
            if (Taskbar.isTaskbarSupported()) Taskbar.getTaskbar().takeIf { it.isSupported(Taskbar.Feature.ICON_IMAGE) } else null
        }.getOrNull() ?: return
        runCatching {
            val original = ImageIO.read(Res.readBytes(ficheroIcono(color)).inputStream()) ?: return
            barra.iconImage = redondeado(original)
            tocado = true
        }.onFailure { Registro.w("IconoDock", "No se pudo poner el icono del Dock", it) }
    }

    private fun redondeado(original: BufferedImage): BufferedImage {
        val lado = 1024
        val cara = 824
        val margen = (lado - cara) / 2.0
        val salida = BufferedImage(lado, lado, BufferedImage.TYPE_INT_ARGB)
        val g = salida.createGraphics()
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            g.clip = RoundRectangle2D.Double(margen, margen, cara.toDouble(), cara.toDouble(), 370.0, 370.0)
            g.drawImage(original, margen.toInt(), margen.toInt(), cara, cara, null)
        } finally {
            g.dispose()
        }
        return salida
    }
}
