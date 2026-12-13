package es.secureaudit.privchat.escritorio.app

import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.ahoraNanos
import es.secureaudit.privchat.apariencia.Acento
import platform.Foundation.NSBundle
import platform.Foundation.NSCocoaErrorDomain
import platform.Foundation.NSError
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationState
import platform.UIKit.alternateIconName
import platform.UIKit.setAlternateIconName
import platform.UIKit.supportsAlternateIcons

/*
 * El color del icono en el iPhone (Ajustes → Apariencia): un icono alternativo
 * del sistema. Los iconos van en `iosApp/Assets.xcassets/Icono*.appiconset` y
 * en `ASSETCATALOG_COMPILER_ALTERNATE_APPICON_NAMES` del proyecto.
 *
 * Cómo lo hace iOS desde la 26.1 (medido el 20/21-11-2026 en el SIMULADOR de
 * iOS 26.3.1, en el registro y en el código de `lsd`, con el banco de
 * `iosApp/banco-icono/`; docs/implementacion.md §4.147; en un iPhone físico no
 * se ha medido: allí es deducido, el código del lado de la app es el mismo): el
 * aviso «Has cambiado el icono» ya no lo pinta la app, lo presenta el sistema
 * en otro proceso.
 *
 *  - El icono se cambia ANTES de salir el aviso. La respuesta no llega hasta
 *    que la persona pulsa OK, y el aviso no se cierra solo: pueden ser minutos.
 *  - Con el aviso en pantalla la app está INACTIVA (no en segundo plano), y lo
 *    sigue estando cuando llega la respuesta; vuelve a activa un instante después.
 *  - Con una petición sin contestar, LEER `alternateIconName` se queda
 *    esperando al OK: en el hilo principal congela la app entera.
 *  - Pedir con la app no activa contesta «cancelado» (NSCocoaErrorDomain 3072)
 *    sin hacer nada. Dos peticiones seguidas con la app activa enseñan dos avisos.
 *  - Si el aviso se cierra sin OK (otra app pasa delante), contesta
 *    NSPOSIXErrorDomain 54 con el icono YA cambiado.
 *  - `lsd` guarda un testigo por app mientras dura el aviso. Si la petición
 *    lleva un nombre que el Info.plist no declara, iOS no lo suelta nunca: todo
 *    lo siguiente contesta NSPOSIXErrorDomain 35 hasta que muere `lsd` (ni
 *    cerrar la app ni reinstalarla lo arreglan); en un teléfono, deducido:
 *    hasta reiniciarlo.
 *
 * De ahí las reglas de este fichero:
 *
 *  - nunca se pide un nombre que el paquete no declare;
 *  - una sola petición a la vez, sin plazo: la siguiente espera a la respuesta;
 *  - mientras hay una sin contestar no se lee `alternateIconName`;
 *  - solo con la app activa; lo que no se pudo pedir se pide al volver a activa;
 *  - no se pide lo que ya está puesto (cada petición enseña el aviso);
 *  - lo que manda es el icono que queda puesto, no el error.
 *
 * El simulador de iOS 26 tiene además un fallo propio: su `lsd` no encuentra
 * el paquete del aviso, contesta «error de entrada/salida» (5) con el icono ya
 * cambiado y se queda con el testigo, así que solo entra un cambio por
 * arranque. No es de la app ni pasa por aquí: `iosApp/banco-icono/` lo arregla
 * en el simulador de pruebas.
 */

private const val TAG = "IconoApp"

/** Tras un rechazo, la vuelta al primer plano no insiste antes de este plazo (un toque en Apariencia, sí). */
private const val ESPERA_TRAS_RECHAZO_MS = 60_000L

/** «Cancelado»: iOS no hizo nada porque la app no estaba activa (NSUserCancelledError). */
private const val CANCELADO = 3072L

/** Cuántos «cancelado» seguidos se repiten solos antes de darlo por rechazado. */
private const val MAX_CANCELADOS = 3

/** Los iconos alternativos que declara el paquete (Info.plist → CFBundleIcons → CFBundleAlternateIcons). */
private val iconosDeclarados: Set<String> by lazy {
    val iconos = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleIcons") as? Map<*, *>
    val alternativos = iconos?.get("CFBundleAlternateIcons") as? Map<*, *>
    alternativos?.keys?.filterIsInstance<String>()?.toSet().orEmpty()
}

/** Sin los iconos dentro del paquete no hay nada que poner: «No disponible». */
actual val iconoAppDisponible: Boolean
    get() = UIApplication.sharedApplication.supportsAlternateIcons && iconosDeclarados.isNotEmpty()

/** El estado de la petición. Todo se toca en el hilo principal. */
private object CambioDeIcono {
    /** Lo último que se eligió: es lo que tiene que quedar puesto. */
    var elegido: Acento? = null

    /** Hay una petición sin contestar: su aviso sigue en pantalla. */
    var enCurso = false

    /** Cuándo rechazó iOS la última (ms del reloj monotónico); -1 = no ha rechazado. */
    var rechazadoEn = -1L

    /** «Cancelados» seguidos. */
    var cancelados = 0

    var observando = false
}

/**
 * Pide el icono de [color] si no es el que está puesto. Se llama al abrir la
 * sesión (por si el guardado no llegó a ponerse) y al elegir en Apariencia.
 */
