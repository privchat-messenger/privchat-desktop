package es.secureaudit.privchat.escritorio.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import es.secureaudit.p2pmsg.Registro
import es.secureaudit.p2pmsg.comun.Fichero
import es.secureaudit.p2pmsg.storage.Sellado
import es.secureaudit.privchat.escritorio.AlmacenEscritorio
import es.secureaudit.privchat.escritorio.app.recursos.Res
import es.secureaudit.privchat.escritorio.app.recursos.cancel
import es.secureaudit.privchat.escritorio.app.recursos.entrada_empezar_cero_confirmar
import es.secureaudit.privchat.escritorio.app.recursos.load_wipe_and_start_over
import es.secureaudit.privchat.escritorio.app.recursos.pin_understood
import es.secureaudit.privchat.escritorio.app.recursos.roto_conservar
import es.secureaudit.privchat.escritorio.app.recursos.roto_conservar_explica
import es.secureaudit.privchat.escritorio.app.recursos.roto_mas_opciones
import es.secureaudit.privchat.escritorio.app.recursos.roto_recuperados
import es.secureaudit.privchat.escritorio.app.recursos.roto_recuperar
import es.secureaudit.privchat.escritorio.app.recursos.roto_recuperar_explica
import es.secureaudit.privchat.escritorio.app.recursos.roto_restaurar
import es.secureaudit.privchat.escritorio.app.recursos.roto_restaurar_explica
import es.secureaudit.privchat.escritorio.app.recursos.roto_restaurar_explica_pc
import es.secureaudit.privchat.escritorio.app.recursos.roto_texto
import es.secureaudit.privchat.escritorio.app.recursos.roto_texto_pc
import es.secureaudit.privchat.escritorio.app.recursos.roto_texto_sin_pin
import es.secureaudit.privchat.escritorio.app.recursos.roto_titulo
import es.secureaudit.privchat.escritorio.app.recursos.roto_trabajando
import es.secureaudit.privchat.escritorio.carpetaDeCopia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jetbrains.compose.resources.stringResource

/**
 * La identidad abre y la base no (fallo 124; docs/diagnostico-fluidez-calculadora.md
 * §1.5.f y §7.9), en el escritorio y en el iPhone: el molde de
 * `EstadoRotoScreen` de Android. Hasta la 2.24.0 esto salía como una línea
 * roja («la frase es la buena, pero la base no es de este almacén») sin
 * ninguna salida, y en el iPhone hablaba de una frase que no existe.
 *
 * Se dice la verdad y se ofrece lo que conserva la identidad: restaurar una
 * copia (apartando todo, sin borrar), conservar la identidad y empezar las
 * conversaciones de cero (apartando solo la base), o recuperar los adjuntos
 * que abran. «Borrar todo» solo en el menú «⋮», con su confirmación.
 *
 * [abrirSellado] da el sellado con el que se derivan las claves para
 * recuperar adjuntos: la frase ya tecleada en un PC, el aparato en el iPhone.
 * [alReintentar] vuelve a abrir (tras apartar la base nace una vacía);
 * [alApartadoTodo] vuelve a la pantalla de estrenar o restaurar.
 */
