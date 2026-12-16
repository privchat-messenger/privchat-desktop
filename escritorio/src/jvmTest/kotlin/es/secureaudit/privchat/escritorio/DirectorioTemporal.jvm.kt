package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero

actual fun directorioTemporalDePrueba(nombre: String): Fichero =
    java.nio.file.Files.createTempDirectory(nombre).toFile()
