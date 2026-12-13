package es.secureaudit.privchat.escritorio.app

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val HORA_CORTA: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

actual fun horaCorta(segundos: Double): String =
    Instant.ofEpochMilli((segundos * 1000).toLong()).atZone(ZoneId.systemDefault()).format(HORA_CORTA)
