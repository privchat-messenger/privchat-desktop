@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.aByteArray
import platform.PhotosUI.PHPickerConfiguration
import platform.PhotosUI.PHPickerFilter
import platform.PhotosUI.PHPickerResult
import platform.PhotosUI.PHPickerViewController
import platform.PhotosUI.PHPickerViewControllerDelegateProtocol
import platform.darwin.NSObject
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/*
 * El escáner de documentos en el iPhone (docs/diseno-escaner-pdf.md §6).
 *
 * Desde el 13-11 (decisión del usuario, O65 de docs/diseno-apariencia.md) es
 * el mismo que en Android: la cámara propia con la hoja resaltada en vivo,
 * disparo automático, linterna y disparador (`CamaraEscanerIos.kt`), y el
 * recorte y las páginas de la pantalla común (`Escaner.kt`). Ya no se usa el
 * escáner del sistema (VisionKit, `VNDocumentCameraViewController`).
 *
 * El simulador no tiene cámara: allí `escanerConCamara` es falso y la entrada
 * del menú es «PDF de imágenes», como en el PC.
 */

private fun enPrincipal(bloque: () -> Unit) = dispatch_async(dispatch_get_main_queue()) { bloque() }

/** Si hay cámara se escanea con ella; se mira una vez (no cambia con la app abierta). */
private val hayCamaraParaEscaner: Boolean by lazy { camaraTraseraEscaner() != null }

actual val escanerConCamara: Boolean
    get() = hayCamaraParaEscaner

/**
 * Ya no se llama: la cámara del escáner es la pantalla común
 * (`VistaCamaraEscaner`). Queda porque el `expect` de `Plataforma.kt` sigue
 * ahí; si se quita, se quita también esto y el del PC.
 */
actual fun abrirEscanerSistema(alPaginas: (List<ByteArray>?) -> Unit) = alPaginas(null)

// ---------------- Varias fotos de la fototeca ----------------

private var delegadoVarias: DelegadoVarias? = null

private class DelegadoVarias(private val fin: (List<() -> ByteArray?>) -> Unit) :
    NSObject(), PHPickerViewControllerDelegateProtocol {
    override fun picker(picker: PHPickerViewController, didFinishPicking: List<*>) {
        picker.dismissViewControllerAnimated(true, completion = null)
        val resultados = didFinishPicking.filterIsInstance<PHPickerResult>()
        if (resultados.isEmpty()) return fin(emptyList())
        // Cada foto llega por su lado y en el orden que quiera; se guardan en
        // su sitio y se contesta cuando están todas.
        val datos = arrayOfNulls<ByteArray>(resultados.size)
        var quedan = resultados.size
        resultados.forEachIndexed { i, r ->
            r.itemProvider.loadDataRepresentationForTypeIdentifier("public.image") { d, _ ->
                enPrincipal {
                    datos[i] = d?.aByteArray()
                    quedan--
                    if (quedan == 0) fin(datos.map { b -> { b } })
                }
            }
        }
    }
}

/**
 * El selector de fotos del sistema con selección múltiple: corre fuera de la
 * app y no pide permiso a la fototeca. Las fotos se usan como páginas (con
 * el mismo recorte que en el PC) y el PDF las codifica desde los píxeles, sin
 * sus metadatos.
 */
actual fun elegirImagenes(titulo: String, alElegir: (List<() -> ByteArray?>) -> Unit) {
    val delante = controladorDelante() ?: return alElegir(emptyList())
    val configuracion = PHPickerConfiguration()
    configuracion.filter = PHPickerFilter.imagesFilter
    // 0 es «sin límite» para PHPicker; el tope de páginas lo pone la pantalla.
    configuracion.selectionLimit = 0
    // Por orden de selección: es el orden de las páginas.
    configuracion.selection = platform.PhotosUI.PHPickerConfigurationSelectionOrdered
    val selector = PHPickerViewController(configuration = configuracion)
    val d = DelegadoVarias { lista ->
        delegadoVarias = null
        alElegir(lista)
    }
    delegadoVarias = d
    selector.delegate = d
    delante.presentViewController(selector, animated = true, completion = null)
}
