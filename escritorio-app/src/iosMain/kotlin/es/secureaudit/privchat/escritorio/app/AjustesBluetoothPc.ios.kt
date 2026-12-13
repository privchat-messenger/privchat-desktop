package es.secureaudit.privchat.escritorio.app

/** El iPhone usa el Bluetooth del sistema (`MedioBleIos`): ni tarjeta de PC ni selector. */
actual val bluetoothDelPcAplica: Boolean = false

actual fun bluetoothsDelPc(): List<BluetoothDelPc> = emptyList()
