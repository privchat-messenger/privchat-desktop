package es.secureaudit.privchat.escritorio.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.remember
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.apariencia.Apariencia
import es.secureaudit.privchat.apariencia.PaletaApariencia
import org.jetbrains.compose.resources.Font
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.roboto

/**
 * **La misma paleta que el telefono**, color por color.
 *
 * No es una copia por comodidad: en PrivChat un color **significa** algo --el
 * verde es «verificado» y el rojo es «esto no se deshace»--, y si el escritorio
 * usara otros dos verdes, la misma persona leeria dos cosas distintas en dos
 * pantallas de la misma aplicacion. Por lo mismo no hay color dinamico.
 *
 * El oscuro es el de por defecto, como en la app; el claro existe porque lo
 * tienen todas las mensajerias y hay quien no lee bien sobre oscuro.
 */

// Oscuro
private val Ink = Color(0xFF0B0E11)
private val InkElevated = Color(0xFF14181D)
private val InkHigh = Color(0xFF1C222A)
private val Outline = Color(0xFF2B333D)
private val Mint = Color(0xFF5EE3A1)
private val MintDeep = Color(0xFF0E3D2A)
private val MintSoft = Color(0xFFB6F5D6)
private val Alert = Color(0xFFFF6B6B)
private val AlertContainer = Color(0xFF3A1214)
private val TextPrimary = Color(0xFFE8EDF2)
private val TextMuted = Color(0xFF97A3B0)

// Claro
private val Paper = Color(0xFFF5F7FA)
private val PaperElevated = Color(0xFFFFFFFF)
private val PaperHigh = Color(0xFFE7ECF1)
private val OutlineLight = Color(0xFFC9D2DB)
private val MintDark = Color(0xFF0F7A52)
private val MintPale = Color(0xFFD3F3E3)
private val MintInk = Color(0xFF0A4A31)
private val AlertDark = Color(0xFFB3261E)
private val AlertPale = Color(0xFFFCE4E2)
private val TextOnPaper = Color(0xFF14181D)
private val TextMutedOnPaper = Color(0xFF5B6773)

private val Oscuro = darkColorScheme(
    primary = Mint,
    onPrimary = Ink,
    primaryContainer = MintDeep,
    onPrimaryContainer = MintSoft,
    secondary = MintSoft,
    onSecondary = Ink,
    background = Ink,
    onBackground = TextPrimary,
    surface = Ink,
    onSurface = TextPrimary,
    surfaceVariant = InkHigh,
    onSurfaceVariant = TextMuted,
    error = Alert,
    onError = Ink,
    errorContainer = AlertContainer,
    onErrorContainer = Alert,
    outline = Outline,
    outlineVariant = Outline,
    surfaceContainer = InkElevated,
    surfaceContainerHigh = InkHigh,
    surfaceContainerHighest = InkHigh,
)

private val Claro = lightColorScheme(
    primary = MintDark,
    onPrimary = PaperElevated,
    primaryContainer = MintPale,
    onPrimaryContainer = MintInk,
    secondary = MintDark,
    onSecondary = PaperElevated,
    background = Paper,
    onBackground = TextOnPaper,
    surface = Paper,
    onSurface = TextOnPaper,
    surfaceVariant = PaperHigh,
    onSurfaceVariant = TextMutedOnPaper,
    error = AlertDark,
    onError = PaperElevated,
    errorContainer = AlertPale,
    onErrorContainer = AlertDark,
    outline = OutlineLight,
    outlineVariant = OutlineLight,
    surfaceContainer = PaperElevated,
    surfaceContainerHigh = PaperHigh,
    surfaceContainerHighest = PaperHigh,
)

/**
 * «Negro» (fase 3 de docs/diseno-apariencia.md, §5): el oscuro con el fondo a
 * `#000000` y las tarjetas un escalón por encima, como en Android.
 */
private val Negro = Oscuro.copy(
    background = Color(PaletaApariencia.NEGRO_FONDO),
    surface = Color(PaletaApariencia.NEGRO_FONDO),
    surfaceContainer = Color(PaletaApariencia.NEGRO_ELEVADO),
)

/**
 * El color de la app elegido (O4): el `primary` y su familia salen del
 * [Acento]; el resto del esquema no cambia. Con VERDE, los de siempre exactos.
 */
private fun ColorScheme.conAcento(a: Acento, oscuro: Boolean): ColorScheme = copy(
    primary = Color(a.color(oscuro)),
    onPrimary = Color(a.sobre(oscuro)),
    primaryContainer = Color(a.contenedor(oscuro)),
    onPrimaryContainer = Color(a.sobreContenedor(oscuro)),
    secondary = Color(if (oscuro) a.sobreContenedorOscuro else a.claro),
)

/**
 * El color de lo que **significa** algo (O4): verificado en persona,
 * entregado, conectado, cifrado. Desde el 14-11 (el usuario, viéndolo en las
 * cinco plataformas) sigue el color de la app; se mantiene aparte para poder
 * separarlo otra vez sin volver a clasificar los 55 sitios.
 */
