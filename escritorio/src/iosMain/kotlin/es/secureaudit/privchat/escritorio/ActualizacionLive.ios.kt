package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero

// PrivChat Live es Linux: en el iPhone esto no se usa nunca.
actual fun Fichero.anadirBytes(datos: ByteArray) {
    throw UnsupportedOperationException("solo en PrivChat Live")
}

actual fun Fichero.recortarA(largo: Long) {
    throw UnsupportedOperationException("solo en PrivChat Live")
}

actual fun Fichero.asegurar() {
    throw UnsupportedOperationException("solo en PrivChat Live")
}

actual val liveConVolumen: Boolean = false

actual fun liveReiniciar(): Boolean = false
