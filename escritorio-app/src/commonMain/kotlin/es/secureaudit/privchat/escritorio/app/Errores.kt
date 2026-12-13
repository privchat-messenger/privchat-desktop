package es.secureaudit.privchat.escritorio.app

import androidx.compose.runtime.Composable
import es.secureaudit.p2pmsg.protocol.Canal
import es.secureaudit.p2pmsg.protocol.Invitation
import es.secureaudit.p2pmsg.storage.BaseIlegibleException
import es.secureaudit.p2pmsg.storage.ClaveBaseDerivada
import es.secureaudit.p2pmsg.storage.Copia
import es.secureaudit.p2pmsg.storage.Mudanza
import es.secureaudit.p2pmsg.storage.OperacionDeClaves
import es.secureaudit.p2pmsg.storage.PinRequiredException
import es.secureaudit.p2pmsg.storage.Registros
import es.secureaudit.p2pmsg.storage.SinEspacioParaCambiarElPin
import es.secureaudit.p2pmsg.storage.VaultUnavailableException
import es.secureaudit.p2pmsg.storage.WrongPinException
import es.secureaudit.privchat.chat.Bloqueado
import es.secureaudit.privchat.chat.ChatEngine
import es.secureaudit.privchat.chat.DemasiadoGrande
import es.secureaudit.privchat.chat.EncuestaCerrada
import es.secureaudit.privchat.chat.SinPermiso
import es.secureaudit.privchat.chat.SinSesion
import es.secureaudit.privchat.chat.SinSoporteGb
import es.secureaudit.privchat.chat.SoloLectura
import es.secureaudit.privchat.chat.TopePanico
import es.secureaudit.privchat.copia.ColocadorDeDirectorio
import es.secureaudit.privchat.copia.Completar
import es.secureaudit.privchat.copia.CopiaYaNoEsta
import es.secureaudit.privchat.copia.SinCopiasHechas
import es.secureaudit.privchat.escritorio.ErrorDeAlmacen
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.canal_err_invitacion
import es.secureaudit.privchat.escritorio.app.recursos.copia_err_falta_base
import es.secureaudit.privchat.escritorio.app.recursos.copia_err_falta_material
import es.secureaudit.privchat.escritorio.app.recursos.copia_err_falta_pieza
import es.secureaudit.privchat.escritorio.app.recursos.copia_err_sin_copias
import es.secureaudit.privchat.escritorio.app.recursos.copia_err_ya_no_esta
import es.secureaudit.privchat.escritorio.app.recursos.error_base_no_abre
import es.secureaudit.privchat.escritorio.app.recursos.error_keystore
import es.secureaudit.privchat.escritorio.app.recursos.error_sin_soporte_gb
import es.secureaudit.privchat.escritorio.app.recursos.historias_demasiados
import es.secureaudit.privchat.escritorio.app.recursos.claves_en_curso_error
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_borrar
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_copia
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_migrar
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_mudanza
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_panico
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_poner
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_quitar
import es.secureaudit.privchat.escritorio.app.recursos.claves_tipo_restaurar
import es.secureaudit.privchat.escritorio.app.recursos.error_pin_required
import es.secureaudit.privchat.escritorio.app.recursos.error_pin_wrong_vault
import es.secureaudit.privchat.escritorio.app.recursos.error_sin_espacio_pin
import es.secureaudit.privchat.escritorio.app.recursos.copia_carpeta_ausente
import es.secureaudit.privchat.escritorio.app.recursos.copia_falta_pin_origen
import es.secureaudit.privchat.escritorio.app.recursos.copia_frase_incorrecta
import es.secureaudit.privchat.escritorio.app.recursos.copia_frase_mal_formada
import es.secureaudit.privchat.escritorio.app.recursos.copia_no_valida
import es.secureaudit.privchat.escritorio.app.recursos.copia_otra_identidad
import es.secureaudit.privchat.escritorio.app.recursos.copia_pin_no_abre
import es.secureaudit.privchat.escritorio.app.recursos.entrada_error_ya_hay
import es.secureaudit.privchat.escritorio.app.recursos.error_bloqueado
import es.secureaudit.privchat.escritorio.app.recursos.error_demasiado_grande
import es.secureaudit.privchat.escritorio.app.recursos.error_encuesta_cerrada
import es.secureaudit.privchat.escritorio.app.recursos.error_generico
import es.secureaudit.privchat.escritorio.app.recursos.error_origen_perdido
import es.secureaudit.privchat.escritorio.app.recursos.error_sin_permiso
import es.secureaudit.privchat.escritorio.app.recursos.error_sin_sesion
import es.secureaudit.privchat.escritorio.app.recursos.error_solo_lectura
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_already_exists
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_expired
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_incomplete
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_is_yours
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_malformed
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_not_privchat
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_previous_version
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_tampered
import es.secureaudit.privchat.escritorio.app.recursos.invitation_error_unsupported_version
import es.secureaudit.privchat.escritorio.app.recursos.panico_contacto_tope
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_abrir_pieza
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_danada
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_falta_base
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_falta_material
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_falta_pieza
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_falta_pin
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_frase_incorrecta
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_material
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_pin_no_abre
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_sin_base
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_sin_onion
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_sin_pin
import es.secureaudit.privchat.escritorio.app.recursos.mudanza_err_version_anterior
import es.secureaudit.privchat.escritorio.app.recursos.restaurar_no_vacia
import org.jetbrains.compose.resources.stringResource

