package es.secureaudit.privchat.escritorio.app

import platform.Foundation.NSDate
import platform.Foundation.NSDateFormatter
import platform.Foundation.NSLocale
import platform.Foundation.dateWithTimeIntervalSince1970

actual fun horaCorta(segundos: Double): String {
    val f = NSDateFormatter()
    // Fija, sin AM/PM: la misma que da formatearHoraDeMensaje para lo de hoy.
    f.locale = NSLocale(localeIdentifier = "en_US_POSIX")
    f.dateFormat = "HH:mm"
    return f.stringFromDate(NSDate.dateWithTimeIntervalSince1970(segundos))
}
