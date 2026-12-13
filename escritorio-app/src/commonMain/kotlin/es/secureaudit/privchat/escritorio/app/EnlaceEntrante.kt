package es.secureaudit.privchat.escritorio.app

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * El enlace de invitación con el que el sistema abrió (o volvió a abrir) la
 * app (docs/diseno-enlace-invitacion.md §3.2): `https://privchat.wiki/i#…` (o
 * `/es/i#`, `/ru/i#`, `/zh/i#`: el idioma de quien invitó) en el iPhone
 * (Universal Link) y `privchat:…` en el PC y el Mac, que no lleva idioma
 * porque lo construye la página `/i` ya abierta. Vive solo en
 * memoria hasta que la pantalla principal pueda atenderlo (con la frase de
 * paso o el PIN ya puestos); nunca se escribe en disco desde aquí.
 */
object EnlaceEntrante {
    val url = MutableStateFlow<String?>(null)

    /**
     * Una invitación entera (la del QR), como si se pegara en «Añadir
     * contacto». Solo la usa la puerta de prueba del simulador
     * (`--enlace=UENJ…`) para emparejar con un emulador sin pulsar nada.
     */
    val invitacionDePrueba = MutableStateFlow<String?>(null)
}

/** Lo llama la plataforma (el AppDelegate del iPhone, el manejador del PC). */
fun recibirEnlace(url: String) {
    EnlaceEntrante.url.value = url
}
