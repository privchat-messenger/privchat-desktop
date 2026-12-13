package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import es.secureaudit.privchat.escritorio.app.recursos.miperfil_sin_portada
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.fondo_garabatos
import es.secureaudit.privchat.escritorio.app.recursos.fondo_hojas
import es.secureaudit.privchat.escritorio.app.recursos.fondo_lineas
import es.secureaudit.privchat.escritorio.app.recursos.fondo_menu
import es.secureaudit.privchat.escritorio.app.recursos.fondo_none
import es.secureaudit.privchat.escritorio.app.recursos.fondo_por_defecto
import es.secureaudit.privchat.escritorio.app.recursos.fondo_ondas
import es.secureaudit.privchat.escritorio.app.recursos.fondo_puntos
import es.secureaudit.privchat.escritorio.app.recursos.fondo_privchat
import es.secureaudit.privchat.escritorio.app.recursos.fondo_rejilla
import es.secureaudit.privchat.escritorio.app.recursos.ic_marca
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Los fondos de chat de la app de Android (1.12.1), tal cual: seis degradados
 * y seis losetas vectoriales en mosaico, nada del usuario. El token se
 * guarda por chat en los ajustes locales (`fondo:<chatId>`) y no viaja.
 */
object FondosChat {
    val DEGRADADOS = listOf("oceano", "bosque", "ocaso", "lavanda", "arena", "grafito")

    /** El fondo de serie (O98): el mismo token que `Apariencia.FONDO_DE_SERIE`. */
    const val DE_SERIE = es.secureaudit.privchat.apariencia.Apariencia.FONDO_DE_SERIE

    val PATRONES: Map<String, DrawableResource> = linkedMapOf(
        // O98 (14-11): el de serie, garabatos propios (herramientas/fondos/fondo_privchat.py).
        DE_SERIE to Res.drawable.fondo_privchat,
        "puntos" to Res.drawable.fondo_puntos,
        "lineas" to Res.drawable.fondo_lineas,
        "rejilla" to Res.drawable.fondo_rejilla,
        "ondas" to Res.drawable.fondo_ondas,
        "hojas" to Res.drawable.fondo_hojas,
        "garabatos" to Res.drawable.fondo_garabatos,
    )

    val TOKENS: List<String> = DEGRADADOS + PATRONES.keys

    internal fun colores(token: String): Pair<Color, Color>? = when (token) {
        "oceano" -> Color(0xFF1565C0) to Color(0xFF00838F)
        "bosque" -> Color(0xFF2E7D32) to Color(0xFF1B5E20)
        "ocaso" -> Color(0xFFEF6C00) to Color(0xFF880E4F)
        "lavanda" -> Color(0xFF6A1B9A) to Color(0xFF283593)
        "arena" -> Color(0xFFBCAAA4) to Color(0xFF8D6E63)
        "grafito" -> Color(0xFF546E7A) to Color(0xFF263238)
        else -> null
    }

    fun brocha(token: String?): Brush? {
        val (arriba, abajo) = colores(token ?: return null) ?: return null
        return Brush.verticalGradient(listOf(arriba.copy(alpha = 0.20f), abajo.copy(alpha = 0.30f)))
    }

    fun patron(token: String?): DrawableResource? = token?.let { PATRONES[it] }

    val LADO_LOSETA = 96.dp

    /** La del fondo de serie es grande (360 dp, ~25 garabatos): que no se vea repetirse. */
    val LADO_LOSETA_SERIE = 360.dp

    const val ALFA_PATRON = 30f / 255f

    /**
     * «Sin fondo» elegido en el chat (O24): ninguno, aunque Ajustes → Apariencia
     * tenga uno por defecto. Vacío (o nada) es «el de Apariencia».
     */
    const val NINGUNO = "ninguno"

