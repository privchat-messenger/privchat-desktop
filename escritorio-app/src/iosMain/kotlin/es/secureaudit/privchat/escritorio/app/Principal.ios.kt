package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.ui.Modifier
import androidx.compose.ui.uikit.OnFocusBehavior
import androidx.compose.ui.window.ComposeUIViewController
import es.secureaudit.privchat.escritorio.RutasIos
import platform.Foundation.NSProcessInfo
import platform.UIKit.UIViewController

/**
 * La entrada de la app de iPhone: el `UIViewController` que Xcode monta como
 * raiz. El perfil vive en `Application Support/PrivChat` (protegido y fuera
 * de la copia de iCloud, ver `RutasIos`) y arti va dentro del binario, asi
 * que la nativa siempre esta.
 */
@Suppress("FunctionName", "unused")
fun MainViewController(): UIViewController = ComposeUIViewController(
    // El teclado (2.22.1): por defecto Compose DESPLAZA la pantalla entera hacia
    // arriba para que el campo quede a la vista, y eso se llevaba fuera de la
    // pantalla la barra del chat («Volver», «Opciones») y, en un chat corto o
    // recien vaciado, el mensaje que se acababa de enviar (medido en el
    // simulador: la burbuja existia y no se veia). Ahora se hace como en
    // Android (`adjustResize`): la pantalla se ENCOGE por encima del teclado
    // con `imePadding`, abajo.
    configure = { onFocusBehavior = OnFocusBehavior.DoNothing },
) {
    // `--estrenar` lo pasa `simctl launch` en las pruebas del simulador, donde
    // no hay quien pulse «Crear»; una app instalada por la App Store no lo lleva.
    // Las copias del selector de ficheros que dejara un proceso anterior.
    androidx.compose.runtime.remember { Ficheros.limpiarEntrada(); true }
    val argumentos = NSProcessInfo.processInfo.arguments
    val dePrueba = argumentos.contains("--estrenar")
    // Las capturas de la App Store (iosApp/capturas.sh): `--demo=<idioma>`
    // siembra contactos de ejemplo y `--pantalla=<cual>` abre esa pantalla.
    // Solo en el simulador: en un iPhone de verdad se ignoran siempre.
    val simulador = NSProcessInfo.processInfo.environment["SIMULATOR_DEVICE_NAME"] != null
    fun valor(clave: String) = argumentos.firstNotNullOfOrNull { (it as? String)?.takeIf { a -> a.startsWith("$clave=") }?.substringAfter('=') }
    val demo = if (simulador && dePrueba) valor("--demo") else null
    // `--fotos=<carpeta del Mac>`: las fotos CC0 de las capturas de las tiendas
    // (Demo.kt, `sembrarDemoTiendas`). El simulador lee rutas del Mac; un
    // iPhone de verdad nunca llega aquí (solo simulador, `--estrenar` y `--demo`).
    androidx.compose.runtime.remember {
        if (demo != null) valor("--fotos")?.let { cargarFotosDeCapturas(it, demo) }
        true
    }
    // `--enlace=<invitación>`: la misma puerta que un Universal Link, para
    // emparejar el simulador con un emulador sin pulsar en Safari (la llamada
    // mixta iPhone↔Android, docs/diseno-videollamadas.md). Solo en el simulador.
    // Una sola vez por arranque (esta lambda se recompone).
    androidx.compose.runtime.remember {
        if (simulador && dePrueba) valor("--enlace")?.let {
            if (it.startsWith("UENJ")) EnlaceEntrante.invitacionDePrueba.value = it else recibirEnlace(it)
        }
        true
    }
    val pantalla = if (simulador && dePrueba) valor("--pantalla") else null
    depositoDePrueba = simulador && dePrueba && argumentos.contains("--deposito")
    Box(Modifier.fillMaxSize().imePadding()) { Raiz(
        RutasIos.porDefecto(), hayNativa = true, estrenarDePrueba = dePrueba,
        abrirDePrueba = dePrueba && argumentos.contains("--abrir"),
        demoDePrueba = demo, pantallaDePrueba = pantalla,
        // `--apariencia=<texto>`: Ajustes → Apariencia para las capturas (fase 3). Solo en el simulador.
        aparienciaDePrueba = if (simulador && dePrueba) valor("--apariencia") else null,
        // Puentes en la prueba del simulador: los de `PRIVCHAT_PUENTES` si
        // los hay (se pasan con `simctl launch --setenv`), y si no, los
        // incorporados. Solo con `--estrenar --puentes` y solo en el simulador.
        puentesDePrueba = if (simulador && dePrueba && argumentos.contains("--puentes")) {
            NSProcessInfo.processInfo.environment["PRIVCHAT_PUENTES"] as? String ?: ""
        } else {
            null
        },
    ) }
}