@Composable
internal fun EstadoRotoPc(
    dir: Fichero,
    conPin: Boolean,
    pin: String?,
    abrirSellado: () -> Sellado,
    alReintentar: () -> Unit,
    alApartadoTodo: () -> Unit,
) {
    val ambito = rememberCoroutineScope()
    var trabajando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<Throwable?>(null) }
    var recuperados by remember { mutableStateOf<AlmacenEscritorio.Recuperados?>(null) }
    var confirmar by remember { mutableStateOf<AccionRota?>(null) }
    var menu by remember { mutableStateOf(false) }
    val tituloCarpeta = stringResource(Res.string.roto_recuperar)

    fun ejecutar(accion: AccionRota) {
        if (trabajando) return
        trabajando = true
        aviso = null
        ambito.launch {
            val r = withContext(NonCancellable + Dispatchers.IO) {
                runCatching {
                    when (accion) {
                        AccionRota.RESTAURAR -> AlmacenEscritorio.apartarParaRestaurar(dir)
                        AccionRota.CONSERVAR -> AlmacenEscritorio.apartarBase(dir)
                        AccionRota.BORRAR -> {
                            AlmacenEscritorio.destruir(dir)
                            runCatching { Avisos.olvidar() }
                        }
                    }
                }
            }
            trabajando = false
            r.onSuccess {
                if (accion == AccionRota.CONSERVAR) alReintentar() else alApartadoTodo()
            }.onFailure {
                Registro.w("EstadoRoto", "No se pudo $accion", it)
                aviso = it
            }
        }
    }

    fun recuperar() {
        if (trabajando) return
        Ficheros.elegirCarpeta(tituloCarpeta) { testigo, _ ->
            if (testigo == null) return@elegirCarpeta
            trabajando = true
            aviso = null
            ambito.launch {
                val r = withContext(Dispatchers.IO) {
                    runCatching {
                        val destino = carpetaDeCopia(testigo) ?: Fichero(testigo)
                        AlmacenEscritorio.recuperarArchivos(dir, abrirSellado(), pin, destino)
                    }
                }
                trabajando = false
                r.onSuccess { recuperados = it }.onFailure { recuperados = null; aviso = it; Registro.w("EstadoRoto", "Recuperar archivos", it) }
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(32.dp).widthIn(max = 620.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(stringResource(Res.string.roto_titulo), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(
                    when {
                        conPin -> Res.string.roto_texto
                        enTelefono -> Res.string.roto_texto_sin_pin
                        else -> Res.string.roto_texto_pc
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            if (trabajando) {
                CircularProgressIndicator()
                Spacer(Modifier.height(8.dp))
                Text(stringResource(Res.string.roto_trabajando), style = MaterialTheme.typography.bodySmall)
            } else {
                Button(onClick = { confirmar = AccionRota.RESTAURAR }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.roto_restaurar))
                }
                Explicacion(stringResource(if (enTelefono) Res.string.roto_restaurar_explica else Res.string.roto_restaurar_explica_pc))
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { confirmar = AccionRota.CONSERVAR }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.roto_conservar), textAlign = TextAlign.Center)
                }
                Explicacion(stringResource(Res.string.roto_conservar_explica))
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = { recuperar() }, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(Res.string.roto_recuperar), textAlign = TextAlign.Center)
                }
                Explicacion(stringResource(Res.string.roto_recuperar_explica))
            }
            recuperados?.let {
                Spacer(Modifier.height(16.dp))
                Text(
                    stringResource(Res.string.roto_recuperados, it.recuperados, it.fallidos),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    color = colorVerificado,
                )
            }
            aviso?.let {
                Spacer(Modifier.height(16.dp))
                Text(textoDeErrorOGenerico(it), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
            }
        }
        // «Borrar todo» solo aquí, nunca al alcance del primer clic (§7.9), y
        // con nombre para el lector de pantalla: el «⋮» solo no dice nada.
        // La zona segura del iPhone, como en Android (O62).
        Row(modifier = Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(8.dp)) {
            val masOpciones = stringResource(Res.string.roto_mas_opciones)
            TextButton(
                onClick = { menu = true },
                enabled = !trabajando,
                modifier = Modifier.semantics { contentDescription = masOpciones },
            ) { Text("⋮", style = MaterialTheme.typography.titleLarge) }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    // «Borrar todo y empezar de cero», el texto de Android (O63).
                    text = { Text(stringResource(Res.string.load_wipe_and_start_over), color = MaterialTheme.colorScheme.error) },
                    onClick = {
                        menu = false
                        confirmar = AccionRota.BORRAR
                    },
                )
            }
        }
    }

    when (val accion = confirmar) {
        null -> {}
        // La misma confirmación que «empezar de cero» en la entrada: lo que se pierde, dicho entero.
        AccionRota.BORRAR -> DialogoEmpezarDeCero(
            trabajando = trabajando,
            alConfirmar = {
                confirmar = null
                ejecutar(AccionRota.BORRAR)
            },
            alCerrar = { confirmar = null },
        )
        else -> AlertDialog(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            onDismissRequest = { confirmar = null },
            title = { Text(stringResource(if (accion == AccionRota.RESTAURAR) Res.string.roto_restaurar else Res.string.roto_conservar)) },
            text = {
                Text(
                    stringResource(
                        when {
                            accion == AccionRota.CONSERVAR -> Res.string.roto_conservar_explica
                            enTelefono -> Res.string.roto_restaurar_explica
                            else -> Res.string.roto_restaurar_explica_pc
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmar = null
                    ejecutar(accion)
                }) { Text(stringResource(Res.string.pin_understood)) }
            },
            dismissButton = { TextButton(onClick = { confirmar = null }) { Text(stringResource(Res.string.cancel)) } },
        )
    }
}

@Composable
private fun Explicacion(texto: String) {
    Text(texto, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private enum class AccionRota { RESTAURAR, CONSERVAR, BORRAR }
