package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.apariencia.Acento
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.ic_app
import es.secureaudit.privchat.escritorio.app.recursos.ic_app_ambar
import es.secureaudit.privchat.escritorio.app.recursos.ic_app_azul
import es.secureaudit.privchat.escritorio.app.recursos.ic_app_rosa
import es.secureaudit.privchat.escritorio.app.recursos.ic_app_violeta
import org.jetbrains.compose.resources.DrawableResource

/**
 * **El color del icono de la app** (Ajustes → Apariencia, 19-11-2026): el
 * dibujo de cada color. Son `ic_app.png` con la burbuja recoloreada al claro
 * de cada [Acento] (los mismos que la capa de delante del icono de Android y
 * los iconos alternativos del iPhone en `iosApp/Assets.xcassets/Icono*`).
 */
internal fun recursoIcono(color: Acento): DrawableResource = when (color) {
    Acento.VERDE -> Res.drawable.ic_app
    Acento.AZUL -> Res.drawable.ic_app_azul
    Acento.VIOLETA -> Res.drawable.ic_app_violeta
    Acento.ROSA -> Res.drawable.ic_app_rosa
    Acento.AMBAR -> Res.drawable.ic_app_ambar
}

/** El nombre del fichero dentro de `composeResources/drawable`, para leerlo en crudo (el Dock del Mac). */
internal fun ficheroIcono(color: Acento): String = when (color) {
    Acento.VERDE -> "drawable/ic_app.png"
    else -> "drawable/ic_app_${color.texto}.png"
}

/** El nombre del icono alternativo del iPhone (null = el principal, el verde). */
internal fun iconoAlternativoIos(color: Acento): String? = when (color) {
    Acento.VERDE -> null
    Acento.AZUL -> "IconoAzul"
    Acento.VIOLETA -> "IconoVioleta"
    Acento.ROSA -> "IconoRosa"
    Acento.AMBAR -> "IconoAmbar"
}

/**
 * Si el icono elegido todavía no está puesto porque el sistema no lo dejó
 * (20-11-2026). Solo lo enciende el iPhone: desde iOS 26.1 el aviso del cambio
 * es del sistema, y si iOS pierde el testigo de ese aviso (medido en el
 * simulador con un nombre de icono no declarado; en iPhones reales lo cuentan
 * los foros de Apple) contesta «recurso no disponible» a todo; por lo
 * deducido, hasta reiniciar el teléfono
 * (docs/implementacion.md §4.147; el detalle, en `IconoApp.ios.kt`). La app lo
 * vuelve a pedir al abrir la sesión, al volver al primer plano y al tocar otra
 * vez el color; Apariencia lo dice.
 */
internal val iconoPendiente = androidx.compose.runtime.mutableStateOf(false)
