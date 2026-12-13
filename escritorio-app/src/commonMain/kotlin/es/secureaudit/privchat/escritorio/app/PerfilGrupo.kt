package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import es.secureaudit.privchat.chat.AttachmentUi
import es.secureaudit.privchat.chat.ContactUi
import es.secureaudit.privchat.chat.GrupoUi
import es.secureaudit.privchat.chat.MessageUi
import es.secureaudit.privchat.chat.MiembroGrupoUi
import es.secureaudit.privchat.escritorio.ServiciosEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * El perfil del grupo (§19.7 de docs/diseno-apariencia.md, O113, aprobado el
 * 16-11), con la forma del perfil del contacto: la foto grande, el nombre con
 * el lápiz, cuántos son y si soy el admin; Buscar · Añadir (o Proponer) ·
 * Encuesta; lo compartido; los miembros; «Este grupo» y, en rojo, vaciar,
 * denunciar y salir o borrar. Reúne lo que vivía en el ⋮ y en el diálogo de
 * miembros: los diálogos siguen en [CabeceraChat], que está compuesta debajo,
 * y aquí solo se encienden sus banderas. En el teléfono, pantalla completa;
 * en el PC, panel a la derecha del chat. Nada cambia en el cable.
 */
@Composable
internal fun PerfilGrupo(
    servicios: ServiciosEscritorio,
    grupo: GrupoUi,
    contactos: List<ContactUi>,
    acciones: AccionesChatPc,
    mensajes: List<MessageUi>,
    alGaleria: () -> Unit,
    alVerFoto: (AttachmentUi) -> Unit,
    alBuscar: () -> Unit,
    /** Un miembro que es contacto: su chat, con su perfil abierto. */
    alAbrirMiembro: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ambito = rememberCoroutineScope()
    val cerrar = { acciones.perfil = false }
    val activo = grupo.estado == "activo"
    var expulsando by remember { mutableStateOf<MiembroGrupoUi?>(null) }
    fun enFondo(bloque: () -> Unit) {
        ambito.launch { withContext(Dispatchers.IO) { runCatching(bloque) } }
    }
    Surface(modifier = modifier, color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            BarraDelPerfil(cerrar)
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                // --- Cabecera: foto, nombre, cuántos y si soy el admin ---
                CabeceraConPortada(portada = null, reservarPortada = false) {
                    Box(
                        Modifier.clip(CircleShape)
                            .clickable(enabled = grupo.foto != null) { acciones.viendoFoto = true }
                            .semantics { contentDescription = "avatar-perfil" },
                    ) {
                        Avatar(nombre = grupo.nombre, id = grupo.groupId, foto = grupo.foto, tamano = TAMANO_FOTO_PERFIL)
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            grupo.nombre,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        // Renombrar es local («solo aquí»): lo puede hacer cualquiera, como hoy.
                        IconButton(onClick = { acciones.renombrando = true }) {
                            IconoPc(Res.drawable.ic_renombrar, stringResource(Res.string.group_menu_rename), tamano = 20.dp)
                        }
                    }
                    Text(
                        stringResource(Res.string.perfil_grupo) + " · " + stringResource(Res.string.group_members_count, grupo.miembrosActivos),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (grupo.soyAdmin) {
                        Text(
                            stringResource(Res.string.perfil_eres_admin),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                // --- Buscar · Añadir (o Proponer) · Encuesta ---
                FilaBotonesPerfil {
                    BotonPerfil(Res.drawable.ic_buscar, stringResource(Res.string.buscar), Modifier.weight(1f)) { cerrar(); alBuscar() }
                    // Añadir es del admin; un moderador **propone** (el diálogo lo dice).
                    if (activo && grupo.soyAdmin) {
                        BotonPerfil(Res.drawable.ic_anadir_persona, stringResource(Res.string.perfil_anadir), Modifier.weight(1f)) { acciones.anadiendo = true }
                    } else if (activo && grupo.soyModerador) {
                        BotonPerfil(Res.drawable.ic_anadir_persona, stringResource(Res.string.perfil_proponer), Modifier.weight(1f)) { acciones.anadiendo = true }
                    }
                    if (Permisos.puedeEncuestas(grupo)) {
                        BotonPerfil(Res.drawable.ic_seleccion, stringResource(Res.string.perfil_encuesta), Modifier.weight(1f)) { acciones.encuesta = true }
                    }
                }
                // Lo compartido, si lo hay.
                if (mensajes.any { it.attachment != null }) SeccionMultimedia(servicios, mensajes, alGaleria, alVerFoto)

                // --- Miembros: yo primero, el admin, los moderadores y el resto ---
                val miembros = remember(grupo.miembros) {
                    grupo.miembros.sortedBy { m ->
                        when {
                            m.nombre == null -> 0
                            m.esAdmin -> 1
                            m.moderador -> 2
                            else -> 3
                        }
                    }
                }
                SeccionPerfil(stringResource(Res.string.group_menu_members) + " · " + grupo.miembrosActivos) {
                    Text(
                        stringResource(Res.string.group_privacy_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                    miembros.forEach { m ->
                        val esContacto = m.nombre != null && contactos.any { it.peerId == m.peerId && !it.esPropio }
                        FilaMiembro(
                            m = m,
                            alPulsar = if (esContacto) { { alAbrirMiembro(m.peerId) } } else null,
                            menu = if (grupo.soyAdmin && !m.esAdmin && m.nombre != null) {
                                {
                                    MenuMiembro(
                                        m = m,
                                        onModerador = { enFondo { servicios.engine.setModerador(grupo.groupId, m.peerId, it) } },
                                        onSoloLectura = { enFondo { servicios.engine.setSoloLectura(grupo.groupId, m.peerId, it) } },
                                        onExpulsar = { expulsando = m },
                                    )
                                }
                            } else null,
                        )
                    }
                }

                // --- Este grupo ---
                SeccionPerfil(stringResource(Res.string.perfil_este_grupo)) {
                    FilaPerfil(Res.drawable.ic_temporizador, stringResource(Res.string.chat_ephemeral_menu), detalle = etiquetaTtl(grupo.ephemeralTtl)) { acciones.ttl = true }
                    FilaPerfil(Res.drawable.ic_fondo, stringResource(Res.string.fondo_menu)) { acciones.eligiendoFondo = true }
                    FilaPerfil(Res.drawable.ic_texto, stringResource(Res.string.nota_menu)) { acciones.editandoNota = true }
                    if (activo) {
                        // Mis notas de voz a este grupo, con la voz cambiada
                        // (docs/diseno-llamadas-grupo-y-directos.md §8.3): local.
                        FilaPerfil(
                            Res.drawable.ic_microfono_distorsion,
                            stringResource(Res.string.voz_distorsion_menu),
                            final = { androidx.compose.material3.Switch(checked = grupo.vozDistorsionada, onCheckedChange = null) },
                        ) { acciones.alternarVoz() }
                        // «Llamadas en este grupo» (§6.3 y §14.1 del mismo diseño):
                        // encender pasa por el aviso de riesgos; apagar no pregunta.
                        FilaLlamadasGrupoPc(servicios, grupo)
                    }
                    if (grupo.soyAdmin && activo) {
                        FilaPerfil(Res.drawable.ic_galeria, stringResource(Res.string.grupo_foto_menu)) { acciones.fotoGrupoDialogo = true }
                        FilaPerfil(Res.drawable.ic_escudo, stringResource(Res.string.grupo_permisos_menu)) { acciones.permisosDialogo = true }
                    }
                }

                // --- Lo que no se deshace, en rojo ---
                SeccionPerfil(null) {
                    val rojo = MaterialTheme.colorScheme.error
                    FilaPerfil(Res.drawable.ic_escoba, stringResource(Res.string.chat_clear), color = rojo) { acciones.vaciando = true }
                    FilaPerfil(Res.drawable.ic_aviso, stringResource(Res.string.denunciar), color = rojo) { acciones.denunciando = true }
                    // El admin no puede salir: sin él la lista se congela.
                    if (!grupo.soyAdmin && activo) {
                        FilaPerfil(Res.drawable.ic_salir, stringResource(Res.string.group_menu_leave), color = rojo) { acciones.saliendo = true }
                    }
                    if (!activo || grupo.soyAdmin) {
                        FilaPerfil(Res.drawable.ic_borrar, stringResource(Res.string.group_menu_delete), color = rojo) { acciones.borrandoGrupo = true }
                    }
                }
            }
        }
    }
    expulsando?.let { m ->
        DialogoConfirmar(
            titulo = stringResource(Res.string.group_expel),
            texto = stringResource(Res.string.group_expel_confirm, m.nombre ?: m.peerId.take(8)),
            confirmar = stringResource(Res.string.group_expel),
            alCerrar = { expulsando = null },
            alConfirmar = {
                enFondo { servicios.engine.expelMember(grupo.groupId, m.peerId) }
                expulsando = null
            },
        )
    }
}

/** La barra de arriba de un perfil: «Volver» en el teléfono, «Cerrar» en el PC. */
@Composable
internal fun BarraDelPerfil(cerrar: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = cerrar) {
            if (enTelefono) IconoPc(Res.drawable.ic_atras, stringResource(Res.string.volver), tamano = 24.dp, color = MaterialTheme.colorScheme.onSurface)
            else IconoPc(Res.drawable.ic_cerrar, stringResource(Res.string.cerrar), tamano = 22.dp, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Un miembro en el perfil del grupo: foto, nombre («Tú» si soy yo), sus papeles y, del admin, sus opciones. */
@Composable
private fun FilaMiembro(m: MiembroGrupoUi, alPulsar: (() -> Unit)?, menu: (@Composable () -> Unit)?) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (alPulsar != null) Modifier.clickable(onClick = alPulsar) else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(nombre = m.nombre ?: etiquetaYo(), id = m.peerId, tamano = 36.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                m.nombre ?: etiquetaYo(),
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (m.esAdmin) Etiqueta(stringResource(Res.string.group_admin_chip))
                if (m.moderador) Etiqueta(stringResource(Res.string.chip_moderador))
                if (m.soloLectura) Etiqueta(stringResource(Res.string.chip_solo_lectura))
                if (m.propuesto) Etiqueta(stringResource(Res.string.chip_propuesto))
                if (m.peticionPendiente != null) Etiqueta(stringResource(Res.string.chip_pedido_admin))
                if (m.estado == "invitado") Etiqueta(stringResource(Res.string.group_invited_chip))
                if (m.estado == "salido") Etiqueta(stringResource(Res.string.group_left_chip), aviso = true)
                if (!m.tieneSesion && m.nombre != null) Etiqueta(stringResource(Res.string.group_member_nosession_chip), aviso = true)
            }
        }
        menu?.invoke()
    }
}