/**
 * **Cada error, por su tipo y no por su mensaje** (2.22.1, docs/implementacion.md
 * §4.125).
 *
 * Los mensajes de las excepciones están en español (los del núcleo y los de
 * `:escritorio`) o en el inglés de la JVM, y son para el registro: pintados
 * tal cual salían en español con la ventana en ruso o en chino. Aquí se mira
 * la **clase** —como hace Android en `MainActivity.run`— y se busca su frase
 * en los recursos. Lo que no se conoce no se inventa: [textoDeError] devuelve
 * null y quien llama dice lo genérico con el nombre de la clase, que no se
 * traduce pero sirve para buscar el fallo en el registro.
 *
 * Se resuelve componiendo (los recursos se leen ahí) y devuelve una función
 * que se puede llamar luego desde una corrutina, sin volver a componer.
 */
@Composable
internal fun traductorDeErrores(): (Throwable) -> String? {
    val hueco = huecoMotor(0)
    val t = TextosError(
        sinSesion = stringResource(Res.string.error_sin_sesion),
        bloqueado = stringResource(Res.string.error_bloqueado),
        soloLectura = stringResource(Res.string.error_solo_lectura),
        sinPermiso = stringResource(Res.string.error_sin_permiso),
        encuestaCerrada = stringResource(Res.string.error_encuesta_cerrada),
        demasiadoGrande = stringResource(Res.string.error_demasiado_grande, hueco),
        origenPerdido = stringResource(Res.string.error_origen_perdido),
        topePanico = stringResource(Res.string.panico_contacto_tope),
        invitacion = Invitation.MotivoInvitacionInvalida.entries.associateWith { stringResource(recursoDeInvitacion(it)) },
        fraseIncorrecta = stringResource(Res.string.copia_frase_incorrecta),
        fraseMalFormada = stringResource(Res.string.copia_frase_mal_formada),
        otraIdentidad = stringResource(Res.string.copia_otra_identidad),
        pinNoAbre = stringResource(Res.string.copia_pin_no_abre),
        faltaPin = stringResource(Res.string.copia_falta_pin_origen),
        // Los cinco motivos por separado, como Android (antes, «incompleta» para todos).
        faltaMaterial = stringResource(Res.string.copia_err_falta_material),
        faltaPieza = stringResource(Res.string.copia_err_falta_pieza, hueco),
        faltaBase = stringResource(Res.string.copia_err_falta_base),
        sinCopias = stringResource(Res.string.copia_err_sin_copias),
        yaNoEsta = stringResource(Res.string.copia_err_ya_no_esta),
        noValida = stringResource(Res.string.copia_no_valida),
        carpetaAusente = stringResource(Res.string.copia_carpeta_ausente),
        yaHayPerfil = stringResource(Res.string.entrada_error_ya_hay),
        // El cambio de PIN y compañía (fallo 124): ninguno vuelve a salir
        // como «PIN incorrecto» ni como el genérico con el nombre de la clase.
        pinNoAbreAlmacen = stringResource(Res.string.error_pin_wrong_vault),
        faltaPinParaEsto = stringResource(Res.string.error_pin_required),
        clavesEnCurso = stringResource(Res.string.claves_en_curso_error, hueco),
        sinEspacioPin = stringResource(Res.string.error_sin_espacio_pin, hueco),
        operaciones = OperacionDeClaves.Tipo.entries.associateWith { stringResource(recursoDeOperacion(it)) },
        canalInvalido = stringResource(Res.string.canal_err_invitacion),
        sinSoporteGb = stringResource(Res.string.error_sin_soporte_gb, hueco),
        demasiadosClips = stringResource(Res.string.historias_demasiados, hueco),
        almacenNoDisponible = stringResource(Res.string.error_keystore),
        baseNoAbre = stringResource(Res.string.error_base_no_abre),
        // La mudanza (O40, O81), con los textos de `Errores.kt` de Android.
        mudanzaFraseIncorrecta = stringResource(Res.string.mudanza_err_frase_incorrecta),
        mudanzaVersionAnterior = stringResource(Res.string.mudanza_err_version_anterior),
        mudanzaInvalida = stringResource(Res.string.mudanza_err_danada),
        mudanza = MotivoMudanza.entries.associateWith { m ->
            when (m) {
                MotivoMudanza.SIN_PIN -> stringResource(Res.string.mudanza_err_sin_pin)
                MotivoMudanza.ABRIR_PIEZA -> stringResource(Res.string.mudanza_err_abrir_pieza, hueco)
                MotivoMudanza.MATERIAL -> stringResource(Res.string.mudanza_err_material)
                MotivoMudanza.SIN_ONION -> stringResource(Res.string.mudanza_err_sin_onion)
                MotivoMudanza.SIN_BASE -> stringResource(Res.string.mudanza_err_sin_base)
                MotivoMudanza.FALTA_MATERIAL -> stringResource(Res.string.mudanza_err_falta_material)
                MotivoMudanza.FALTA_PIEZA -> stringResource(Res.string.mudanza_err_falta_pieza, hueco)
                MotivoMudanza.FALTA_BASE -> stringResource(Res.string.mudanza_err_falta_base)
                MotivoMudanza.PIN_NO_ABRE -> stringResource(Res.string.mudanza_err_pin_no_abre)
                MotivoMudanza.FALTA_PIN -> stringResource(Res.string.mudanza_err_falta_pin)
            }
        },
        identidadNoVacia = stringResource(Res.string.restaurar_no_vacia),
    )
    // Los del almacén ya tienen su frase en la entrada ([mensajeDeAlmacen]):
    // se resuelven una vez por clase y se reutilizan.
    val almacen = mapOf(
        ErrorDeAlmacen.FraseIncorrecta::class to mensajeDeAlmacen(ErrorDeAlmacen.FraseIncorrecta()),
        ErrorDeAlmacen.HaceFaltaPin::class to mensajeDeAlmacen(ErrorDeAlmacen.HaceFaltaPin()),
        ErrorDeAlmacen.PinIncorrecto::class to mensajeDeAlmacen(ErrorDeAlmacen.PinIncorrecto()),
        ErrorDeAlmacen.BaseIlegible::class to mensajeDeAlmacen(ErrorDeAlmacen.BaseIlegible(conPin = false)),
        ErrorDeAlmacen.RestauracionCortada::class to mensajeDeAlmacen(ErrorDeAlmacen.RestauracionCortada()),
    )
    return { e -> textoDeError(e, t, hueco) ?: almacen[e::class] }
}

