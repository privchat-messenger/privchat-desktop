package es.secureaudit.privchat.escritorio

import es.secureaudit.p2pmsg.comun.Fichero
import java.io.FileOutputStream
import java.io.RandomAccessFile

actual fun Fichero.anadirBytes(datos: ByteArray) {
    FileOutputStream(this, true).use { it.write(datos) }
}

actual fun Fichero.recortarA(largo: Long) {
    RandomAccessFile(this, "rw").use { it.setLength(largo) }
}

actual fun Fichero.asegurar() {
    if (isFile) RandomAccessFile(this, "rw").use { it.channel.force(true) }
}

actual val liveConVolumen: Boolean = System.getenv("PRIVCHAT_LIVE_VOLUMEN") == "1"

actual fun liveReiniciar(): Boolean =
    runCatching { ProcessBuilder("systemctl", "reboot").inheritIO().start(); true }.getOrDefault(false)
