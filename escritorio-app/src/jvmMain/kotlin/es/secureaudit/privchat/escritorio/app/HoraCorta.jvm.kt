package es.secureaudit.privchat.escritorio.app

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// El reloj de Ajustes → Apariencia: 24 h o a. m./p. m. (FormatoDeHora).
private fun horaCortaFormato(): DateTimeFormatter = DateTimeFormatter.ofPattern(es.secureaudit.p2pmsg.comun.FormatoDeHora.patron(), localeDeLasFechas())

actual fun horaCorta(segundos: Double): String =
    Instant.ofEpochMilli((segundos * 1000).toLong()).atZone(ZoneId.systemDefault()).format(horaCortaFormato())