/** Lo mismo para pintar en el momento: el texto conocido, o el genérico con el nombre de la clase. */
@Composable
internal fun textoDeErrorOGenerico(e: Throwable): String {
    val traducir = traductorDeErrores()
    return traducir(e) ?: stringResource(Res.string.error_generico, nombreDeError(e))
}

/** El nombre de la clase, que no se traduce y sirve para buscar el fallo en el registro. */
internal fun nombreDeError(e: Throwable): String = e::class.simpleName ?: "?"

/** Los textos ya resueltos en el idioma de la ventana. */
internal class TextosError(
    val sinSesion: String,
    val bloqueado: String,
    val soloLectura: String,
    val sinPermiso: String,
    val encuestaCerrada: String,
    val demasiadoGrande: String,
    val origenPerdido: String,
    val topePanico: String,
    val invitacion: Map<Invitation.MotivoInvitacionInvalida, String>,
    val fraseIncorrecta: String,
    val fraseMalFormada: String,
    val otraIdentidad: String,
    val pinNoAbre: String,
    val faltaPin: String,
    val faltaMaterial: String,
    /** Con el hueco donde va el nombre de la pieza. */
    val faltaPieza: String,
    val faltaBase: String,
    val sinCopias: String,
    val yaNoEsta: String,
    val noValida: String,
    val carpetaAusente: String,
    val yaHayPerfil: String,
    val pinNoAbreAlmacen: String,
    val faltaPinParaEsto: String,
    /** Con el hueco donde va el nombre de la operación en marcha. */
    val clavesEnCurso: String,
    /** Con el hueco donde va el espacio que falta. */
    val sinEspacioPin: String,
    val operaciones: Map<OperacionDeClaves.Tipo, String>,
    val canalInvalido: String,
    /** Con el hueco donde va el tope del contacto. */
    val sinSoporteGb: String,
    /** Con el hueco donde va el máximo de clips. */
    val demasiadosClips: String,
    val almacenNoDisponible: String,
    val baseNoAbre: String,
    val mudanzaFraseIncorrecta: String,
    val mudanzaVersionAnterior: String,
    val mudanzaInvalida: String,
    /** Con el hueco donde va el nombre de la pieza (ABRIR_PIEZA, FALTA_PIEZA). */
    val mudanza: Map<MotivoMudanza, String>,
    val identidadNoVacia: String,
)