    /**
     * La clave del motor (`ChatEngine.setChatBackground`, `fondo_<id>`), la
     * misma que Android: así un fondo viaja en la copia entre plataformas.
     * Hasta el 14-11 la común usaba la suya, `fondo:<id>` ([leer] la migra).
     */
    fun clave(chatId: String) = "fondo_$chatId"

    private fun claveVieja(chatId: String) = "fondo:$chatId"

    /** El fondo guardado del chat; si solo estaba en la clave vieja de la común, lo pasa a la buena. */
    fun leer(ajustes: es.secureaudit.p2pmsg.storage.SecureStorage, chatId: String): String? {
        ajustes.getSetting(clave(chatId))?.ifBlank { null }?.let { return it }
        val viejo = ajustes.getSetting(claveVieja(chatId))?.ifBlank { null } ?: return null
        ajustes.setSetting(clave(chatId), viejo)
        ajustes.setSetting(claveVieja(chatId), "")
        return viejo
    }
}

/** La loseta vectorial rasterizada a un bitmap de 96 dp y repetida: lo mismo que hace Android con el drawable. */
@Composable
private fun brochaPatron(
    loseta: DrawableResource,
    lado: androidx.compose.ui.unit.Dp = FondosChat.LADO_LOSETA,
    alfa: Float = FondosChat.ALFA_PATRON,
): Brush {
    val pintor: Painter = painterResource(loseta)
    val density = LocalDensity.current
    val direccion = LocalLayoutDirection.current
    val color = MaterialTheme.colorScheme.onSurface
    return remember(pintor, color, density, lado, alfa) {
        val px = with(density) { lado.roundToPx() }.coerceAtLeast(1)
        val bitmap = ImageBitmap(px, px)
        CanvasDrawScope().draw(density, direccion, Canvas(bitmap), Size(px.toFloat(), px.toFloat())) {
            with(pintor) { draw(size, alpha = alfa, colorFilter = ColorFilter.tint(color)) }
        }
        ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
    }
}

@Composable
fun Modifier.fondoDeChat(token: String?): Modifier {
    val loseta = FondosChat.patron(token)
    // El de serie va sobre un degradado suave del color de la app, en diagonal.
    if (token == FondosChat.DE_SERIE && loseta != null) return background(brochaSerie()).background(brochaPatron(loseta, FondosChat.LADO_LOSETA_SERIE))
    if (loseta != null) return background(brochaPatron(loseta))
    val brocha = FondosChat.brocha(token) ?: return this
    return background(brocha)
}

/** El degradado de debajo del fondo de serie: el color de la app, muy suave, en diagonal. */
@Composable
private fun brochaSerie(): Brush {
    val acento = MaterialTheme.colorScheme.primary
    return remember(acento) { Brush.linearGradient(listOf(acento.copy(alpha = 0.13f), acento.copy(alpha = 0.03f))) }
}

