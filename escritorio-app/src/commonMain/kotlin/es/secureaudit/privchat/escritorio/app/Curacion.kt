package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.CuracionUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.chat.entregaEnDuda
import es.secureaudit.p2pmsg.comun.ahoraMs
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.curacion_abrir_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.curacion_arreglando
import es.secureaudit.privchat.escritorio.app.recursos.curacion_arreglar_ahora
import es.secureaudit.privchat.escritorio.app.recursos.curacion_banda
import es.secureaudit.privchat.escritorio.app.recursos.curacion_banda_no_me_lee
import es.secureaudit.privchat.escritorio.app.recursos.curacion_en_marcha
import es.secureaudit.privchat.escritorio.app.recursos.curacion_entendido
import es.secureaudit.privchat.escritorio.app.recursos.curacion_nada
import es.secureaudit.privchat.escritorio.app.recursos.curacion_restablecida
import es.secureaudit.privchat.escritorio.app.recursos.curacion_se_intentara
import es.secureaudit.privchat.escritorio.app.recursos.curacion_sin_paquete
import es.secureaudit.privchat.escritorio.app.recursos.curacion_tres_veces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.stringResource

/**
 * Lo que ve la persona de la recuperación invisible en el escritorio y el
 * iPhone (2.24.0, docs/diseno-recuperacion-invisible.md §6), lo mismo que la
 * app: nada mientras se cura; T1 cuando se cura; T2 (con T3) a las 24 h sin
 * cura con el contacto vivo; T4 a la tercera restauración en una semana; T5
 * en el menú de la cabecera y T6 como resultado. El motor decide cuándo.
 */

/** T2: un día sin curarse con el contacto vivo (las 24 h y la señal de vida las pone el motor). */
fun muestraBandaSinCuraPc(c: ContactUi): Boolean = c.curacion?.estado == CuracionUi.ESTADO_SIN_CURA

/** T3, solo con T2: ningún paquete suyo con margen. */
fun muestraLineaSinPaquetePc(c: ContactUi): Boolean =
    // 2.24.1: también cuando el intento ya gastó un apretón con la copia que hay y sigue sin cura.
    muestraBandaSinCuraPc(c) &&
        (c.curacion?.sinPaquete == true || !c.puedoRehacerSesion || (c.curacion?.apretones ?: 0) >= 1)

/** T4: la tercera restauración en 7 días. */
fun muestraBandaTresVecesPc(c: ContactUi): Boolean = (c.curacion?.vecesEstaSemana ?: 0) >= 3

/** Ninguna señal de que algo vaya mal: «No hay nada que arreglar» sin llamar al motor (que siempre rehace). */
fun nadaQueArreglarPc(c: ContactUi, mensajes: List<MessageUi> = emptyList(), ahoraSegundos: Double = 0.0): Boolean =
    // Con la hora de AHORA, como el aviso «sin confirmar»: `c.pending` es una
    // foto del último refresco y en una conversación muda no se renueva (visto
    // por Tor real el 29-10 en Android, que tenía la misma regla).
    !c.pending && mensajes.none { it.entregaEnDuda(ahoraSegundos) } &&
        !c.sesionRota && !c.cuarentena && c.curacion?.intentoEnCurso != true

/** T5 en el menú: con sesión, con alguien que no soy yo. */
fun ofreceArreglarPc(c: ContactUi): Boolean = !c.esPropio && !c.caducado && c.tieneSesion && !c.pendienteClaves

/**
 * El estado del gesto T5 por contacto, compartido entre la entrada del menú
 * de la cabecera y el botón «Arreglar ahora» de la banda: los dos son el
 * mismo gesto y cuatro pulsaciones, en cualquiera de los dos sitios, son un
 * solo intento (fallo 124, regla 2).
 */
object ArreglarConversacionPc {
    val enCurso = mutableStateMapOf<String, Boolean>()
    val resultado = mutableStateMapOf<String, String>()

    fun arreglando(peerId: String): Boolean = enCurso[peerId] == true