/**
 * Las excepciones propias de la ventana: las que antes se lanzaban como
 * `IllegalStateException("…")` con la frase en español dentro.
 */
internal class SinCarpetaDeCopia : IllegalStateException("sin carpeta de copia")
internal class YaHayPerfil : IllegalStateException("ya hay un perfil en esa carpeta")
internal class FaltaPinDeOrigen : IllegalStateException("la copia necesita el PIN del aparato de origen")

/**
 * Por qué no se pudo exportar o importar una mudanza (MudanzaPc.kt): el
 * `MudanzaApp.MudanzaImposible` de Android, con el motivo tipado en vez de la
 * frase dentro (§4.125). El mensaje en español es para el registro.
 */
internal class MudanzaImposible(val motivo: MotivoMudanza, mensaje: String, causa: Throwable? = null, val pieza: String? = null) :
    IllegalStateException(mensaje, causa)

internal enum class MotivoMudanza { SIN_PIN, ABRIR_PIEZA, MATERIAL, SIN_ONION, SIN_BASE, FALTA_MATERIAL, FALTA_PIEZA, FALTA_BASE, PIN_NO_ABRE, FALTA_PIN }

/**
 * «Restaurar» desde la bienvenida en un paso (O76): la identidad abierta ya no
 * está vacía (notas, monedero, contactos…). Restaurar encima la borraría, así
 * que no se toca nada y se dice.
 */
internal class IdentidadNoVacia : IllegalStateException("la identidad abierta ya no esta vacia")