val LocalVerificado = staticCompositionLocalOf { Color(PaletaApariencia.VERIFICADO_OSCURO) }

/** Atajo de [LocalVerificado], para escribir `colorVerificado` donde antes ponía `colorScheme.primary`. */
val colorVerificado: Color
    @Composable get() = LocalVerificado.current

/** El fondo suave de «verificado» y su texto (la banda de «el código coincide»), también fijos. */
val LocalVerificadoContenedor = staticCompositionLocalOf { Color(Acento.VERDE.contenedorOscuro) to Color(Acento.VERDE.sobreContenedorOscuro) }

val colorVerificadoContenedor: Color
    @Composable get() = LocalVerificadoContenedor.current.first

val colorSobreVerificadoContenedor: Color
    @Composable get() = LocalVerificadoContenedor.current.second

/** La apariencia vigente (Ajustes → Apariencia), para las burbujas, la lista y los fondos. */
val LocalApariencia = staticCompositionLocalOf { Apariencia() }

/** Guardar y aplicar una apariencia nueva desde Ajustes: lo pone [Aplicacion]. */
val LocalCambiarApariencia = staticCompositionLocalOf<(Apariencia) -> Unit> { {} }

/**
 * El tema de la interfaz común. [apariencia] trae el resto de Ajustes →
 * Apariencia: la escala de letra **multiplica** la del sistema (en el iPhone,
 * el «Tamaño del texto» de iOS; en el PC es 1) y lo demás lo leen las
 * pantallas de [LocalApariencia]. Con los valores por defecto, lo de siempre.
 */
@Composable
fun TemaPrivChat(
    oscuro: Boolean = true,
    negro: Boolean = false,
    apariencia: Apariencia = Apariencia(),
    contenido: @Composable () -> Unit,
) {
    val sistema = LocalDensity.current
    val conLetra = if (apariencia.letra == 100) sistema else Density(sistema.density, sistema.fontScale * apariencia.escalaLetra)
    CompositionLocalProvider(
        LocalApariencia provides apariencia,
        // Decisión del usuario (14-11, viéndolo): verificado, entregado y conectado
        // también llevan el color de la app.
        LocalVerificado provides Color(apariencia.acento.color(oscuro || negro)),
        LocalVerificadoContenedor provides (Color(apariencia.acento.contenedor(oscuro || negro)) to Color(apariencia.acento.sobreContenedor(oscuro || negro))),
        LocalDensity provides conLetra,
    ) {
        MaterialTheme(
            colorScheme = when {
                negro -> Negro
                oscuro -> Oscuro
                else -> Claro
            }.conAcento(apariencia.acento, oscuro || negro),
            typography = tipografiaRoboto(),
            content = contenido,
        )
    }
}

/**
 * **La letra de Android** (fase 2 de docs/diseno-apariencia.md, P7): Roboto
 * 3.015, la de Android 15, en un solo fichero variable (pesos 100-900) sacado
 * del layoutlib de Android Studio. Licencia SIL OFL 1.1: va en la atribución
 * de terceros (§12, O9). Android no cambia ningún tamaño de Material 3
 * (`ui/theme/Type.kt` solo repite `bodyLarge`), así que aquí tampoco: los
 * estilos por defecto, con Roboto. Lo que Roboto no tiene (el chino) lo pone
 * la fuente del sistema, como en Android.
 */
@Composable
private fun tipografiaRoboto(): Typography {
    val roboto = FontFamily(
        Font(Res.font.roboto, FontWeight.Normal),
        Font(Res.font.roboto, FontWeight.Medium),
        Font(Res.font.roboto, FontWeight.SemiBold),
        Font(Res.font.roboto, FontWeight.Bold),
    )
    val base = Typography()
    return remember(roboto) {
        Typography(
            displayLarge = base.displayLarge.copy(fontFamily = roboto),
            displayMedium = base.displayMedium.copy(fontFamily = roboto),
            displaySmall = base.displaySmall.copy(fontFamily = roboto),
            headlineLarge = base.headlineLarge.copy(fontFamily = roboto),
            headlineMedium = base.headlineMedium.copy(fontFamily = roboto),
            headlineSmall = base.headlineSmall.copy(fontFamily = roboto),
            titleLarge = base.titleLarge.copy(fontFamily = roboto),
            titleMedium = base.titleMedium.copy(fontFamily = roboto),
            titleSmall = base.titleSmall.copy(fontFamily = roboto),
            bodyLarge = base.bodyLarge.copy(fontFamily = roboto),
            bodyMedium = base.bodyMedium.copy(fontFamily = roboto),
            bodySmall = base.bodySmall.copy(fontFamily = roboto),
            labelLarge = base.labelLarge.copy(fontFamily = roboto),
            labelMedium = base.labelMedium.copy(fontFamily = roboto),
            labelSmall = base.labelSmall.copy(fontFamily = roboto),
        )
    }
}

// El color del avatar está en Componentes.kt (`tonoDeAvatar`), con la cuenta de Android.
