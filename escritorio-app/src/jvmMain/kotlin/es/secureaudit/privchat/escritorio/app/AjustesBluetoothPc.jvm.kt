package es.secureaudit.privchat.escritorio.app

import es.secureaudit.privchat.escritorio.BluetoothPc

/** Windows, Linux y macOS son PC: tarjeta y selector, aunque digan «No disponible». */
actual val bluetoothDelPcAplica: Boolean = true

/** Los adaptadores de BlueZ en Linux; el del sistema en macOS; en Windows, ninguno (docs/diseno-bluetooth-pc.md, opción A). */
actual fun bluetoothsDelPc(): List<BluetoothDelPc> =
    BluetoothPc.adaptadores().map { BluetoothDelPc(it.nombre, it.direccion, it.alias, it.encendido) }