internal fun textoDeError(e: Throwable, t: TextosError, hueco: String): String? = when (e) {
    is Invitation.InvalidInvitation -> t.invitacion[e.motivo]
    is Canal.CanalInvalido -> t.canalInvalido
    is SinSesion -> t.sinSesion
    is Bloqueado -> t.bloqueado
    is SoloLectura -> t.soloLectura
    is SinPermiso -> t.sinPermiso
    is EncuestaCerrada -> t.encuestaCerrada
    is SinSoporteGb -> t.sinSoporteGb.replace(hueco, tamano(e.topeBytes))
    is DemasiadoGrande -> t.demasiadoGrande.replace(hueco, tamano(e.techoBytes))
    is ChatEngine.OrigenPerdido -> t.origenPerdido
    is TopePanico -> t.topePanico
    is ChatEngine.DemasiadosClips -> t.demasiadosClips.replace(hueco, e.maximo.toString())
    // Copia periódica: cada motivo con su frase, como Android (Errores.kt de :app).
    is Copia.FraseIncorrecta -> t.fraseIncorrecta
    is Copia.FraseMalFormada -> t.fraseMalFormada
    is Completar.IdentidadDistinta -> t.otraIdentidad
    is Copia.CopiaInvalida, is Registros.RegistroInvalido, is Registros.ManifiestoNoAbre -> t.noValida
    is SinCopiasHechas -> t.sinCopias
    is CopiaYaNoEsta -> t.yaNoEsta
    // `CopiaImposible` trae su motivo tipado desde la 2.22.1 (§4.125).
    is ColocadorDeDirectorio.CopiaImposible -> when (e.motivo) {
        ColocadorDeDirectorio.Motivo.FALTA_MATERIAL -> t.faltaMaterial
        ColocadorDeDirectorio.Motivo.FALTA_PIEZA -> t.faltaPieza.replace(hueco, e.pieza.orEmpty())
        ColocadorDeDirectorio.Motivo.FALTA_BASE -> t.faltaBase
        ColocadorDeDirectorio.Motivo.PIN_NO_ABRE -> t.pinNoAbre
        ColocadorDeDirectorio.Motivo.FALTA_PIN -> t.faltaPin
    }
    is FaltaPinDeOrigen -> t.faltaPin
    // La mudanza (O81): los tres del núcleo, como Android, y los de MudanzaPc.kt.
    is Mudanza.FraseIncorrecta -> t.mudanzaFraseIncorrecta
    is Mudanza.MudanzaDeVersionAnterior -> t.mudanzaVersionAnterior
    is Mudanza.MudanzaInvalida -> t.mudanzaInvalida
    is MudanzaImposible -> t.mudanza[e.motivo]?.replace(hueco, e.pieza.orEmpty())
    is IdentidadNoVacia -> t.identidadNoVacia
    is SinCarpetaDeCopia -> t.carpetaAusente
    is YaHayPerfil -> t.yaHayPerfil
    is WrongPinException -> t.pinNoAbreAlmacen
    is PinRequiredException -> t.faltaPinParaEsto
    is OperacionDeClaves.OperacionEnCurso -> t.clavesEnCurso.replace(hueco, t.operaciones[e.tipo] ?: e.tipo.name)
    is SinEspacioParaCambiarElPin -> t.sinEspacioPin.replace(hueco, tamano(e.faltanBytes))
    is VaultUnavailableException -> t.almacenNoDisponible
    is BaseIlegibleException -> t.baseNoAbre
    // Los del almacén del escritorio tienen su frase aparte (`almacen` en [traductorDeErrores]).
    is ErrorDeAlmacen -> null
    else -> if (ClaveBaseDerivada.esClaveQueNoAbre(e)) t.baseNoAbre else null
}

/** El nombre de una operación de claves, en el idioma de la ventana (como `nombreDeOperacion` en Android). */
internal fun recursoDeOperacion(tipo: OperacionDeClaves.Tipo) = when (tipo) {
    OperacionDeClaves.Tipo.PONER_PIN -> Res.string.claves_tipo_poner
    OperacionDeClaves.Tipo.QUITAR_PIN -> Res.string.claves_tipo_quitar
    OperacionDeClaves.Tipo.PIN_PANICO -> Res.string.claves_tipo_panico
    OperacionDeClaves.Tipo.MUDANZA -> Res.string.claves_tipo_mudanza
    OperacionDeClaves.Tipo.COPIA -> Res.string.claves_tipo_copia
    OperacionDeClaves.Tipo.RESTAURAR -> Res.string.claves_tipo_restaurar
    OperacionDeClaves.Tipo.MIGRAR_B6 -> Res.string.claves_tipo_migrar
    OperacionDeClaves.Tipo.BORRAR_TODO -> Res.string.claves_tipo_borrar
}

private fun recursoDeInvitacion(m: Invitation.MotivoInvitacionInvalida) = when (m) {
    Invitation.MotivoInvitacionInvalida.NO_ES_PRIVCHAT -> Res.string.invitation_error_not_privchat
    Invitation.MotivoInvitacionInvalida.VERSION_NO_SOPORTADA -> Res.string.invitation_error_unsupported_version
    Invitation.MotivoInvitacionInvalida.MAL_FORMADA -> Res.string.invitation_error_malformed
    Invitation.MotivoInvitacionInvalida.INCOMPLETA -> Res.string.invitation_error_incomplete
    Invitation.MotivoInvitacionInvalida.MANIPULADA -> Res.string.invitation_error_tampered
    Invitation.MotivoInvitacionInvalida.ES_LA_TUYA -> Res.string.invitation_error_is_yours
    Invitation.MotivoInvitacionInvalida.YA_EXISTE -> Res.string.invitation_error_already_exists
    Invitation.MotivoInvitacionInvalida.DE_VERSION_ANTERIOR -> Res.string.invitation_error_previous_version
    Invitation.MotivoInvitacionInvalida.CADUCADA -> Res.string.invitation_error_expired
}