    /**
     * Lanza T5 contra el motor en IO. Ningún error acaba en «Algo falló»: lo
     * que no se pudo ahora se intenta solo, y eso es lo que se dice (T6).
     */
    fun arreglar(servicios: ServiciosEscritorio, ambito: CoroutineScope, contacto: ContactUi) {
        val peer = contacto.peerId
        if (arreglando(peer)) return
        ambito.launch {
            val mensajes = servicios.engine.state.value.messages(peer)
            if (nadaQueArreglarPc(contacto, mensajes, ahoraMs() / 1000.0)) {
                resultado[peer] = getString(Res.string.curacion_nada)
                return@launch
            }
            enCurso[peer] = true
            resultado.remove(peer)
            val enMarcha = withContext(Dispatchers.IO) {
                runCatching { arreglarConversacionCon(servicios.engine, peer) }
                    .onFailure { es.secureaudit.p2pmsg.Registro.w("Curacion", "Arreglar la conversacion fallo", it) }
                    .getOrDefault(false)
            }
            enCurso.remove(peer)
            resultado[peer] = if (enMarcha) getString(Res.string.curacion_en_marcha, contacto.name)
            else getString(Res.string.curacion_se_intentara, contacto.name)
        }
    }

    /**
     * true si queda un intento en marcha; false para T6. `false` del motor es
     * el freno manual de una hora o un contacto excluido; tras un `true`, si
     * se quedó esperando paquete (sin copia con margen y sin respuesta a C-3),
     * también T6.
     */
    private fun arreglarConversacionCon(engine: ChatEngine, peerId: String): Boolean {
        if (!engine.arreglarConversacion(peerId)) return false
        engine.refresh()
        val c = engine.state.value.contacts.firstOrNull { it.peerId == peerId }?.curacion
        return c?.estado != CuracionUi.ESTADO_ESPERANDO_PAQUETE
    }
}

/** T1: la línea discreta, con el mismo aspecto que el separador de día. */
@Composable
fun LineaRestablecidaPc() {
    SeparadorFecha(stringResource(Res.string.curacion_restablecida))
}

/**
 * T2 (con T3), T4 y la línea con el resultado del gesto, arriba de la
 * conversación. Neutras: no son una alarma.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BandasCuracionPc(servicios: ServiciosEscritorio, contacto: ContactUi, ambito: CoroutineScope) {
    val arreglando = ArreglarConversacionPc.arreglando(contacto.peerId)
    var invitacionNueva by remember { mutableStateOf(false) }
    if (muestraBandaSinCuraPc(contacto)) {
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
        ) {
            Text(
                // Según quién no puede leer (2.24.1): si yo le leo, es él.
                stringResource(
                    if (contacto.curacion?.noMeLee == true) Res.string.curacion_banda_no_me_lee else Res.string.curacion_banda,
                    contacto.name,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (muestraLineaSinPaquetePc(contacto)) {
                Spacer(Modifier.height(4.dp))
                Text(
                    stringResource(Res.string.curacion_sin_paquete),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            // En una fila que salta de línea: en el iPhone, estrecho, no caben los dos.
            FlowRow(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                // 2.23.1 (A): su invitación nueva, desde cualquiera de los dos lados.
                TextButton(onClick = { invitacionNueva = true }) {
                    Text(stringResource(Res.string.curacion_abrir_invitacion))
                }
                TextButton(onClick = { ArreglarConversacionPc.arreglar(servicios, ambito, contacto) }, enabled = !arreglando) {
                    Text(stringResource(if (arreglando) Res.string.curacion_arreglando else Res.string.curacion_arreglar_ahora))
                }
            }
        }
    }
    // «Entendido» la oculta hasta que la cuenta suba, solo en memoria: nada
    // de esto se guarda fuera del almacén cifrado.
    val veces = contacto.curacion?.vecesEstaSemana ?: 0
    var vista by remember(contacto.peerId) { mutableStateOf(0) }
    if (muestraBandaTresVecesPc(contacto) && veces > vista) {
        Column(
            Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 2.dp),
        ) {
            Text(
                stringResource(Res.string.curacion_tres_veces, contacto.name),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                TextButton(onClick = { vista = veces }) { Text(stringResource(Res.string.curacion_entendido)) }
            }
        }
    }
    val resultado = ArreglarConversacionPc.resultado[contacto.peerId]
    if (resultado != null) {
        Text(
            resultado,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(horizontal = 16.dp, vertical = 6.dp),
        )
        LaunchedEffect(contacto.peerId, resultado) {
            delay(6_000)
            ArreglarConversacionPc.resultado.remove(contacto.peerId)
        }
    }
    if (invitacionNueva) DialogoAnadir(servicios) { invitacionNueva = false }
}