@Composable
fun DialogoFondo(actual: String?, alCerrar: () -> Unit, alElegir: (String?) -> Unit) {
    AlertDialog(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        onDismissRequest = alCerrar,
        title = { Text(stringResource(Res.string.fondo_menu)) },
        text = {
            Column {
                FondosChat.TOKENS.chunked(3).forEachIndexed { indice, fila ->
                    if (indice > 0) Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        fila.forEach { token -> MuestraFondo(token, token == actual) { alElegir(token) } }
                    }
                }
                Spacer(Modifier.height(6.dp))
                // O24: «Sin fondo» es ninguno aunque haya uno por defecto, y
                // «El de Apariencia» vuelve al de por defecto (vacío).
                TextButton(onClick = { alElegir(FondosChat.NINGUNO) }) {
                    Text(stringResource(Res.string.fondo_none))
                    if (actual == FondosChat.NINGUNO) {
                        Spacer(Modifier.width(8.dp))
                        IconoPc(Res.drawable.ic_marca, stringResource(Res.string.fondo_none), Modifier.size(16.dp))
                    }
                }
                TextButton(onClick = { alElegir(null) }) {
                    Text(stringResource(Res.string.fondo_por_defecto))
                    if (actual == null) {
                        Spacer(Modifier.width(8.dp))
                        IconoPc(Res.drawable.ic_marca, stringResource(Res.string.fondo_por_defecto), Modifier.size(16.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = alCerrar) { Text(stringResource(Res.string.cancel)) } },
    )
}

/** Una muestra tocable de un fondo; también la usa Ajustes → Apariencia (fondo por defecto). */
@Composable
internal fun MuestraFondo(token: String, activa: Boolean, tam: androidx.compose.ui.unit.Dp = 64.dp, alPulsar: () -> Unit) {
    val loseta = FondosChat.patron(token)
    val brocha = if (loseta != null) brochaPatron(loseta) else FondosChat.brocha(token) ?: return
    val serie = if (token == FondosChat.DE_SERIE) brochaSerie() else null
    Box(
        Modifier
            .size(tam)
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .then(if (serie != null) Modifier.background(serie, RoundedCornerShape(12.dp)) else Modifier)
            .background(brocha, RoundedCornerShape(12.dp))
            .border(
                width = if (activa) 2.dp else 1.dp,
                color = if (activa) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(12.dp),
            )
            .clickable(onClick = alPulsar),
        contentAlignment = Alignment.Center,
    ) {
        if (activa) IconoPc(Res.drawable.ic_marca, token, Modifier.size(20.dp))
    }
}

/**
 * §19.3 (O111, 16-11): la portada del perfil son los mismos fondos que el
 * chat, por su nombre. Un nombre que esta versión no conoce (o ninguno) es
 * «sin portada», y el perfil se ve como antes.
 */
internal fun portadaConocida(token: String?): String? = token?.takeIf { it in FondosChat.TOKENS }

/** El alto de la portada (§19.1): unos 120 dp. */
internal val ALTO_PORTADA = 120.dp

/**
 * La portada pintada: los degradados con su color entero (detrás de los
 * mensajes van al 20-30 % para no estorbar la lectura; aquí no hay nada que
 * leer encima) y los dibujos sobre un degradado del color de la app, más
 * marcados que en el chat.
 */
@Composable
internal fun Modifier.fondoDePortada(token: String?): Modifier {
    val conocida = portadaConocida(token) ?: return this
    val loseta = FondosChat.patron(conocida)
    if (loseta != null) {
        val acento = MaterialTheme.colorScheme.primary
        val base = remember(acento) { Brush.linearGradient(listOf(acento.copy(alpha = 0.45f), acento.copy(alpha = 0.12f))) }
        val lado = if (conocida == FondosChat.DE_SERIE) FondosChat.LADO_LOSETA_SERIE else FondosChat.LADO_LOSETA
        return background(MaterialTheme.colorScheme.surfaceContainerHigh).background(base).background(brochaPatron(loseta, lado, alfa = 0.30f))
    }
    val (arriba, abajo) = FondosChat.colores(conocida) ?: return this
    return background(Brush.linearGradient(listOf(arriba, abajo)))
}

/** Una muestra de portada para el selector (§19.3); [token] null es «Sin portada». */
@Composable
internal fun MuestraPortada(token: String?, activa: Boolean, modifier: Modifier = Modifier, alPulsar: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .fondoDePortada(token)
            .border(
                width = if (activa) 2.dp else 1.dp,
                color = if (activa) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(10.dp),
            )
            .clickable(onClick = alPulsar)
            .semantics { contentDescription = "portada-${token ?: "ninguna"}" },
        contentAlignment = Alignment.Center,
    ) {
        if (token == null) {
            Text(
                stringResource(Res.string.miperfil_sin_portada),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.padding(4.dp),
            )
        } else if (activa) {
            Box(Modifier.size(26.dp).background(Color.Black.copy(alpha = 0.45f), CircleShape), contentAlignment = Alignment.Center) {
                IconoPc(Res.drawable.ic_marca, token, tamano = 18.dp, color = Color.White)
            }
        }
    }
}
