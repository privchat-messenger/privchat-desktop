package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import es.secureaudit.privchat.chat.TextosMotor
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.motor_archivo
import es.secureaudit.privchat.escritorio.app.recursos.motor_aviso_nota_voz_grupo
import es.secureaudit.privchat.escritorio.app.recursos.motor_buzon_descartados
import es.secureaudit.privchat.escritorio.app.recursos.motor_canal_sin_nombre
import es.secureaudit.privchat.escritorio.app.recursos.motor_contacto_sin_nombre
import es.secureaudit.privchat.escritorio.app.recursos.motor_invitacion_mi_enlace
import es.secureaudit.privchat.escritorio.app.recursos.motor_invitacion_mi_qr
import es.secureaudit.privchat.escritorio.app.recursos.motor_mi_buzon
import es.secureaudit.privchat.escritorio.app.recursos.motor_miembro
import es.secureaudit.privchat.escritorio.app.recursos.motor_peer_prueba
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_recibiendo
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_una_vez
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_ubicacion
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_foto
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_video
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_nota_voz
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_pegatina
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_llamada
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_videollamada
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_llamada_perdida
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_directo
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_sala
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_sala_video
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_pago_enviado
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_pago_recibido
import es.secureaudit.privchat.escritorio.app.recursos.motor_previa_eliminado
import es.secureaudit.privchat.escritorio.app.recursos.motor_verificar_sin_claves
import es.secureaudit.privchat.escritorio.app.recursos.motor_verificar_ya_no_existe
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * **Los textos que pide el motor, en el idioma de la ventana** (2.22.1,
 * docs/implementacion.md §4.125).
 *
 * `:nucleo` no tiene recursos de idioma: cuando tiene que poner algo en
 * pantalla (la vista previa de un adjunto, el nombre automático de quien se
 * conoce por un grupo, el aviso de un adjunto…) lo pide a
 * [TextosMotor.traductor], y cada plataforma lo instala al arrancar. Aquí se
 * instala el del PC, el Mac y el iPhone, que comparten estos recursos.
 *
 * Un `when` sin `else`: si el núcleo añade una clave, esto no compila hasta
 * que alguien le dé su cadena en los cuatro idiomas (y `TextosMotorPcTest`
 * comprueba que la cadena existe en los cuatro y con sus argumentos).
 */
internal fun recursoMotor(clave: TextosMotor.Clave): StringResource = when (clave) {
    TextosMotor.Clave.PREVIA_RECIBIENDO -> Res.string.motor_previa_recibiendo
    TextosMotor.Clave.PREVIA_UNA_VEZ -> Res.string.motor_previa_una_vez
    TextosMotor.Clave.ARCHIVO -> Res.string.motor_archivo
    TextosMotor.Clave.MIEMBRO -> Res.string.motor_miembro
    TextosMotor.Clave.CONTACTO_SIN_NOMBRE -> Res.string.motor_contacto_sin_nombre
    TextosMotor.Clave.MI_BUZON -> Res.string.motor_mi_buzon
    TextosMotor.Clave.INVITACION_MI_QR -> Res.string.motor_invitacion_mi_qr
    TextosMotor.Clave.INVITACION_MI_ENLACE -> Res.string.motor_invitacion_mi_enlace
    TextosMotor.Clave.PEER_PRUEBA -> Res.string.motor_peer_prueba
    TextosMotor.Clave.VERIFICAR_YA_NO_EXISTE -> Res.string.motor_verificar_ya_no_existe
    TextosMotor.Clave.VERIFICAR_SIN_CLAVES -> Res.string.motor_verificar_sin_claves
    TextosMotor.Clave.BUZON_DESCARTADOS -> Res.string.motor_buzon_descartados
    TextosMotor.Clave.CANAL_SIN_NOMBRE -> Res.string.motor_canal_sin_nombre
    TextosMotor.Clave.PREVIA_UBICACION -> Res.string.motor_previa_ubicacion
    TextosMotor.Clave.PREVIA_FOTO -> Res.string.motor_previa_foto
    TextosMotor.Clave.PREVIA_VIDEO -> Res.string.motor_previa_video
    TextosMotor.Clave.PREVIA_NOTA_VOZ -> Res.string.motor_previa_nota_voz
    TextosMotor.Clave.AVISO_NOTA_VOZ_GRUPO -> Res.string.motor_aviso_nota_voz_grupo
    TextosMotor.Clave.PREVIA_PEGATINA -> Res.string.motor_previa_pegatina
    TextosMotor.Clave.PREVIA_LLAMADA -> Res.string.motor_previa_llamada
    TextosMotor.Clave.PREVIA_VIDEOLLAMADA -> Res.string.motor_previa_videollamada
    TextosMotor.Clave.PREVIA_LLAMADA_PERDIDA -> Res.string.motor_previa_llamada_perdida
    TextosMotor.Clave.PREVIA_SALA -> Res.string.motor_previa_sala
    TextosMotor.Clave.PREVIA_SALA_VIDEO -> Res.string.motor_previa_sala_video
    TextosMotor.Clave.PREVIA_DIRECTO -> Res.string.motor_previa_directo
    TextosMotor.Clave.PREVIA_PAGO_ENVIADO -> Res.string.motor_previa_pago_enviado
    TextosMotor.Clave.PREVIA_PAGO_RECIBIDO -> Res.string.motor_previa_pago_recibido
    TextosMotor.Clave.PREVIA_ELIMINADO -> Res.string.motor_previa_eliminado
}

/**
 * Los huecos con que se piden las plantillas: caracteres de uso privado, que
 * no aparecen en un texto de verdad. Así cada cadena se resuelve **una vez**,
 * aquí, y el motor rellena sus argumentos desde cualquier hilo sin volver a
 * tocar los recursos (que en Compose solo se leen bien componiendo).
 */
internal fun huecoMotor(i: Int): String = (0xE000 + i).toChar().toString()

/** [plantilla] con cada hueco cambiado por su argumento; un argumento que falte queda vacío. */
internal fun rellenarMotor(plantilla: String, argumentos: List<String>, cuantos: Int): String {
    var texto = plantilla
    for (i in 0 until cuantos) texto = texto.replace(huecoMotor(i), argumentos.getOrElse(i) { "" })
    return texto
}

/**
 * Instala [TextosMotor.traductor] con las cadenas del idioma de la ventana.
 * Va en [Raiz], lo primero que se compone en el PC y en el iPhone, antes de
 * abrir el almacén y arrancar el motor: el primer estado que pinta la lista
 * ya sale traducido. Se instala **durante** la composición y no en un efecto
 * porque un efecto corre después del primer fotograma, y el motor puede
 * haber construido su estado en ese hueco.
 *
 * Sin `TextosMotor` no habría manera de traducir lo que el motor guarda o
 * calcula fuera de la ventana (el aviso de un adjunto, por ejemplo, lo pide
 * desde el hilo de red).
 */
@Composable
internal fun InstalarTextosMotor() {
    val plantillas = HashMap<TextosMotor.Clave, String>()
    for (clave in TextosMotor.Clave.entries) {
        plantillas[clave] = stringResource(recursoMotor(clave), *Array(clave.argumentos) { huecoMotor(it) })
    }
    remember(plantillas.toMap()) {
        val fijas = plantillas.toMap()
        TextosMotor.traductor = { clave, argumentos ->
            rellenarMotor(fijas.getValue(clave), argumentos, clave.argumentos)
        }
        fijas
    }
}
