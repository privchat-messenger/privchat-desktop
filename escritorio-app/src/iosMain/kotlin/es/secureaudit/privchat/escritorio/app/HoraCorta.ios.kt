package es.secureaudit.privchat.escritorio.app

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.dateWithTimeIntervalSince1970

actual fun horaCorta(segundos: Double): String {
    val f = NSDateFormatter()
    // El reloj de Ajustes → Apariencia: 24 h fija, o a. m./p. m. del idioma.
    if (es.secureaudit.p2pmsg.comun.FormatoDeHora.doce) {
        f.setLocalizedDateFormatFromTemplate("hmma")
    } else {
        f.locale = NSLocale(localeIdentifier = "en_US_POSIX")
        f.dateFormat = "HH:mm"
    }
    return f.stringFromDate(NSDate.dateWithTimeIntervalSince1970(segundos))
}