actual fun aplicarIconoApp(color: Acento) = enHiloPrincipal {
    CambioDeIcono.elegido = color
    // Un toque o una apertura de sesión es un intento nuevo: sin esperas del rechazo anterior.
    CambioDeIcono.rechazadoEn = -1L
    CambioDeIcono.cancelados = 0
    observarVueltas()
    pedirIcono(insistir = true)
}

/**
 * Al volver la app a activa se mira si lo elegido sigue sin ponerse: pasa
 * justo después de cerrarse el aviso del sistema, y cuando la persona vuelve a
 * abrir PrivChat tras un rechazo.
 */
private fun observarVueltas() {
    if (CambioDeIcono.observando) return
    CambioDeIcono.observando = true
    NSNotificationCenter.defaultCenter.addObserverForName(
        UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue,
    ) { pedirIcono(insistir = false) }
}

private fun pedirIcono(insistir: Boolean) {
    val estado = CambioDeIcono
    val color = estado.elegido ?: return
    // Lo primero: con una petición sin contestar no se toca nada de iOS. Leer
    // el icono de ahora se quedaría esperando al OK con la app congelada.
    // Cuando conteste se mira otra vez qué hay elegido.
    if (estado.enCurso) return
    if (!iconoAppDisponible) return
    val app = UIApplication.sharedApplication
    val nombre = iconoAlternativoIos(color)
    val puesto = app.alternateIconName
    if (puesto == nombre) {
        estado.rechazadoEn = -1L
        estado.cancelados = 0
        iconoPendiente.value = false
        return
    }
    // Un nombre que el paquete no declara deja a iOS sin cambiar de icono
    // hasta reiniciar el teléfono: no se pide jamás.
    if (nombre != null && nombre !in iconosDeclarados) {
        Registro.w(TAG, "El paquete no declara el icono $nombre: no se pide")
        iconoPendiente.value = false
        return
    }
    // Sin la app activa iOS lo cancela: se pedirá al volver a activa.
    if (app.applicationState != UIApplicationState.UIApplicationStateActive) return
    val ahora = ahoraNanos() / 1_000_000
    if (!insistir && estado.rechazadoEn >= 0 && ahora - estado.rechazadoEn < ESPERA_TRAS_RECHAZO_MS) return
    estado.enCurso = true
    Registro.i(TAG, "Se pide el icono ${nombre ?: "principal"} (ahora ${puesto ?: "principal"})")
    // La respuesta llega cuando la persona cierra el aviso. Se pasa al hilo
    // principal por si iOS la entrega en otro.
    app.setAlternateIconName(nombre) { error: NSError? ->
        enHiloPrincipal { alContestar(nombre, error) }
    }
}

private fun alContestar(nombre: String?, error: NSError?) {
    val estado = CambioDeIcono
    // Ya ha contestado: leer el icono vuelve a ser inmediato.
    estado.enCurso = false
    val app = UIApplication.sharedApplication
    val puesto = app.alternateIconName
    if (error != null) Registro.w(TAG, "El sistema contestó ${motivo(error)}; icono puesto: ${puesto == nombre}")
    else Registro.i(TAG, "Icono cambiado a ${nombre ?: "principal"}")
    val color = estado.elegido ?: return
    val quiere = iconoAlternativoIos(color)
    val cancelado = error != null && error.domain == NSCocoaErrorDomain && error.code == CANCELADO
    when {
        // Lo que manda es el icono que queda puesto: si el aviso se cierra sin
        // OK iOS contesta con error y SÍ lo ha cambiado (y el simulador sin
        // arreglar, «error de entrada/salida»).
        puesto == quiere -> {
            estado.rechazadoEn = -1L
            estado.cancelados = 0
            iconoPendiente.value = false
        }
        // Mientras tanto se eligió otro. Aquí la app sigue inactiva y iOS lo
        // cancelaría: se pide al volver a activa (enseguida), o ya si lo está.
        // El que se pide ahora no ha sido rechazado: la espera era del otro.
        quiere != nombre -> {
            estado.rechazadoEn = -1L
            pedirIcono(insistir = true)
        }
        // iOS no hizo nada porque la app no estaba activa: igual, sin dar la nota.
        cancelado && estado.cancelados < MAX_CANCELADOS -> {
            estado.cancelados++
            estado.rechazadoEn = -1L
            pedirIcono(insistir = true)
        }
        else -> {
            estado.rechazadoEn = ahoraNanos() / 1_000_000
            iconoPendiente.value = true
        }
    }
}

/**
 * El error con lo que dice iOS de dónde sale: la función de LaunchServices
 * distingue el testigo cogido (`iconChangeAlertTokenForIdentity`) del aviso
 * que no se pudo presentar. Son nombres de código de Apple, nada de la persona.
 */
private fun motivo(error: NSError): String {
    val info = error.userInfo
    val detalle = listOfNotNull(
        (info["NSDebugDescription"] as? String)?.takeIf { it.isNotBlank() },
        (info["_LSFunction"] as? String)?.takeIf { it.isNotBlank() },
    ).joinToString("; ")
    return "${error.domain} ${error.code}" + if (detalle.isEmpty()) "" else " ($detalle)"
}
